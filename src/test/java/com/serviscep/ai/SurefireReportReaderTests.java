package com.serviscep.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SurefireReportReaderTests {

    @TempDir
    Path temporaryDirectory;

    private final SurefireReportReader reportReader = new SurefireReportReader();

    @Test
    void read_usesSurefireCountsAndFailureDetails() throws Exception {
        Path report = temporaryDirectory.resolve("TEST-example.xml");
        Files.writeString(report, """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuite tests="2" failures="1" errors="0" skipped="1">
                  <testcase classname="ExampleTest" name="fails">
                    <failure message="expected true">assertion trace</failure>
                  </testcase>
                  <testcase classname="ExampleTest" name="skipped">
                    <skipped/>
                  </testcase>
                </testsuite>
                """);

        SurefireReportReader.ParsedReport result =
                reportReader.read(report, "ExampleTest#fails");

        assertEquals(1, result.testsRun());
        assertEquals(1, result.failures());
        assertEquals(0, result.errors());
        assertEquals(0, result.skipped());
        assertEquals(1, result.failureDetails().size());
    }

    @Test
    void readAll_aggregatesActualSurefireTestCases() throws Exception {
        Files.writeString(temporaryDirectory.resolve("TEST-first.xml"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuite>
                  <testcase classname="FirstTest" name="passes"/>
                  <testcase classname="FirstTest" name="fails">
                    <failure message="expected true">assertion trace</failure>
                  </testcase>
                </testsuite>
                """);
        Files.writeString(temporaryDirectory.resolve("TEST-second.xml"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuite>
                  <testcase classname="SecondTest" name="skipped">
                    <skipped/>
                  </testcase>
                </testsuite>
                """);

        SurefireReportReader.ParsedReport result = reportReader.readAll(temporaryDirectory);

        assertEquals(3, result.testsRun());
        assertEquals(1, result.failures());
        assertEquals(0, result.errors());
        assertEquals(1, result.skipped());
        assertEquals(1, result.failureDetails().size());
    }
}
