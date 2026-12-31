package io.el12stu.relamind.creative.model;

import java.util.List;

public record MemoryVideoResponse(
        String title,
        String storyboard,
        List<String> sourceDates,
        String mimeType,
        String videoBase64) {

    public MemoryVideoResponse {
        sourceDates = sourceDates == null ? List.of() : List.copyOf(sourceDates);
    }
}
