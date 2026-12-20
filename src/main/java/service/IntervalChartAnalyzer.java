package service;

import java.sql.Time;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import model.IntervalChartData;
import model.Qrcodoscanlog;

/**
 * QR読取履歴からExcelの「間隔管理図」と同じ分析値を計算するクラス。
 *
 * 外れ値の影響を抑えるため、通常の標準偏差ではなく
 * 中央値絶対偏差（MAD）を1.4826倍したσ推定値を使用する。
 */
public class IntervalChartAnalyzer {
    private static final double MAD_SCALE = 1.4826d;
    private static final double OUTLIER_SIGMA = 2.0d;
    private static final int SECONDS_PER_DAY = 24 * 60 * 60;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * 指定範囲内に採用された間隔の合計・件数・平均をまとめて保持する。
     * 画面で「合計÷件数」という数値根拠を表示するため、平均値だけでなく内訳も残す。
     */
    private static class AverageSummary {
        private final double totalSeconds;
        private final int count;

        private AverageSummary(double totalSeconds, int count) {
            this.totalSeconds = totalSeconds;
            this.count = count;
        }

        private double getAverageSeconds() {
            return count > 0 ? totalSeconds / count : 0.0d;
        }
    }

    /**
     * 検索結果を時系列の間隔管理図データへ変換する。
     *
     * @param records DAOで記録日・記録時間の昇順に取得した読取履歴
     * @param standardMinutes 画面で指定された標準時間（分）
     * @return JSPへ渡す管理図データ
     */
    public IntervalChartData analyze(List<Qrcodoscanlog> records, double standardMinutes) {
        IntervalChartData result = new IntervalChartData();
        result.setRecordCount(records == null ? 0 : records.size());
        result.setStandardSeconds(standardMinutes * 60.0d);

        if (records == null || records.isEmpty()) {
            result.setAnalysisMessage("該当する記録がありません。");
            return result;
        }

        List<IntervalChartData.Point> points = new ArrayList<>();
        List<Double> intervals = new ArrayList<>();
        Qrcodoscanlog previous = null;

        for (Qrcodoscanlog current : records) {
            Double intervalSeconds = calculateIntervalSeconds(previous, current);
            IntervalChartData.Point point = new IntervalChartData.Point(
                    createPointLabel(current), intervalSeconds);
            points.add(point);

            if (intervalSeconds != null) {
                intervals.add(intervalSeconds);
            }

            // Excelと同様に、次行は直前の表示行を基準として間隔を計算する。
            previous = current;
        }

        result.setPoints(points);
        result.setIntervalCount(intervals.size());

        if (intervals.size() < 2) {
            result.setAnalysisMessage("間隔管理図の計算には、間隔を算出できる記録が2件以上必要です。");
            return result;
        }

        // ------------------------------------------------------------
        // 処理概要：MADを用いて外れ値の影響を受けにくいσを推定する
        // 目的　　：ExcelのAnalysisボタンと同じ管理線をアプリ上で再現する
        // ------------------------------------------------------------
        double median = median(intervals);
        List<Double> deviations = new ArrayList<>();
        for (Double interval : intervals) {
            deviations.add(Math.abs(interval - median));
        }

        double mad = median(deviations);
        double sigma = MAD_SCALE * mad;
        double firstLower = median - OUTLIER_SIGMA * sigma;
        double firstUpper = median + OUTLIER_SIGMA * sigma;
        AverageSummary averageSummary = summarizeWithin(intervals, firstLower, firstUpper);
        double average = averageSummary.getAverageSeconds();

        double upperOneSigma = average + sigma;
        double lowerOneSigma = average - sigma;
        double ucl = average + 3.0d * sigma;
        double lclLimit = Math.max(0.0d, average - 3.0d * sigma);

        // ExcelのK5と同じく、確定した平均±2σ内だけで実績標準時間を再計算する。
        double practicalLower = average - OUTLIER_SIGMA * sigma;
        double practicalUpper = average + OUTLIER_SIGMA * sigma;
        AverageSummary practicalSummary = summarizeWithin(intervals, practicalLower, practicalUpper);
        double practicalStandard = practicalSummary.getAverageSeconds();

        int outlierCount = 0;
        for (IntervalChartData.Point point : points) {
            Double interval = point.getIntervalSeconds();
            if (interval != null) {
                boolean outlier = interval > ucl || interval < lclLimit;
                point.setOutlier(outlier);
                if (outlier) {
                    outlierCount++;
                }
            }
        }

        // 画面の計算根拠欄で、実際に使用した値・範囲・件数・合計を確認できるようにする。
        result.setMedianSeconds(median);
        result.setMadSeconds(mad);
        result.setAverageRangeLowerSeconds(firstLower);
        result.setAverageRangeUpperSeconds(firstUpper);
        result.setAverageSourceCount(averageSummary.count);
        result.setAverageSourceTotalSeconds(averageSummary.totalSeconds);
        result.setPracticalRangeLowerSeconds(practicalLower);
        result.setPracticalRangeUpperSeconds(practicalUpper);
        result.setPracticalSourceCount(practicalSummary.count);
        result.setPracticalSourceTotalSeconds(practicalSummary.totalSeconds);
        result.setOutlierCount(outlierCount);

        result.setAverageSeconds(average);
        result.setSigmaSeconds(sigma);
        result.setUpperOneSigmaSeconds(upperOneSigma);
        result.setLowerOneSigmaSeconds(lowerOneSigma);
        result.setUclSeconds(ucl);

        // ExcelはLCLが0以下の場合に線を表示しないため、JSPへはnullを渡す。
        result.setLclSeconds(lclLimit > 0.0d ? lclLimit : null);
        result.setPracticalStandardSeconds(practicalStandard);

        if (standardMinutes > 0.0d && practicalStandard > 0.0d) {
            result.setPerformanceRate((standardMinutes * 60.0d / practicalStandard) * 100.0d);
        }

        return result;
    }

