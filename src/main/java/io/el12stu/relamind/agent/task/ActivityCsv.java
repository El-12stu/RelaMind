package io.el12stu.relamind.agent.task;

import org.apache.commons.csv.CSVFormat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class ActivityCsv {
    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder()
            .setHeader().setSkipHeaderRecord(true).setIgnoreEmptyLines(true).setTrim(true).get();
    private static final Set<String> HEADERS = Set.of("date", "activity", "duration_minutes");

    private ActivityCsv() {}

    static List<Row> parse(PersonalTask.Source source) {
        if (source.name() == null || source.name().isBlank() || source.name().length() > 255
                || source.text() == null || source.text().isBlank() || source.text().length() > 65_536) {
            throw new IllegalArgumentException("运动 CSV 文件名或内容无效，最多 65,536 字符");
        }
        String text = source.text();
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        try (var parser = FORMAT.parse(new java.io.StringReader(text))) {
            if (parser.getHeaderNames().size() != HEADERS.size()
                    || !new HashSet<>(parser.getHeaderNames()).equals(HEADERS)) {
                throw new IllegalArgumentException("运动 CSV 表头必须包含 date、activity、duration_minutes 三列");
            }
            List<Row> rows = new ArrayList<>();
            for (var record : parser) {
                if (rows.size() == 500) throw new IllegalArgumentException("运动 CSV 最多包含 500 条记录");
                int number = Math.toIntExact(record.getRecordNumber());
                if (!record.isConsistent()) throw invalid(number);
                try {
                    String dateValue = record.get("date");
                    String activity = record.get("activity");
                    int duration = Integer.parseInt(record.get("duration_minutes"));
                    if (dateValue.length() != 10 || activity.isBlank() || activity.length() > 100
                            || activity.codePoints().anyMatch(Character::isISOControl)
                            || duration < 1 || duration > 1440) throw invalid(number);
                    rows.add(new Row(number, LocalDate.parse(dateValue), activity, duration));
                } catch (DateTimeParseException | NumberFormatException exception) {
                    throw invalid(number);
                }
            }
            if (rows.isEmpty()) throw new IllegalArgumentException("运动 CSV 没有记录");
            return List.copyOf(rows);
        } catch (IOException | UncheckedIOException exception) {
            throw new IllegalArgumentException("无法读取运动 CSV，请检查逗号和引号格式");
        }
    }

    private static IllegalArgumentException invalid(int number) {
        return new IllegalArgumentException("运动 CSV 第 " + number + " 条记录无效：日期用 YYYY-MM-DD，分钟数为 1–1440 的整数");
    }

    record Row(int number, LocalDate date, String activity, int durationMinutes) {}
}
