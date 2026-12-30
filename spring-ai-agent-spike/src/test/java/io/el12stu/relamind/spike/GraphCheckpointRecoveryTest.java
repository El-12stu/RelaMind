package io.el12stu.relamind.spike;

import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.checkpoint.savers.h2.CreateOption;
import com.alibaba.cloud.ai.graph.checkpoint.savers.h2.H2Saver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GraphCheckpointRecoveryTest {

    @TempDir
    Path tempDirectory;

    @Test
    void resumesAfterAnInterruptedNodeUsingANewGraphAndSaverInstance() throws Exception {
        String jdbcUrl = "jdbc:h2:file:" + tempDirectory.resolve("agent-checkpoints");
        AtomicInteger analysisCalls = new AtomicInteger();
        AtomicInteger renderCalls = new AtomicInteger();
        StateGraph stateGraph = new StateGraph()
                .addNode("analyze", state -> {
                    analysisCalls.incrementAndGet();
                    return CompletableFuture.completedFuture(Map.of(
                            "selectedEntryIds", List.of("entry-1", "entry-2"),
                            "analysis", "two selected diary entries"));
                })
                .addNode("render", state -> {
                    renderCalls.incrementAndGet();
                    return CompletableFuture.completedFuture(Map.of(
                            "result", "rendered from " + state.value("analysis").orElseThrow()));
                })
                .addEdge(StateGraph.START, "analyze")
                .addEdge("analyze", "render")
                .addEdge("render", StateGraph.END);

        CompiledGraph firstGraph = compile(stateGraph, saver(jdbcUrl), "analyze");
        RunnableConfig runConfig = RunnableConfig.builder()
                .threadId("recovery-case-1")
                .build();

        var interruptedState = firstGraph.invoke(Map.of("requestId", "request-1"), runConfig)
                .orElseThrow();

        assertEquals("two selected diary entries",
                interruptedState.value("analysis").orElseThrow());
        assertEquals("render", firstGraph.getState(runConfig).config().nextNode().orElseThrow());

        CompiledGraph restartedGraph = compile(stateGraph, saver(jdbcUrl), null);
        RunnableConfig resumeConfig = RunnableConfig.builder()
                .threadId("recovery-case-1")
                .resume()
                .build();
        var resumedState = restartedGraph.invoke(Map.of(), resumeConfig).orElseThrow();

        assertEquals("rendered from two selected diary entries",
                resumedState.value("result").orElseThrow());
        assertEquals(1, analysisCalls.get());
        assertEquals(1, renderCalls.get());
    }

    private static CompiledGraph compile(
            StateGraph graph,
            H2Saver saver,
            String interruptAfterNode) throws Exception {
        CompileConfig.Builder config = CompileConfig.builder()
                .saverConfig(SaverConfig.builder().register(saver).build());
        if (interruptAfterNode != null) {
            config.interruptAfter(interruptAfterNode);
        }
        return graph.compile(config.build());
    }

    private static H2Saver saver(String jdbcUrl) {
        return H2Saver.builder()
                .jdbcUrl(jdbcUrl)
                .user("sa")
                .password("")
                .createOption(CreateOption.CREATE_IF_NOT_EXISTS)
                .build();
    }
}
