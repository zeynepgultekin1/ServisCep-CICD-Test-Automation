package com.serviscep.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestInventoryReaderTests {

    @TempDir
    Path temporaryDirectory;

    @Test
    void readExistingTestNames_listsJUnitMethodsWithoutSendingSource() throws Exception {
        Path sourceFile = temporaryDirectory.resolve("ExampleTests.java");
        Files.writeString(sourceFile, """
                package com.example;
                import org.junit.jupiter.api.Test;
                class ExampleTests {
                    @Test
                    void validCase() {}
                    @Test
                    void rejectsInvalidInput() {}
                    void helperMethod() {}
                }
                """);

        assertEquals(
                java.util.List.of(
                        "com.example.ExampleTests#rejectsInvalidInput",
                        "com.example.ExampleTests#validCase"),
                new TestInventoryReader().readExistingTestNames(temporaryDirectory)
        );
    }
}
