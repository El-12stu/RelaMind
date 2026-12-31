package io.el12stu.relamind.agent.tools;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ToolRegistrationTest {

    @Test
    void exposesOnlyMcpToolsWhoseExactNamesAreAllowlisted() {
        ToolRegistration registration = new ToolRegistration();
        ReflectionTestUtils.setField(registration, "searchApiKey", "test-key");
        ReflectionTestUtils.setField(registration, "allowedMcpTools", "read_health, read_music");

        ToolCallback readHealth = tool("read_health");
        ToolCallback writeDiary = tool("write_diary");
        ToolCallbackProvider provider = mock(ToolCallbackProvider.class);
        when(provider.getToolCallbacks()).thenReturn(new ToolCallback[]{
                readHealth,
                writeDiary
        });
        ObjectProvider<ToolCallbackProvider> providers = mock();
        when(providers.orderedStream()).thenReturn(Stream.of(provider));

        String[] registeredNames = Arrays.stream(registration.allTools(providers))
                .map(callback -> callback.getToolDefinition().name())
                .toArray(String[]::new);

        assertTrue(Arrays.asList(registeredNames).contains("read_health"));
        assertFalse(Arrays.asList(registeredNames).contains("write_diary"));
    }

    private ToolCallback tool(String name) {
        ToolCallback callback = mock(ToolCallback.class);
        when(callback.getToolDefinition()).thenReturn(ToolDefinition.builder()
                .name(name)
                .description("Test tool")
                .inputSchema("{}")
                .build());
        return callback;
    }
}
