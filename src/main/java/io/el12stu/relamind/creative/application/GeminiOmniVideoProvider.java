package io.el12stu.relamind.creative.application;

import io.el12stu.relamind.privacy.PiiRedactor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Server-side adapter for Gemini Omni video generation.
 * The API key is only read from server configuration and never returned to the client.
 */
@Component
public class GeminiOmniVideoProvider {

    private static final String API_BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final String API_REVISION = "2026-05-20";
    private static final int MAX_FILE_POLLS = 36;
    private static final long MAX_VIDEO_BYTES = 100L * 1024 * 1024;

    private final RestClient restClient;
    private final String apiKey;
    private final String model;
    private final String ffmpegPath;
    private final PiiRedactor piiRedactor;

    public GeminiOmniVideoProvider(
            @Value("${relamind.video.gemini.api-key:}") String apiKey,
            @Value("${relamind.video.gemini.model:gemini-omni-1.2-flash}") String model,
            @Value("${relamind.video.ffmpeg-path:ffmpeg}") String ffmpegPath,
            PiiRedactor piiRedactor) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
        requestFactory.setReadTimeout(Duration.ofMinutes(4));
        this.restClient = RestClient.builder()
                .baseUrl(API_BASE_URL)
                .requestFactory(requestFactory)
                .build();
        this.apiKey = apiKey;
        this.model = model;
        this.ffmpegPath = ffmpegPath;
        this.piiRedactor = piiRedactor;
    }

    public GeneratedVideo generate(String visualPrompt) {
        requireConfigured();

        Map<String, Object> responseFormat = new LinkedHashMap<>();
        responseFormat.put("type", "video");
        responseFormat.put("delivery", "uri");
        responseFormat.put("aspect_ratio", "9:16");
        responseFormat.put("duration", "10s");
        responseFormat.put("resolution", "720p");

        Map<String, Object> request = Map.of(
                "model", model,
                "input", piiRedactor.redact(visualPrompt).text(),
                "response_format", responseFormat);

        JsonNode interaction;
        try {
            interaction = restClient.post()
                    .uri("/interactions")
                    .header("x-goog-api-key", apiKey)
                    .header("Api-Revision", API_REVISION)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException exception) {
            throw new VideoGenerationProviderException(
                    "Gemini 视频服务暂时无法处理这个请求。", exception);
        }

        if (interaction == null) {
            throw new VideoGenerationProviderException("Gemini 视频服务没有返回结果。");
        }

        JsonNode videoOutput = findVideoOutput(interaction);
        if (videoOutput == null) {
            throw new VideoGenerationProviderException("Gemini 视频服务没有返回可用的视频。");
        }

        String mimeType = text(videoOutput, "mime_type", "video/mp4");
        String inlineData = text(videoOutput, "data", null);
        if (StringUtils.hasText(inlineData)) {
            return new GeneratedVideo("video/mp4", stripAudio(decode(inlineData)));
        }

        String videoUri = text(videoOutput, "uri", null);
        if (!StringUtils.hasText(videoUri)) {
            throw new VideoGenerationProviderException("Gemini 视频服务没有返回视频文件地址。");
        }
        return new GeneratedVideo("video/mp4", stripAudio(downloadVideo(videoUri)));
    }

    public boolean isConfigured() {
        return StringUtils.hasText(apiKey);
    }

    public String model() {
        return model;
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new VideoGenerationUnavailableException(
                    "视频生成还没有配置 Gemini API 密钥。请先配置 GEMINI_API_KEY。");
        }
    }

    private byte[] downloadVideo(String videoUri) {
        URI uri;
        try {
            uri = URI.create(videoUri);
        } catch (IllegalArgumentException exception) {
            throw new VideoGenerationProviderException("Gemini 返回了无效的视频地址。", exception);
        }
        if (!"generativelanguage.googleapis.com".equalsIgnoreCase(uri.getHost())
                || uri.getPath() == null
                || !uri.getPath().startsWith("/v1beta/files/")) {
            throw new VideoGenerationProviderException("Gemini 返回了不受支持的视频地址。");
        }

        String[] pathParts = uri.getPath().split("/");
        String fileName = pathParts[pathParts.length - 1];
        if (fileName.endsWith(":download")) {
            fileName = fileName.substring(0, fileName.length() - ":download".length());
        }
        if (!fileName.matches("[A-Za-z0-9_-]{1,128}")) {
            throw new VideoGenerationProviderException("Gemini 返回了无效的视频文件编号。");
        }

        JsonNode fileInfo = null;
        for (int attempt = 0; attempt < MAX_FILE_POLLS; attempt++) {
            try {
                fileInfo = restClient.get()
                        .uri("/files/{fileName}", fileName)
                        .header("x-goog-api-key", apiKey)
                        .header("Api-Revision", API_REVISION)
                        .retrieve()
                        .body(JsonNode.class);
            } catch (RestClientException exception) {
                throw new VideoGenerationProviderException(
                        "查询 Gemini 视频状态失败。", exception);
            }

            String state = fileInfo == null ? "" : text(fileInfo, "state", "");
            if ("ACTIVE".equalsIgnoreCase(state)) {
                break;
            }
            if ("FAILED".equalsIgnoreCase(state)) {
                throw new VideoGenerationProviderException("Gemini 视频生成失败，请稍后重试。");
            }
            if (attempt + 1 < MAX_FILE_POLLS) {
                try {
                    Thread.sleep(Duration.ofSeconds(5));
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new VideoGenerationProviderException("视频生成已中断。", exception);
                }
            }
        }

        if (fileInfo == null || !"ACTIVE".equalsIgnoreCase(text(fileInfo, "state", ""))) {
            throw new VideoGenerationProviderException("等待 Gemini 视频处理超时，请稍后重试。");
        }

        try {
            byte[] bytes = restClient.get()
                    .uri(uri)
                    .header("x-goog-api-key", apiKey)
                    .header("Api-Revision", API_REVISION)
                    .accept(MediaType.APPLICATION_OCTET_STREAM, MediaType.valueOf("video/mp4"))
                    .retrieve()
                    .body(byte[].class);
            if (bytes == null || bytes.length == 0) {
                throw new VideoGenerationProviderException("Gemini 返回了空的视频文件。");
            }
            return bytes;
        } catch (RestClientException exception) {
            throw new VideoGenerationProviderException("下载 Gemini 视频失败。", exception);
        }
    }

    private JsonNode findVideoOutput(JsonNode interaction) {
        JsonNode direct = interaction.path("output_video");
        if (direct.isObject()) {
            return direct;
        }
        for (JsonNode step : interaction.path("steps")) {
            for (JsonNode content : step.path("content")) {
                if ("video".equalsIgnoreCase(text(content, "type", ""))) {
                    return content;
                }
            }
        }
        return null;
    }

    private String text(JsonNode node, String field, String fallback) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? fallback : value.asText(fallback);
    }

    private byte[] decode(String base64) {
        try {
            return Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException exception) {
            throw new VideoGenerationProviderException("Gemini 返回了无法读取的视频内容。", exception);
        }
    }

    private byte[] stripAudio(byte[] videoBytes) {
        if (videoBytes.length == 0 || videoBytes.length > MAX_VIDEO_BYTES) {
            throw new VideoGenerationProviderException("Gemini 返回的视频文件大小无效。");
        }

        Path input = null;
        Path output = null;
        Process process = null;
        try {
            input = Files.createTempFile("relamind-video-", ".mp4");
            output = Files.createTempFile("relamind-video-silent-", ".mp4");
            Files.write(input, videoBytes);
            process = new ProcessBuilder(
                    ffmpegPath,
                    "-nostdin",
                    "-y",
                    "-v", "error",
                    "-i", input.toString(),
                    "-map", "0:v:0",
                    "-c:v", "copy",
                    "-an",
                    "-movflags", "+faststart",
                    "-f", "mp4",
                    output.toString())
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();

            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new VideoGenerationProviderException("静音处理视频超时，请稍后重试。");
            }
            if (process.exitValue() != 0 || Files.size(output) == 0) {
                throw new VideoGenerationProviderException("无法移除生成视频中的音轨。");
            }
            return Files.readAllBytes(output);
        } catch (VideoGenerationProviderException exception) {
            throw exception;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new VideoGenerationProviderException("静音处理视频已中断。", exception);
        } catch (Exception exception) {
            throw new VideoGenerationProviderException(
                    "静音处理视频失败，请检查 FFmpeg 是否已安装。", exception);
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
            deleteIfExists(input);
            deleteIfExists(output);
        }
    }

    private void deleteIfExists(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
            // Best-effort cleanup; never replace the provider result or failure.
        }
    }

    public record GeneratedVideo(String mimeType, byte[] bytes) {}

    public static class VideoGenerationUnavailableException extends RuntimeException {
        public VideoGenerationUnavailableException(String message) {
            super(message);
        }
    }

    public static class VideoGenerationProviderException extends RuntimeException {
        public VideoGenerationProviderException(String message) {
            super(message);
        }

        public VideoGenerationProviderException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
