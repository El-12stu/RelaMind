package io.el12stu.relamind.agent.tools;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static io.el12stu.relamind.file.FileConstant.FILE_SAVE_DIR;

class FileOperationToolTest {

    @Test
    void writesAndReadsFileInsideAllowedDirectory() throws Exception {
        FileOperationTool fileOperationTool = new FileOperationTool();
        String fileName = "file-operation-test-" + UUID.randomUUID() + ".txt";
        Path file = Path.of(FILE_SAVE_DIR, "file", fileName);
        try {
            String content = "RelaMind file test";
            String writeResult = fileOperationTool.writeFile(fileName, content);
            String readResult = fileOperationTool.readFile(fileName);
            Assertions.assertTrue(writeResult.contains("\"success\":true"));
            Assertions.assertEquals(content, readResult);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void rejectsPathTraversalOnWriteAndRead() {
        FileOperationTool fileOperationTool = new FileOperationTool();

        String writeResult = fileOperationTool.writeFile("../outside.txt", "must not be written");
        String readResult = fileOperationTool.readFile("../pom.xml");

        Assertions.assertTrue(writeResult.contains("\"success\":false"));
        Assertions.assertTrue(readResult.startsWith("Error reading file:"));
    }

    @Test
    void rejectsAbsoluteAndNestedPaths() {
        FileOperationTool fileOperationTool = new FileOperationTool();

        Assertions.assertTrue(fileOperationTool.writeFile("/tmp/outside.txt", "blocked")
                .contains("\"success\":false"));
        Assertions.assertTrue(fileOperationTool.writeFile("nested/file.txt", "blocked")
                .contains("\"success\":false"));
    }
}
