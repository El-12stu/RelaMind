package io.el12stu.relamind.agent.task;

import io.el12stu.relamind.TestDatabase;
import io.el12stu.relamind.creative.application.GeminiOmniVideoProvider.GeneratedVideo;
import io.el12stu.relamind.creative.application.MemoryVideoService;
import io.el12stu.relamind.diary.application.DiaryService;
import io.el12stu.relamind.diary.persistence.DiaryRepository;
import io.el12stu.relamind.privacy.PiiRedactionContext;
import io.el12stu.relamind.privacy.PiiRedactor;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static io.el12stu.relamind.agent.task.PersonalTask.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TaskRuntimeTest {
    @TempDir Path temporary;

    private DataSource h2() {
        var dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:file:" + temporary.resolve("tasks"));
        return dataSource;
    }

    static TaskStore store(DataSource source) {
        var target = new TaskStore(new JdbcTemplate(source), JsonMapper.builder().findAndAddModules().build());
        var proxy = new ProxyFactory(target);
        proxy.addAdvice(new TransactionInterceptor(new JdbcTransactionManager(source),
                new AnnotationTransactionAttributeSource()));
        return (TaskStore) proxy.getProxy();
    }

    @Test
    void h2ApprovalResumesWithNewGraphAndSaver() throws Exception {
        assertVideoRecovery(h2());
    }

    static void assertVideoRecovery(DataSource source) throws Exception {
        TestDatabase.migrate(source);
        var jdbc = new JdbcTemplate(source);
        var repository = new DiaryRepository(jdbc);
        var firstStore = store(source);
        var video = mock(MemoryVideoService.class);
        var draft = new Draft(UUID.randomUUID(), "一段回忆", List.of("画面一"), "silent animation");
        when(video.prepare(any())).thenReturn(draft);
        byte[] bytes = {1, 2, 3};
        when(video.render(draft)).thenReturn(new GeneratedVideo("video/mp4", bytes));
        var task = firstStore.create("owner", videoInput());

        new VideoTaskGraph(source, firstStore, repository, video, "Asia/Shanghai")
                .run(firstStore.claim().orElseThrow());

        assertEquals(Status.AWAITING_APPROVAL, firstStore.find("owner", task.id()).orElseThrow().status());
        assertTrue(firstStore.find("other", task.id()).isEmpty());
        verify(video, never()).render(any());
        assertFalse(firstStore.approve("other", task.id(), draft.version()));
        assertFalse(firstStore.approve("owner", task.id(), UUID.randomUUID()));
        assertTrue(firstStore.approve("owner", task.id(), draft.version()));
        assertTrue(firstStore.approve("owner", task.id(), draft.version()));

        var secondStore = store(source);
        new VideoTaskGraph(source, secondStore, repository, video, "Asia/Shanghai")
                .run(secondStore.claim().orElseThrow());

        assertEquals(Status.SUCCEEDED, secondStore.find("owner", task.id()).orElseThrow().status());
        assertArrayEquals(bytes, secondStore.artifact("owner", task.id()).orElseThrow());
        assertTrue(secondStore.artifact("other", task.id()).isEmpty());
        assertTrue(secondStore.claim().isEmpty());
        verify(video, times(1)).prepare(any());
        verify(video, times(1)).render(draft);
        var allEvents = secondStore.events(task.id(), 0);
        assertTrue(allEvents.stream().anyMatch(event -> event.type().equals("approval.required")));
        assertEquals(List.of("video.submitted", "task.completed"),
                allEvents.subList(allEvents.size() - 2, allEvents.size()).stream().map(Event::type).toList());
        assertEquals(allEvents.subList(2, allEvents.size()),
                secondStore.events(task.id(), allEvents.get(1).sequence()));
        assertNull(jdbc.queryForObject("select input_json from relamind_tasks where id = ?",
                String.class, task.id().toString()));
    }

    @Test
    void doesNotRepeatSubmissionAfterWorkerDisappears() {
        var ds = h2();
        TestDatabase.migrate(ds);
        var store = store(ds);
        var task = store.create("owner", videoInput());
        var draft = new Draft(UUID.randomUUID(), "d", List.of("s"), "prompt");
        var prepare = store.claim().orElseThrow();
        store.saveDraft(prepare, draft);
        store.awaitApproval(prepare);
        assertTrue(store.approve("owner", task.id(), draft.version()));
        var render = store.claim().orElseThrow();
        assertTrue(store.beginSubmission(render));
        assertFalse(store.cancel("owner", task.id()));
        new JdbcTemplate(ds).update("update relamind_tasks set lease_until = ?",
                java.sql.Timestamp.from(java.time.Instant.EPOCH));

        assertTrue(store(ds).claim().isEmpty());
        assertEquals(Status.OUTCOME_UNKNOWN, store.find("owner", task.id()).orElseThrow().status());
        assertFalse(store.beginSubmission(render));
    }

    @Test
    void cancellingDraftPreventsPaidDispatch() {
        var ds = h2();
        TestDatabase.migrate(ds);
        var store = store(ds);
        var task = store.create("owner", videoInput());
        var work = store.claim().orElseThrow();
        var draft = new Draft(UUID.randomUUID(), "t", List.of("s"), "prompt");
        store.saveDraft(work, draft);
        store.awaitApproval(work);
        assertTrue(store.cancel("owner", task.id()));
        assertFalse(store.approve("owner", task.id(), draft.version()));
        assertTrue(store.claim().isEmpty());
    }

    @Test
    void reactAgentExecutesTwoReadOnlyCallsAndValidatesCitations() throws Exception {
        var ds = h2();
        TestDatabase.migrate(ds);
        var store = store(ds);
        var repository = new DiaryRepository(new JdbcTemplate(ds));
        var today = LocalDate.now();
        store.create("owner", new Input(Kind.PERSONAL_REVIEW, "什么时候开始跑步", today.minusMonths(6), today,
                List.of(), List.of(new Source("运动报告", "六月开始慢跑。")), null, true, null));
        var work = store.claim().orElseThrow();
        ChatModel model = mock(ChatModel.class);
        when(model.getOptions()).thenReturn(OpenAiChatOptions.builder().model("fixture").build());
        AtomicInteger turns = new AtomicInteger();
        when(model.call(any(org.springframework.ai.chat.prompt.Prompt.class))).thenAnswer(invocation -> {
            var prompt = invocation.getArgument(0, org.springframework.ai.chat.prompt.Prompt.class);
            int index = turns.getAndIncrement();
            if (index == 0) return tool("1", "read_imported_source", "{\"index\":1,\"offset\":0}");
            assertTrue(prompt.getInstructions().stream().anyMatch(ToolResponseMessage.class::isInstance));
            if (index == 1) return tool("2", "get_period_stats", "{}");
            return new ChatResponse(List.of(new Generation(new AssistantMessage(
                    "{\"answer\":\"运动报告显示六月开始慢跑。\",\"evidenceIds\":[\"source-1-0\"]}"))));
        });
        @SuppressWarnings("unchecked")
        ObjectProvider<VectorStore> vectors = mock(ObjectProvider.class);
        var review = new PersonalReviewAgent(model, vectors, repository, new DiaryService(repository, "owner"), store,
                new PiiRedactionContext(new PiiRedactor("")), "Asia/Shanghai", "").run(work);
        assertEquals(3, turns.get());
        assertEquals("运动报告", review.evidence().getFirst().label());
        assertEquals("六月开始慢跑。", review.evidence().getFirst().excerpt());
        store.completeReview(work, review);
        assertEquals(Status.SUCCEEDED, store.find("owner", work.id()).orElseThrow().status());
    }

    @Test
    void agentRetrievesOnlyRelevantChunksInsideTheNarrowedDateAndOwner() throws Exception {
        var ds = h2();
        TestDatabase.migrate(ds);
        var jdbc = new JdbcTemplate(ds);
        var store = store(ds);
        var repository = new DiaryRepository(jdbc);
        var zone = ZoneId.of("Asia/Shanghai");
        var today = LocalDate.now(zone);
        var runDate = today.minusWeeks(2);
        String longDiary = "今天开始跑步，到了操场跑了三圈。" + "在学校读书和练习课程。".repeat(200);
        var goodEntry = repository.create("owner", longDiary, null, List.of());
        var tooOld = repository.create("owner", "跑步，日期超出范围", null, List.of());
        jdbc.update("update relamind_diary_entries set created_at = ? where id = ?",
                java.sql.Timestamp.from(runDate.atStartOfDay(zone).toInstant()), goodEntry.id().toString());
        jdbc.update("update relamind_diary_entries set created_at = ? where id = ?",
                java.sql.Timestamp.from(today.minusMonths(2).atStartOfDay(zone).toInstant()), tooOld.id().toString());

        var embedding = mock(EmbeddingModel.class);
        when(embedding.embed(any(Document.class))).thenAnswer(call ->
                call.<Document>getArgument(0).getText().contains("跑步") ? new float[]{1, 0} : new float[]{0, 1});
        when(embedding.embed(anyString())).thenReturn(new float[]{1, 0});
        var vectorStore = SimpleVectorStore.builder(embedding).build();
        vectorStore.add(List.of(new Document("outside-owner", "跑步，其他人的记录", java.util.Map.of(
                "type", "diary", "ownerId", "other", "createdMillis", runDate.atStartOfDay(zone).toInstant().toEpochMilli()))));
        var diaryService = new DiaryService(repository, "owner");
        ReflectionTestUtils.setField(diaryService, "vectorStore", vectorStore);

        store.create("owner", new Input(Kind.PERSONAL_REVIEW, "最近一个月的跑步证据", today.minusMonths(6), today,
                List.of(), List.of(), null, true, null));
        var work = store.claim().orElseThrow();
        ChatModel model = mock(ChatModel.class);
        when(model.getOptions()).thenReturn(OpenAiChatOptions.builder().model("fixture").build());
        AtomicInteger turns = new AtomicInteger();
        when(model.call(any(org.springframework.ai.chat.prompt.Prompt.class))).thenAnswer(invocation -> {
            if (turns.getAndIncrement() == 0) {
                return tool("1", "search_diary_passages",
                        "{\"query\":\"跑步\",\"from\":\"" + today.minusMonths(1) + "\"}");
            }
            var prompt = invocation.getArgument(0, org.springframework.ai.chat.prompt.Prompt.class);
            var toolResult = prompt.getInstructions().stream().filter(ToolResponseMessage.class::isInstance)
                    .map(ToolResponseMessage.class::cast).findFirst().orElseThrow().toString();
            assertTrue(toolResult.contains("跑了三圈"));
            assertFalse(toolResult.contains("日期超出范围"));
            assertFalse(toolResult.contains("其他人的记录"));
            return new ChatResponse(List.of(new Generation(new AssistantMessage(
                    "{\"answer\":\"开始跑步\",\"evidenceIds\":[\"" + goodEntry.id() + "\"]}"))));
        });
        @SuppressWarnings("unchecked")
        ObjectProvider<VectorStore> vectors = mock(ObjectProvider.class);
        when(vectors.getIfAvailable()).thenReturn(vectorStore);
        var review = new PersonalReviewAgent(model, vectors, repository, diaryService, store,
                new PiiRedactionContext(new PiiRedactor("")), "Asia/Shanghai", "").run(work);
        assertEquals(goodEntry.id(), review.evidence().getFirst().diaryId());
        assertEquals(runDate, review.evidence().getFirst().date());
        assertTrue(review.evidence().getFirst().excerpt().length() < longDiary.length());
    }

    private static ChatResponse tool(String id, String name, String args) {
        return new ChatResponse(List.of(new Generation(AssistantMessage.builder().toolCalls(List.of(
                new AssistantMessage.ToolCall(id, "function", name, args))).build())));
    }

    private static Input videoInput() {
        return new Input(Kind.MEMORY_VIDEO, "", null, null, List.of(),
                List.of(new Source("报告", "已授权资料")), "paper-cut", true, null);
    }
}
