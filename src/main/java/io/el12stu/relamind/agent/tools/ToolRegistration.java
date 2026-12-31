package io.el12stu.relamind.agent.tools;

import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 集中的工具注册类
 */
@Configuration
public class ToolRegistration {

    @Value("${search-api.api-key}")
    private String searchApiKey;

    @Value("${relamind.mcp.allowed-tools:}")
    private String allowedMcpTools;

    @Bean
    public ToolCallback[] allTools(ObjectProvider<ToolCallbackProvider> externalProviders) {
        FileOperationTool fileOperationTool = new FileOperationTool();
        WebSearchTool webSearchTool = new WebSearchTool(searchApiKey);
        WebScrapingTool webScrapingTool = new WebScrapingTool();
        ResourceDownloadTool resourceDownloadTool = new ResourceDownloadTool();
        PDFGenerationTool pdfGenerationTool = new PDFGenerationTool();
        TerminateTool terminateTool = new TerminateTool();
        List<ToolCallback> callbacks = new ArrayList<>(List.of(ToolCallbacks.from(
                fileOperationTool,
                webSearchTool,
                webScrapingTool,
                resourceDownloadTool,
                pdfGenerationTool,
                terminateTool
        )));
        Set<String> allowlistedMcpTools = Arrays.stream(allowedMcpTools.split(","))
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .collect(Collectors.toSet());
        externalProviders.orderedStream()
                .map(ToolCallbackProvider::getToolCallbacks)
                .flatMap(Arrays::stream)
                .filter(callback -> allowlistedMcpTools.contains(
                        callback.getToolDefinition().name()))
                .forEach(callbacks::add);

        Set<String> names = new HashSet<>();
        for (ToolCallback callback : callbacks) {
            String name = callback.getToolDefinition().name();
            if (!names.add(name)) {
                throw new IllegalStateException(
                        "Duplicate tool name '" + name + "'; rename the MCP tool before enabling its server");
            }
        }
        return callbacks.toArray(ToolCallback[]::new);
    }
}
