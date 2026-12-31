package io.el12stu.relamind.agent.task;

import io.el12stu.relamind.chat.session.SessionChatContext;
import io.el12stu.relamind.creative.application.GeminiOmniVideoProvider;
import io.el12stu.relamind.diary.persistence.DiaryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static io.el12stu.relamind.agent.task.PersonalTask.*;

@Service
public class TaskService {
    private final TaskStore store;
    private final DiaryRepository diaries;
    private final GeminiOmniVideoProvider video;
    private final String owner;
    private final ZoneId zone;

    public TaskService(TaskStore store, DiaryRepository diaries, GeminiOmniVideoProvider video,
            SessionChatContext context, @Value("${relamind.diary.zone-id:Asia/Shanghai}") String timezone) {
        this.store = store;
        this.diaries = diaries;
        this.video = video;
        this.owner = context.ownerId();
        this.zone = ZoneId.of(timezone);
    }

    public View createReviewFromChat(String question) {
        return create(new Input(Kind.PERSONAL_REVIEW, question, null, null, List.of(), List.of(), null, true, null, null));
    }

    public View create(Input input) {
        if (input == null || input.kind() == null || !input.externalProcessingConfirmed()) {
            throw new IllegalArgumentException("请先确认所选资料可用于本次 AI 处理");
        }
        if (input.kind() == Kind.MEMORY_VIDEO && input.activityCsv() != null) {
            throw new IllegalArgumentException("运动 CSV 仅用于资料回顾");
        }
        LocalDate today = LocalDate.now(zone);
        var earliest = today.minusYears(20);
        var latest = today.plusDays(1);
        var records = input.activityCsv() == null ? List.<ActivityCsv.Row>of() : ActivityCsv.parse(input.activityCsv());
        if (records.stream().anyMatch(row -> row.date().isBefore(earliest) || row.date().isAfter(latest))) {
            throw new IllegalArgumentException("运动 CSV 中存在超出支持范围的日期");
        }
        var from = input.from() != null ? input.from() : records.stream().map(ActivityCsv.Row::date)
                .min(LocalDate::compareTo).orElse(today.minusYears(10));
        var to = input.to() != null ? input.to() : records.stream().map(ActivityCsv.Row::date)
                .max(LocalDate::compareTo).orElse(today);
        if (from.isAfter(to) || from.isBefore(earliest) || to.isAfter(latest)) {
            throw new IllegalArgumentException("日期范围无效");
        }
        var selectedRecords = records.stream().filter(row -> !row.date().isBefore(from) && !row.date().isAfter(to)).toList();
        if (!records.isEmpty() && selectedRecords.isEmpty()) {
            throw new IllegalArgumentException("所选日期范围内没有 CSV 运动记录");
        }
        String question = input.question() == null ? "" : input.question().strip();
        var ids = input.diaryIds() == null ? List.<UUID>of() : input.diaryIds();
        var sources = input.sources() == null ? List.<Source>of() : input.sources();
        if (ids.size() > 20 || ids.stream().anyMatch(java.util.Objects::isNull) || sources.size() > 5
                || sources.stream().anyMatch(s -> s == null || s.name() == null || s.name().isBlank()
                        || s.name().length() > 255 || s.text() == null || s.text().isBlank())
                || sources.stream().mapToLong(s -> s.text().length()).sum() > 12000) {
            throw new IllegalArgumentException("所选资料超出数量或长度限制");
        }
        ids = ids.stream().distinct().toList();
        if (input.kind() == Kind.MEMORY_VIDEO) {
            if (!video.isConfigured()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "视频服务未配置");
            }
            if (input.style() == null || !Set.of("paper-cut", "watercolor", "soft-cartoon").contains(input.style())
                    || question.length() > 500 || (ids.isEmpty() && sources.isEmpty())) {
                throw new IllegalArgumentException("请检查短片风格和素材");
            }
        } else {
            if (!ids.isEmpty()) throw new IllegalArgumentException("资料回顾使用日期范围选择日记");
            if (question.isBlank() || question.length() > 2000) {
                throw new IllegalArgumentException("回顾问题应为 1–2000 字");
            }
        }
        for (UUID id : ids) {
            var date = diaries.findById(owner, id).orElseThrow(() -> notFound()).createdAt().atZone(zone).toLocalDate();
            if (date.isBefore(from) || date.isAfter(to)) throw new IllegalArgumentException("所选日记超出日期范围");
        }
        if (input.previousTaskId() != null
                && (input.kind() != Kind.PERSONAL_REVIEW || get(input.previousTaskId()).review() == null)) {
            throw new IllegalArgumentException("上一次回顾未完成");
        }
        return store.create(owner, new Input(input.kind(), question, from, to, ids, List.copyOf(sources),
                input.style(), true, input.previousTaskId(),
                input.activityCsv() == null ? null : new Source(input.activityCsv().name(), null)), selectedRecords, zone);
    }

    public View get(UUID id) {
        return store.find(owner, id).orElseThrow(TaskService::notFound);
    }

    public List<View> list() {
        return store.list(owner);
    }

    public List<Event> events(UUID id, long after) {
        get(id);
        return store.events(id, after);
    }

    public View approve(UUID id, UUID version) {
        get(id);
        if (!store.approve(owner, id, version)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "分镜版本或任务状态已变化");
        }
        return get(id);
    }

    public View cancel(UUID id) {
        get(id);
        if (!store.cancel(owner, id)) throw new ResponseStatusException(HttpStatus.CONFLICT, "当前任务无法停止");
        return get(id);
    }

    public byte[] artifact(UUID id) {
        return store.artifact(owner, id).orElseThrow(TaskService::notFound);
    }

    public Map<String, Object> videoStatus() {
        return Map.of("configured", video.isConfigured(), "model", video.model());
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到这项任务或资料");
    }
}
