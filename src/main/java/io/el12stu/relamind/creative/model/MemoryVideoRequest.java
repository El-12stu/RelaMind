package io.el12stu.relamind.creative.model;

import java.util.List;

public record MemoryVideoRequest(
        boolean externalProcessingConfirmed,
        String style,
        String direction,
        List<DiaryMoment> diaryMoments,
        List<ImportedSource> importedSources) {

    public record DiaryMoment(String date, String mood, List<String> tags, String content) {}

    public record ImportedSource(String name, String content) {}
}