    /**
     * 直前行との時刻差を秒で返す。
     * 「再開」はExcel仕様に合わせて間隔を表示せず、時刻が戻った場合は日跨ぎとして扱う。
     */
    private Double calculateIntervalSeconds(Qrcodoscanlog previous, Qrcodoscanlog current) {
        if (previous == null || current == null) {
            return null;
        }

        String workitem = current.getWorkitem() == null ? "" : current.getWorkitem().trim();
        if ("再開".equals(workitem)) {
            return null;
        }

        Time previousTime = previous.getRecordtime();
        Time currentTime = current.getRecordtime();
        if (previousTime == null || currentTime == null) {
            return null;
        }

        int previousSeconds = previousTime.toLocalTime().toSecondOfDay();
        int currentSeconds = currentTime.toLocalTime().toSecondOfDay();
        if (currentSeconds < previousSeconds) {
            currentSeconds += SECONDS_PER_DAY;
        }

        return (double) (currentSeconds - previousSeconds);
    }

    /**
     * グラフ横軸で同時刻を識別できるよう、記録日と記録時間を結合する。
     */
    private String createPointLabel(Qrcodoscanlog record) {
        String date = record.getRecorddate() == null ? "" : record.getRecorddate().toString();
        String time = record.getRecordtime() == null
                ? ""
                : record.getRecordtime().toLocalTime().format(TIME_FORMAT);
        return (date + " " + time).trim();
    }

    /**
     * 値の件数が偶数の場合は中央2値の平均を中央値とする。
     */
    private double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int middle = sorted.size() / 2;
        if (sorted.size() % 2 == 0) {
            return (sorted.get(middle - 1) + sorted.get(middle)) / 2.0d;
        }
        return sorted.get(middle);
    }

    /**
     * 指定範囲内の値だけで平均を計算し、異常値を平均から除外する。
     */
    private AverageSummary summarizeWithin(List<Double> values, double lower, double upper) {
        double total = 0.0d;
        int count = 0;

        for (Double value : values) {
            if (value >= lower && value <= upper) {
                total += value;
                count++;
            }
        }

        // 平均計算と画面上の根拠表示で同じ合計・件数を使用し、表示値とのずれを防止する。
        return new AverageSummary(total, count);
    }
}
