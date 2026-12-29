package com.serviscep.ai;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.springframework.stereotype.Component;

@Component
public class SurefireReportReader {

    public record ParsedReport(
            int testsRun,
            int failures,
            int errors,
            int skipped,
            List<String> failureDetails
    ) {
    }

    public Path reportPath(Path projectDirectory, String className) {
        String reportName = "TEST-" + className + ".xml";
        Path reportsDirectory = projectDirectory.resolve("target")
                .resolve("surefire-reports").normalize();
        return reportsDirectory.resolve(reportName).normalize();
    }

    public ParsedReport read(Path reportPath, String methodSelector) {
        if (!Files.isRegularFile(reportPath)) {
            return new ParsedReport(0, 0, 0, 0, List.of());
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            Element suite = factory.newDocumentBuilder().parse(reportPath.toFile())
                    .getDocumentElement();
            NodeList testCases = suite.getElementsByTagName("testcase");
            int testsRun = 0;
            int failures = 0;
            int errors = 0;
            int skipped = 0;
            List<String> details = new ArrayList<>();
            String methodName = methodSelector.substring(methodSelector.indexOf('#') + 1);
            for (int index = 0; index < testCases.getLength(); index++) {
                Element testCase = (Element) testCases.item(index);
                if (!methodName.equals(testCase.getAttribute("name"))) {
                    continue;
                }
                testsRun++;
                failures += parseCount(testCase, "failure", details);
                errors += parseCount(testCase, "error", details);
                if (testCase.getElementsByTagName("skipped").getLength() > 0) {
                    skipped++;
                }
            }
            return new ParsedReport(testsRun, failures, errors, skipped, List.copyOf(details));
        } catch (Exception exception) {
            return new ParsedReport(0, 0, 0, 0, List.of("Surefire XML raporu okunamadı."));
        }
    }

    public ParsedReport readAll(Path reportsDirectory) {
        if (!Files.isDirectory(reportsDirectory)) {
            throw new IllegalStateException("Surefire rapor dizini bulunamadı.");
        }

        int testsRun = 0;
        int failures = 0;
        int errors = 0;
        int skipped = 0;
        List<String> details = new ArrayList<>();
        try (var reportFiles = Files.list(reportsDirectory)) {
            List<Path> reports = reportFiles
                    .filter(path -> path.getFileName().toString().startsWith("TEST-")
                            && path.getFileName().toString().endsWith(".xml"))
                    .sorted()
                    .toList();
            if (reports.isEmpty()) {
                throw new IllegalStateException("Surefire XML raporu bulunamadı.");
            }
            for (Path reportPath : reports) {
                DocumentBuilderFactory factory = secureDocumentBuilderFactory();
                NodeList testCases = factory.newDocumentBuilder().parse(reportPath.toFile())
                        .getElementsByTagName("testcase");
                for (int index = 0; index < testCases.getLength(); index++) {
                    Element testCase = (Element) testCases.item(index);
                    testsRun++;
                    failures += collectCount(testCase, "failure", details);
                    errors += collectCount(testCase, "error", details);
                    if (testCase.getElementsByTagName("skipped").getLength() > 0) {
                        skipped++;
                    }
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Surefire rapor dosyaları okunamadı.");
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Surefire XML raporu çözümlenemedi.");
        }
        return new ParsedReport(testsRun, failures, errors, skipped, List.copyOf(details));
    }

    public List<String> readLatestTestNames(Path projectDirectory) {
        Path directory = projectDirectory.resolve("target").resolve("surefire-reports");
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        try (var reportFiles = Files.list(directory)) {
            for (Path reportPath : reportFiles
                    .filter(path -> path.getFileName().toString().startsWith("TEST-")
                            && path.getFileName().toString().endsWith(".xml"))
                    .toList()) {
                var report = readClassReport(reportPath);
                names.addAll(report);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Surefire rapor dosyaları okunamadı.");
        }
        return names.stream().distinct().sorted().toList();
    }

    private List<String> readClassReport(Path reportPath) {
        List<String> names = new ArrayList<>();
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            NodeList cases = factory.newDocumentBuilder().parse(reportPath.toFile())
                    .getElementsByTagName("testcase");
            for (int index = 0; index < cases.getLength(); index++) {
                Element testCase = (Element) cases.item(index);
                names.add(testCase.getAttribute("classname") + "#" + testCase.getAttribute("name"));
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Surefire XML raporu çözümlenemedi.");
        }
        return names;
    }

    private int parseCount(Element testCase, String elementName, List<String> details) {
        NodeList nodes = testCase.getElementsByTagName(elementName);
        if (nodes.getLength() == 0) {
            return 0;
        }
        Element failure = (Element) nodes.item(0);
        String message = failure.getAttribute("message");
        String stack = failure.getTextContent();
        String combined = (message + " " + stack).strip();
        details.add(combined.substring(0, Math.min(combined.length(), 4000)));
        return 1;
    }

    private int collectCount(Element testCase, String elementName, List<String> details) {
        NodeList nodes = testCase.getElementsByTagName(elementName);
        if (nodes.getLength() == 0) {
            return 0;
        }
        Element result = (Element) nodes.item(0);
        if (details.size() < 30) {
            String message = result.getAttribute("message");
            String detail = (message + " " + result.getTextContent()).strip();
            String testName = testCase.getAttribute("classname") + "#"
                    + testCase.getAttribute("name");
            details.add((testName + ": " + detail)
                    .substring(0, Math.min(testName.length() + detail.length() + 2, 4000)));
        }
        return 1;
    }

    private DocumentBuilderFactory secureDocumentBuilderFactory() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory;
    }
}
