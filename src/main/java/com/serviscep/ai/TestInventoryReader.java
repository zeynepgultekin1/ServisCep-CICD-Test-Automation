package com.serviscep.ai;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class TestInventoryReader {

    private static final Pattern PACKAGE_PATTERN =
            Pattern.compile("^\\s*package\\s+([\\w.]+)\\s*;", Pattern.MULTILINE);
    private static final Pattern TEST_METHOD_PATTERN = Pattern.compile(
            "@(?:Test|ParameterizedTest|RepeatedTest)\\b(?:\\s*\\([^)]*\\))?"
                    + "\\s*(?:@[\\w.]+(?:\\([^)]*\\))?\\s*)*"
                    + "(?:(?:public|protected|private)\\s+)?(?:static\\s+)?void\\s+(\\w+)\\s*\\(",
            Pattern.MULTILINE
    );

    public List<String> readExistingTestNames(Path sourceDirectory) {
        if (!Files.isDirectory(sourceDirectory)) {
            return List.of();
        }
        List<String> testNames = new ArrayList<>();
        try (var sourceFiles = Files.walk(sourceDirectory)) {
            for (Path sourceFile : sourceFiles
                    .filter(path -> path.toString().endsWith(".java"))
                    .toList()) {
                String source = Files.readString(sourceFile);
                Matcher packageMatcher = PACKAGE_PATTERN.matcher(source);
                String packageName = packageMatcher.find() ? packageMatcher.group(1) : "";
                String className = sourceFile.getFileName().toString()
                        .replaceFirst("\\.java$", "");
                Matcher testMatcher = TEST_METHOD_PATTERN.matcher(source);
                while (testMatcher.find()) {
                    String qualifiedClassName = packageName.isEmpty()
                            ? className
                            : packageName + "." + className;
                    testNames.add(qualifiedClassName + "#" + testMatcher.group(1));
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("JUnit test kaynakları okunamadı.");
        }
        return testNames.stream().distinct().sorted().toList();
    }
}
