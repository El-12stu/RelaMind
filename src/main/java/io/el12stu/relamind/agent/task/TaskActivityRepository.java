package io.el12stu.relamind.agent.task;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

import static io.el12stu.relamind.agent.task.PersonalTask.*;

@Repository
class TaskActivityRepository {
    private final JdbcTemplate jdbc;

    TaskActivityRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void save(UUID taskId, List<ActivityCsv.Row> records, ZoneId zone) {
        if (records.isEmpty()) return;
        jdbc.batchUpdate("""
                insert into relamind_task_activity_records
                    (task_id, record_number, activity_date, day_start, day_until, activity, duration_minutes)
                values (?, ?, ?, ?, ?, ?, ?)
                """, records, 100, (statement, row) -> {
            statement.setString(1, taskId.toString());
            statement.setInt(2, row.number());
            statement.setObject(3, row.date());
            statement.setTimestamp(4, Timestamp.from(row.date().atStartOfDay(zone).toInstant()));
            statement.setTimestamp(5, Timestamp.from(row.date().plusDays(1).atStartOfDay(zone).toInstant()));
            statement.setString(6, row.activity());
            statement.setInt(7, row.durationMinutes());
        });
    }

    ActivityTimeline load(Work work) {
        var input = work.input();
        var recordsByDay = new LinkedHashMap<LocalDate, List<ActivityRecord>>();
        var diariesByDay = new LinkedHashMap<LocalDate, UUID>();
        jdbc.query("""
                select a.activity_date, a.record_number, a.activity, a.duration_minutes,
                    (select d.id from relamind_diary_entries d
                     where d.owner_id = t.owner_id and d.created_at >= a.day_start and d.created_at < a.day_until
                     order by d.created_at desc, d.id desc limit 1) as diary_id
                from relamind_task_activity_records a
                join relamind_tasks t on t.id = a.task_id
                where t.id = ? and t.owner_id = ? and a.activity_date between ? and ?
                order by a.activity_date, a.record_number
                """, rs -> {
            var date = rs.getObject("activity_date", LocalDate.class);
            var id = rs.getString("diary_id");
            if (id != null) diariesByDay.put(date, UUID.fromString(id));
            recordsByDay.computeIfAbsent(date, ignored -> new ArrayList<>()).add(new ActivityRecord(
                    rs.getInt("record_number"), rs.getString("activity"), rs.getInt("duration_minutes")));
        }, work.id().toString(), work.ownerId(), input.from(), input.to());

        var days = recordsByDay.entrySet().stream().map(day -> new ActivityDay(day.getKey(),
                day.getValue().stream().mapToInt(ActivityRecord::durationMinutes).sum(),
                diariesByDay.get(day.getKey()), List.copyOf(day.getValue()))).toList();
        return new ActivityTimeline(input.activityCsv().name(), input.from(), input.to(), days);
    }

    void clear(UUID taskId) {
        jdbc.update("delete from relamind_task_activity_records where task_id = ?", taskId.toString());
    }
}
