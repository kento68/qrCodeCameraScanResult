package service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import model.WorkerPerformanceSummary;
import model.WorkerRankingResult;

/**
 * 比較対象の時間指標だけを順位付けするService。
 * 品番・作業項目・期間を揃えたWorkerComparisonServiceの結果のみを受け取る。
 */
public class WorkerRankingService {
    public static final String METRIC_UNIT = "unit";
    public static final String METRIC_MEDIAN = "median";
    public static final double ASSESSMENT_THRESHOLD = 0.10d;

    /**
     * 短い時間から競技順位方式（1,1,3）で採番する。
     * 2名未満、数量のない作業者、作業実績のない作業者は順位対象外とする。
     */
    public WorkerRankingResult rank(List<WorkerPerformanceSummary> summaries, String metric) {
        String selectedMetric = METRIC_MEDIAN.equals(metric) ? METRIC_MEDIAN : METRIC_UNIT;
        List<WorkerPerformanceSummary> eligible = new ArrayList<>();
        for (WorkerPerformanceSummary summary : summaries) {
            if (metricSeconds(summary, selectedMetric) != null) {
                eligible.add(summary);
            }
        }
        eligible.sort(Comparator.comparingDouble(summary -> metricSeconds(summary, selectedMetric)));

        Double baseline = eligible.size() >= 2 ? groupMedian(eligible, selectedMetric) : null;
        List<WorkerRankingResult.Entry> entries = new ArrayList<>();
        for (WorkerPerformanceSummary summary : summaries) {
            Double value = metricSeconds(summary, selectedMetric);
            int rank = 0;
            String assessment = "対象外";
            Double differencePercent = null;
            if (value != null && baseline != null) {
                int position = eligible.indexOf(summary);
                rank = 1;
                for (int i = 0; i < position; i++) {
                    if (Double.compare(metricSeconds(eligible.get(i), selectedMetric), value) < 0) {
                        rank = i + 2;
                    }
                }
                if (baseline > 0.0d) {
                    differencePercent = (value - baseline) / baseline * 100.0d;
                    double ratio = value / baseline;
                    assessment = ratio < 1.0d - ASSESSMENT_THRESHOLD
                            ? "時間面で優位"
                            : ratio > 1.0d + ASSESSMENT_THRESHOLD
                                    ? "時間面で劣位"
                                    : "同程度";
                } else {
                    assessment = value == 0.0d ? "同程度" : "比較不可";
                }
            }
            entries.add(new WorkerRankingResult.Entry(summary, value, rank, assessment, differencePercent));
        }
        entries.sort(Comparator.comparingInt((WorkerRankingResult.Entry entry) ->
                entry.getRank() == 0 ? Integer.MAX_VALUE : entry.getRank())
                .thenComparing(entry -> entry.getSummary().getWorker().getDisplayName()));
        return new WorkerRankingResult(selectedMetric, baseline, eligible.size(), entries);
    }

    private Double metricSeconds(WorkerPerformanceSummary summary, String metric) {
        if (summary.getWorkCount() == 0) {
            return null;
        }
        // 数量なしでは秒/個がnullになる。三項演算子の自動unboxを避けて対象外とする。
        if (METRIC_MEDIAN.equals(metric)) {
            return summary.getMedianSeconds();
        }
        return summary.getSecondsPerUnit();
    }

    private double groupMedian(List<WorkerPerformanceSummary> sorted, String metric) {
        int middle = sorted.size() / 2;
        if (sorted.size() % 2 == 0) {
            return (metricSeconds(sorted.get(middle - 1), metric)
                    + metricSeconds(sorted.get(middle), metric)) / 2.0d;
        }
        return metricSeconds(sorted.get(middle), metric);
    }
}
