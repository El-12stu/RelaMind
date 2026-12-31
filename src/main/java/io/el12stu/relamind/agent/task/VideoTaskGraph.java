package io.el12stu.relamind.agent.task;

import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.checkpoint.savers.h2.H2Saver;
import com.alibaba.cloud.ai.graph.checkpoint.savers.postgresql.PostgresSaver;
import com.alibaba.cloud.ai.graph.streaming.RunEvent;
import io.el12stu.relamind.creative.application.MemoryVideoService;
import io.el12stu.relamind.creative.model.MemoryVideoRequest;
import io.el12stu.relamind.diary.persistence.DiaryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.ZoneId;
import java.util.Map;

import static com.alibaba.cloud.ai.graph.action.AsyncNodeActionWithConfig.node_async;
import static io.el12stu.relamind.agent.task.PersonalTask.*;

@Component
@DependsOn("flywayInitializer")
public class VideoTaskGraph {
    private static final String DRAFT = "draft";
    private static final String RENDER = "render";
    private static final String WORK = "relamind-work";
    private final TaskStore store;
    private final CompiledGraph graph;

    public VideoTaskGraph(DataSource dataSource, TaskStore store, DiaryRepository diaries, MemoryVideoService videos,
            @Value("${relamind.diary.zone-id:Asia/Shanghai}") String timezone) throws Exception {
        this.store = store;
        ZoneId zone = ZoneId.of(timezone);
        BaseCheckpointSaver saver;
        try (var connection = dataSource.getConnection()) {
            saver = switch (connection.getMetaData().getDatabaseProductName()) {
                case "PostgreSQL" -> PostgresSaver.builder().datasource(dataSource)
                        .createOption(com.alibaba.cloud.ai.graph.checkpoint.savers.postgresql.CreateOption.CREATE_IF_NOT_EXISTS)
                        .build();
                case "H2" -> H2Saver.builder().dataSource(dataSource)
                        .createOption(com.alibaba.cloud.ai.graph.checkpoint.savers.h2.CreateOption.CREATE_IF_NOT_EXISTS)
                        .build();
                default -> throw new IllegalStateException("Unsupported task checkpoint database");
            };
        }
        graph = new StateGraph()
                .addNode(DRAFT, node_async((state, config) -> {
                    Work work = work(config);
                    if (work.draft() == null) {
                        var input = work.input();
                        var moments = input.diaryIds().stream()
                                .map(id -> diaries.findById(work.ownerId(), id)
                                        .orElseThrow(() -> new IllegalArgumentException("所选日记已不存在")))
                                .map(entry -> new MemoryVideoRequest.DiaryMoment(entry.createdAt().atZone(zone)
                                        .toLocalDate().toString(), entry.mood(), entry.tags(),
                                        entry.content().substring(0, Math.min(700, entry.content().length()))))
                                .toList();
                        var sources = input.sources().stream()
                                .map(source -> new MemoryVideoRequest.ImportedSource(source.name(), source.text())).toList();
                        store.saveDraft(work, videos.prepare(new MemoryVideoRequest(input.externalProcessingConfirmed(),
                                input.style(), input.question(), moments, sources)));
                    }
                    return Map.of();
                }))
                .addNode(RENDER, node_async((state, config) -> {
                    Work work = work(config);
                    if (!work.approved() || work.draft() == null || !store.beginSubmission(work)) {
                        throw new IllegalStateException("Video submission requires an active approved task");
                    }
                    store.completeVideo(work, videos.render(work.draft()).bytes());
                    return Map.of();
                }))
                .addEdge(StateGraph.START, DRAFT)
                .addEdge(DRAFT, RENDER)
                .addEdge(RENDER, StateGraph.END)
                .compile(CompileConfig.builder().interruptAfter(DRAFT)
                        .saverConfig(SaverConfig.builder().register(saver).build()).build());
    }

    void run(Work work) {
        var builder = RunnableConfig.builder().threadId(work.id().toString()).addMetadata(WORK, work)
                .checkpointsNumRetained(4);
        var inputs = Map.<String, Object>of("taskId", work.id().toString());
        if (work.approved()) {
            if (graph.stateOf(builder.build()).isEmpty()) {
                throw new IllegalStateException("Missing approved task checkpoint");
            }
            builder.resume();
            inputs = Map.of();
        } else if (graph.stateOf(builder.build()).flatMap(state -> state.config().nextNode()).filter(RENDER::equals)
                .isPresent()) {
            store.awaitApproval(work);
            return;
        }
        var ending = graph.streamEvents(inputs, builder.build())
                .doOnNext(event -> {
                    if (event.type() == RunEvent.Type.NODE_STARTED && !work.approved()) {
                        store.progress(work, "storyboard.started", "正在整理分镜");
                    }
                })
                .filter(event -> event.type() == RunEvent.Type.RUN_FAILED || event.type() == RunEvent.Type.RUN_CANCELLED
                        || event.type() == RunEvent.Type.RUN_PAUSED || event.type() == RunEvent.Type.RUN_COMPLETED)
                .blockLast(Duration.ofMinutes(7));
        if (ending == null || ending.type() == RunEvent.Type.RUN_FAILED
                || ending.type() == RunEvent.Type.RUN_CANCELLED) {
            throw new IllegalStateException("Video workflow did not complete its current phase");
        }
        if (!work.approved()) {
            if (graph.stateOf(builder.build()).flatMap(state -> state.config().nextNode()).filter(RENDER::equals)
                    .isEmpty()) throw new IllegalStateException("Missing approval checkpoint");
            store.awaitApproval(work);
        }
    }

    private static Work work(RunnableConfig config) {
        return (Work) config.metadata(WORK).orElseThrow();
    }
}
