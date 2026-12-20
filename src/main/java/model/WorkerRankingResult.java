package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 同じ品番・作業項目・期間に限定した時間指標の相対比較結果。
 * 作業者の技能、品質、安全性を総合判定する値ではない。
 */
public class WorkerRankingResult {
    private final String metric;
    private final Double groupMedianSeconds;
    private final int eligibleCount;
    private final List<Entry> entries;
    private final Map<String, Entry> entriesByWorkerToken;

    public WorkerRankingResult(String metric, Double groupMedianSeconds,
            int eligibleCount, List<Entry> entries) {
        this.metric = metric;
        this.groupMedianSeconds = groupMedianSeconds;
        this.eligibleCount = eligibleCount;
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        Map<String, Entry> byToken = new LinkedHashMap<>();
        for (Entry entry : entries) {
            byToken.put(entry.getSummary().getWorker().getWorkerToken(), entry);
        }
        this.entriesByWorkerToken = Collections.unmodifiableMap(byToken);
    }

    public String getMetric() {
        return metric;
    }

    public Double getGroupMedianSeconds() {
        return groupMedianSeconds;
    }

    public int getEligibleCount() {
        return eligibleCount;
    }

    public List<Entry> getEntries() {
        return entries;
    }

    public Entry findByWorkerToken(String token) {
        return entriesByWorkerToken.get(token);
    }

    /** 順位、計算に使った実数、平均との差、時間面だけの相対判定を保持する。 */
    public static class Entry {
        private final WorkerPerformanceSummary summary;
        private final Double metricSeconds;
        private final int rank;
        private final String assessment;
        private final Double differencePercent;

        public Entry(WorkerPerformanceSummary summary, Double metricSeconds,
                int rank, String assessment, Double differencePercent) {
            this.summary = summary;
            this.metricSeconds = metricSeconds;
            this.rank = rank;
            this.assessment = assessment;
            this.differencePercent = differencePercent;
        }

        public WorkerPerformanceSummary getSummary() {
            return summary;
        }

        public Double getMetricSeconds() {
            return metricSeconds;
        }

        public int getRank() {
            return rank;
        }

        public String getAssessment() {
            return assessment;
        }

        public Double getDifferencePercent() {
            return differencePercent;
        }
    }
}
