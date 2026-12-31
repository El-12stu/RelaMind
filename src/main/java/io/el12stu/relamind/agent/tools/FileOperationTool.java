package io.el12stu.relamind.agent.tools;

import cn.hutool.core.io.FileUtil;
import io.el12stu.relamind.file.FileConstant;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * 文件操作工具类（提供文件读写功能）
 */
public class FileOperationTool {

    private final Path fileDirectory = Path.of(FileConstant.FILE_SAVE_DIR, "file").toAbsolutePath().normalize();

    @Tool(description = "Read content from a file")
    public String readFile(@ToolParam(description = "Name of a file to read") String fileName) {
        try {
            Path file = resolveFile(fileName);
            if (Files.isSymbolicLink(file) || !Files.exists(file, LinkOption.NOFOLLOW_LINKS)
                    || !file.toRealPath().startsWith(fileDirectory.toRealPath())) {
                return "Error reading file: file does not exist in the allowed directory";
            }
            return FileUtil.readUtf8String(file.toFile());
        } catch (Exception e) {
            return "Error reading file: " + safeMessage(e);
        }
    }

    @Tool(description = "Write content to a file")
    public String writeFile(@ToolParam(description = "Name of the file to write") String fileName,
                            @ToolParam(description = "Content to write to the file") String content
    ) {
        try {
            Files.createDirectories(fileDirectory);
            Path file = resolveFile(fileName);
            if (Files.isSymbolicLink(file)) {
                return "{\"success\":false,\"error\":\"symbolic links are not allowed\"}";
            }
            if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)
                    && !file.toRealPath().startsWith(fileDirectory.toRealPath())) {
                return "{\"success\":false,\"error\":\"file is outside the allowed directory\"}";
            }
            FileUtil.writeUtf8String(content, file.toFile());
            // 返回 JSON 格式的文件信息，便于前端显示下载链接
            return String.format("{\"success\":true,\"type\":\"file\",\"fileName\":\"%s\",\"message\":\"文件已成功保存\"}",
                    fileName.replace("\\", "\\\\").replace("\"", "\\\""));
        } catch (Exception e) {
            return String.format("{\"success\":false,\"error\":\"%s\"}", 
                    safeMessage(e).replace("\\", "\\\\").replace("\"", "\\\""));
        }
    }

    private Path resolveFile(String fileName) {
        if (fileName == null || fileName.isBlank() || fileName.contains("/") || fileName.contains("\\")
                || fileName.equals(".") || fileName.equals("..")) {
            throw new IllegalArgumentException("only a plain file name is allowed");
        }
        Path file = fileDirectory.resolve(fileName).normalize();
        if (!file.startsWith(fileDirectory)) {
            throw new IllegalArgumentException("file is outside the allowed directory");
        }
        return file;
    }

    private String safeMessage(Exception exception) {
        return exception.getMessage() == null ? "operation failed" : exception.getMessage();
    }
}
