package io.el12stu.RelaMind.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FileControllerTest {

    private final FileController controller = new FileController();

    @Test
    void rejectsPathTraversal() {
        assertEquals(400, controller.downloadFile("file", "../pom.xml").getStatusCode().value());
    }

    @Test
    void rejectsUnknownFileType() {
        assertEquals(400, controller.downloadFile("unknown", "notes.txt").getStatusCode().value());
    }
}
