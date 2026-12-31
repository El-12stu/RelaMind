package io.el12stu.relamind.agent.task;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static io.el12stu.relamind.agent.task.PersonalTask.*;

@Repository
public class TaskStore {
    private static final Duration LEASE = Duration.ofMinutes(10);
    private final JdbcTemplate jdbc;
    private final JsonMapper json;
    private final TaskActivityRepository activities;

    public TaskStore(JdbcTemplate jdbc, JsonMapper json, TaskActivityRepository activities) {
        this.jdbc = jdbc;
        this.json = json;
        this.activities = activities;
    }

    @Transactional
    public View create(String owner, Input input, List<ActivityCsv.Row> records, ZoneId zone) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into relamind_tasks (id, owner_id, kind, status, input_json, created_at)
                values (?, ?, ?, 'QUEUED', ?, ?)
                """, id.toString(), owner, input.kind().name(), json.writeValueAsString(input), now());
        activities.save(id, records, zone);
        append(id, "task.queued", "已加入任务队列");
        return new View(id, input.kind(), Status.QUEUED, null, null);
    }

    public List<View> list(String owner) {
        return jdbc.query("""
                select id, kind, status, null as preview_json, null as result_json
                from relamind_tasks where owner_id = ?
                order by created_at desc, id desc limit 25
                """, this::view, owner);
    }

    public Optional<View> find(String owner, UUID id) {
        return jdbc.query("select * from relamind_tasks where owner_id = ? and id = ?",
                this::view, owner, id.toString()).stream().findFirst();
    }

    public List<Event> events(UUID id, long after) {
        return jdbc.query("""
                select sequence, type, message from relamind_task_events
                where task_id = ? and sequence > ? order by sequence limit 100
                """, (rs, row) -> new Event(rs.getLong(1), rs.getString(2), rs.getString(3)), id.toString(), after);
    }

    public Optional<byte[]> artifact(String owner, UUID id) {
        return jdbc.query("""
                select v.content from relamind_task_video v join relamind_tasks t on t.id = v.task_id
                where t.owner_id = ? and t.id = ? and t.status = 'SUCCEEDED'
                """, (rs, row) -> rs.getBytes(1), owner, id.toString()).stream().findFirst();
    }

    @Transactional
    public Optional<Work> claim() {
        var candidates = jdbc.query("""
                select id, owner_id, input_json, preview_json, approved, submission_started
                from relamind_tasks where status = 'QUEUED' or (status = 'RUNNING' and lease_until < ?)
                order by created_at, id limit 1 for update
                """, (rs, row) -> new Candidate(UUID.fromString(rs.getString("id")), rs.getString("owner_id"),
                rs.getString("input_json"), rs.getString("preview_json"), rs.getBoolean("approved"),
                rs.getBoolean("submission_started")), now());
        if (candidates.isEmpty()) return Optional.empty();
        var candidate = candidates.getFirst();
        UUID id = candidate.id();
        if (candidate.submitted()) {
            finish(id, Status.OUTCOME_UNKNOWN, "供应商结果待核对，请勿重复提交");
            return Optional.empty();
        }
        UUID lease = UUID.randomUUID();
        jdbc.update("""
                update relamind_tasks set status = 'RUNNING', lease_token = ?, lease_until = ? where id = ?
                """, lease.toString(), Timestamp.from(Instant.now().plus(LEASE)), id.toString());
        append(id, "task.started", "开始处理任务");
        return Optional.of(new Work(id, candidate.owner(), lease, decode(candidate.input(), Input.class),
                decode(candidate.draft(), Draft.class), candidate.approved()));
    }

    @Transactional
    public void progress(Work work, String type, String message) {
        if (lockActive(work)) append(work.id(), type, message);
    }

    @Transactional
    public void saveDraft(Work work, Draft draft) {
        if (!lockActive(work)) throw new IllegalStateException("Task is no longer running");
        jdbc.update("update relamind_tasks set preview_json = ? where id = ?",
                json.writeValueAsString(draft), work.id().toString());
    }

    @Transactional
    public void awaitApproval(Work work) {
        if (!lockActive(work)) return;
        jdbc.update("""
                update relamind_tasks set status = 'AWAITING_APPROVAL', lease_token = null, lease_until = null,
                    input_json = ? where id = ?
                """, json.writeValueAsString(new Input(Kind.MEMORY_VIDEO, null, null, null,
                List.of(), List.of(), null, false, null, null)), work.id().toString());
        append(work.id(), "approval.required", "分镜已就绪，等待确认");
    }

    @Transactional
    public boolean approve(String owner, UUID id, UUID version) {
        var rows = jdbc.query("""
                select status, approved, preview_json from relamind_tasks where id = ? and owner_id = ? for update
                """, (rs, row) -> new Approval(Status.valueOf(rs.getString(1)), rs.getBoolean(2),
                decode(rs.getString(3), Draft.class)), id.toString(), owner);
        if (rows.isEmpty() || version == null) return false;
        var current = rows.getFirst();
        if (current.draft() == null || !version.equals(current.draft().version())) return false;
        if (current.approved() && current.status() != Status.CANCELLED) return true;
        if (current.status() != Status.AWAITING_APPROVAL) return false;
        jdbc.update("update relamind_tasks set approved = true, status = 'QUEUED' where id = ?", id.toString());
        append(id, "approval.accepted", "已确认分镜");
        return true;
    }

    @Transactional
    public boolean cancel(String owner, UUID id) {
        var updated = jdbc.update("""
                update relamind_tasks
                set status = 'CANCELLED', input_json = null, lease_token = null, lease_until = null
                where id = ? and owner_id = ? and not submission_started
                and status in ('QUEUED', 'RUNNING', 'AWAITING_APPROVAL')
                """, id.toString(), owner);
        if (updated == 0) return false;
        activities.clear(id);
        append(id, "task.cancelled", "任务已停止");
        return true;
    }

    @Transactional
    public boolean beginSubmission(Work work) {
        if (!lockActive(work)) return false;
        var updated = jdbc.update("""
                update relamind_tasks set submission_started = true
                where id = ? and approved and not submission_started
                """, work.id().toString());
        if (updated == 0) return false;
        append(work.id(), "video.submitted", "正在生成短片");
        return true;
    }

    @Transactional
    public void completeVideo(Work work, byte[] video) {
        if (!lockActive(work)) return;
        jdbc.update("insert into relamind_task_video (task_id, content) values (?, ?)", work.id().toString(), video);
        finish(work.id(), Status.SUCCEEDED, "短片已生成");
    }

    @Transactional
    public void completeReview(Work work, Review review) {
        if (!lockActive(work)) return;
        jdbc.update("update relamind_tasks set result_json = ? where id = ?",
                json.writeValueAsString(review), work.id().toString());
        finish(work.id(), Status.SUCCEEDED, "回顾已完成");
    }

    @Transactional
    public void fail(Work work, String message) {
        if (!lockActive(work)) return;
        boolean submitted = Boolean.TRUE.equals(jdbc.queryForObject(
                "select submission_started from relamind_tasks where id = ?", Boolean.class, work.id().toString()));
        finish(work.id(), submitted ? Status.OUTCOME_UNKNOWN : Status.FAILED,
                submitted ? "供应商结果待核对，请勿重复提交" : message);
    }

    private boolean lockActive(Work work) {
        return !jdbc.query("""
                select id from relamind_tasks where id = ? and status = 'RUNNING'
                and lease_token = ? and lease_until > ? for update
                """, (rs, row) -> rs.getString(1), work.id().toString(), work.lease().toString(), now()).isEmpty();
    }

    private void finish(UUID id, Status status, String message) {
        activities.clear(id);
        jdbc.update("""
                update relamind_tasks set status = ?, input_json = null, lease_token = null, lease_until = null
                where id = ?
                """, status.name(), id.toString());
        append(id, switch (status) {
            case SUCCEEDED -> "task.completed";
            case OUTCOME_UNKNOWN -> "task.outcome_unknown";
            default -> "task.failed";
        }, message);
    }

    private void append(UUID id, String type, String message) {
        String key = id.toString();
        jdbc.update("update relamind_tasks set event_sequence = event_sequence + 1 where id = ?", key);
        long sequence = Objects.requireNonNull(jdbc.queryForObject(
                "select event_sequence from relamind_tasks where id = ?", Long.class, key));
        jdbc.update("insert into relamind_task_events (task_id, sequence, type, message) values (?, ?, ?, ?)",
                key, sequence, type, message);
    }

    private View view(ResultSet rs, int row) throws SQLException {
        return new View(UUID.fromString(rs.getString("id")), Kind.valueOf(rs.getString("kind")),
                Status.valueOf(rs.getString("status")), Preview.from(decode(rs.getString("preview_json"), Draft.class)),
                decode(rs.getString("result_json"), Review.class));
    }

    private <T> T decode(String value, Class<T> type) {
        return value == null ? null : json.readValue(value, type);
    }

    private static Timestamp now() {
        return Timestamp.from(Instant.now());
    }

    private record Candidate(UUID id, String owner, String input, String draft, boolean approved, boolean submitted) {}
    private record Approval(Status status, boolean approved, Draft draft) {}
}
