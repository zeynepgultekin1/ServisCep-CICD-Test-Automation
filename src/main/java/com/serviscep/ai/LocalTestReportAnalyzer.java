package com.serviscep.ai;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class LocalTestReportAnalyzer {

    public AiAnalysis analyze(SurefireReportReader.ParsedReport report) {
        int passed = Math.max(
                0, report.testsRun() - report.failures() - report.errors() - report.skipped());
        List<String> causes = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();

        if (passed > 0) {
            recommendations.add(passed + " test başarıyla tamamlandı; bu başarılı sonuçları koruyun.");
        }
        if (report.skipped() > 0) {
            causes.add(report.skipped() + " test atlandı; atlama nedeni rapordan doğrulanmalıdır.");
            recommendations.add("Atlanan testlerin koşullarını ve CI ortamı gereksinimlerini inceleyin.");
        }
        if (report.failures() > 0 || report.errors() > 0) {
            causes.add(report.failures() + " başarısız test ve " + report.errors()
                    + " test hatası raporlandı.");
            Set<String> detailCauses = classifyFailureDetails(report.failureDetails());
            if (detailCauses.isEmpty()) {
                causes.add("Hata ayrıntıları bilinen bir hata örüntüsüyle eşleşmedi.");
                recommendations.add("Surefire raporundaki hata mesajlarını ve stack trace'i inceleyin.");
            } else {
                causes.addAll(detailCauses);
                recommendations.addAll(recommendationsFor(detailCauses));
            }
        } else {
            causes.add("Surefire raporlarında başarısız test veya hata bulunmuyor.");
        }

        return new AiAnalysis(List.copyOf(causes), List.copyOf(recommendations));
    }

    private Set<String> classifyFailureDetails(List<String> failureDetails) {
        Set<String> causes = new LinkedHashSet<>();
        for (String detail : failureDetails) {
            String normalized = detail.toLowerCase(Locale.ROOT);
            if (normalized.contains("assertionerror")
                    || normalized.contains("assertion failed")
                    || normalized.contains("expected:")
                    || normalized.contains("expected ")) {
                causes.add("Hata ayrıntılarında beklenen ve gerçekleşen değer uyuşmazlığı görülüyor.");
            }
            if (normalized.contains("timeout")
                    || normalized.contains("timed out")
                    || normalized.contains("time out")) {
                causes.add("Hata ayrıntılarında zaman aşımı belirtisi görülüyor.");
            }
            if (normalized.contains("sql")
                    || normalized.contains("database")
                    || normalized.contains("connection refused")
                    || normalized.contains("connection is not available")) {
                causes.add("Hata ayrıntılarında veritabanı veya bağlantı sorunu belirtisi görülüyor.");
            }
        }
        return causes;
    }

    private List<String> recommendationsFor(Set<String> causes) {
        List<String> recommendations = new ArrayList<>();
        if (causes.stream().anyMatch(cause -> cause.contains("değer uyuşmazlığı"))) {
            recommendations.add("Başarısız assertion için test girdisini, beklenen sonucu ve uygulama davranışını karşılaştırın.");
        }
        if (causes.stream().anyMatch(cause -> cause.contains("zaman aşımı"))) {
            recommendations.add("Zaman aşımı için servis hazır olma durumunu, bekleme koşullarını ve CI kaynaklarını kontrol edin.");
        }
        if (causes.stream().anyMatch(cause -> cause.contains("veritabanı veya bağlantı"))) {
            recommendations.add("Veritabanı hatası için servis sağlığını, bağlantı ayarlarını ve migration sonuçlarını doğrulayın.");
        }
        return recommendations;
    }
}
