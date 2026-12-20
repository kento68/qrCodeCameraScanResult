package model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 間隔管理図の表示に必要な分析結果を保持するModel。
 *
 * ExcelのDataRetrievalシートで使用している平均、MADベースのσ、
 * 管理限界、標準時間、稼働率と各記録の間隔をJSPへ受け渡す。
 */
public class IntervalChartData implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * グラフ上の1点に対応する記録情報。
     */
    public static class Point implements Serializable {
        private static final long serialVersionUID = 1L;

        // 横軸に表示する「記録日 記録時間」。
        private String label;

        // 直前記録からの間隔（秒）。先頭行や「再開」行はnullとする。
        private Double intervalSeconds;

        // UCL/LCLの範囲外として赤色表示するかどうか。
        private boolean outlier;

        public Point() {
        }

        public Point(String label, Double intervalSeconds) {
            this.label = label;
            this.intervalSeconds = intervalSeconds;
        }

        public String getLabel() {
            return label;
        }

        public void setLabel(String label) {
            this.label = label;
        }

        public Double getIntervalSeconds() {
            return intervalSeconds;
        }

        public void setIntervalSeconds(Double intervalSeconds) {
            this.intervalSeconds = intervalSeconds;
        }

        public boolean isOutlier() {
            return outlier;
        }

        public void setOutlier(boolean outlier) {
            this.outlier = outlier;
        }
    }

    private List<Point> points = new ArrayList<>();
    private int recordCount;
    private int intervalCount;

    // 計算根拠表示用：間隔の中央値と、中央値からのずれの中央値（MAD）。
    private Double medianSeconds;
    private Double madSeconds;

    // 平均間隔の計算に採用した初回範囲、件数、合計秒数。
    private Double averageRangeLowerSeconds;
    private Double averageRangeUpperSeconds;
    private int averageSourceCount;
    private Double averageSourceTotalSeconds;

    // 実績標準時間の再計算に採用した範囲、件数、合計秒数。
    private Double practicalRangeLowerSeconds;
    private Double practicalRangeUpperSeconds;
    private int practicalSourceCount;
    private Double practicalSourceTotalSeconds;

    // UCL/LCLの外側となり、グラフ上で赤丸表示した間隔の件数。
    private int outlierCount;

    private Double averageSeconds;
    private Double sigmaSeconds;
    private Double upperOneSigmaSeconds;
    private Double lowerOneSigmaSeconds;
    private Double uclSeconds;
    private Double lclSeconds;
    private Double standardSeconds;
    private Double practicalStandardSeconds;
    private Double performanceRate;
    private String analysisMessage;

    /**
     * 平均と管理限界を計算でき、グラフ表示可能な状態かを返す。
     */
    public boolean isAnalyzable() {
        return averageSeconds != null && sigmaSeconds != null && intervalCount >= 2;
    }

    public List<Point> getPoints() {
        return points;
    }

    public void setPoints(List<Point> points) {
        this.points = points;
    }

    public int getRecordCount() {
        return recordCount;
    }

    public void setRecordCount(int recordCount) {
        this.recordCount = recordCount;
    }

    public int getIntervalCount() {
        return intervalCount;
    }

    public void setIntervalCount(int intervalCount) {
        this.intervalCount = intervalCount;
    }

    public Double getMedianSeconds() {
        return medianSeconds;
    }

    public void setMedianSeconds(Double medianSeconds) {
        this.medianSeconds = medianSeconds;
    }

    public Double getMadSeconds() {
        return madSeconds;
    }

    public void setMadSeconds(Double madSeconds) {
        this.madSeconds = madSeconds;
    }

    public Double getAverageRangeLowerSeconds() {
        return averageRangeLowerSeconds;
    }

    public void setAverageRangeLowerSeconds(Double averageRangeLowerSeconds) {
        this.averageRangeLowerSeconds = averageRangeLowerSeconds;
    }

    public Double getAverageRangeUpperSeconds() {
        return averageRangeUpperSeconds;
    }

    public void setAverageRangeUpperSeconds(Double averageRangeUpperSeconds) {
        this.averageRangeUpperSeconds = averageRangeUpperSeconds;
    }

    public int getAverageSourceCount() {
        return averageSourceCount;
    }

    public void setAverageSourceCount(int averageSourceCount) {
        this.averageSourceCount = averageSourceCount;
    }

    public Double getAverageSourceTotalSeconds() {
        return averageSourceTotalSeconds;
    }

    public void setAverageSourceTotalSeconds(Double averageSourceTotalSeconds) {
        this.averageSourceTotalSeconds = averageSourceTotalSeconds;
    }

    public Double getPracticalRangeLowerSeconds() {
        return practicalRangeLowerSeconds;
    }

    public void setPracticalRangeLowerSeconds(Double practicalRangeLowerSeconds) {
        this.practicalRangeLowerSeconds = practicalRangeLowerSeconds;
    }

    public Double getPracticalRangeUpperSeconds() {
        return practicalRangeUpperSeconds;
    }

    public void setPracticalRangeUpperSeconds(Double practicalRangeUpperSeconds) {
        this.practicalRangeUpperSeconds = practicalRangeUpperSeconds;
    }

    public int getPracticalSourceCount() {
        return practicalSourceCount;
    }

    public void setPracticalSourceCount(int practicalSourceCount) {
        this.practicalSourceCount = practicalSourceCount;
    }

    public Double getPracticalSourceTotalSeconds() {
        return practicalSourceTotalSeconds;
    }

    public void setPracticalSourceTotalSeconds(Double practicalSourceTotalSeconds) {
        this.practicalSourceTotalSeconds = practicalSourceTotalSeconds;
    }

    public int getOutlierCount() {
        return outlierCount;
    }

    public void setOutlierCount(int outlierCount) {
        this.outlierCount = outlierCount;
    }

    public Double getAverageSeconds() {
        return averageSeconds;
    }

    public void setAverageSeconds(Double averageSeconds) {
        this.averageSeconds = averageSeconds;
    }

    public Double getSigmaSeconds() {
        return sigmaSeconds;
    }

    public void setSigmaSeconds(Double sigmaSeconds) {
        this.sigmaSeconds = sigmaSeconds;
    }

    public Double getUpperOneSigmaSeconds() {
        return upperOneSigmaSeconds;
    }

    public void setUpperOneSigmaSeconds(Double upperOneSigmaSeconds) {
        this.upperOneSigmaSeconds = upperOneSigmaSeconds;
    }

    public Double getLowerOneSigmaSeconds() {
        return lowerOneSigmaSeconds;
    }

    public void setLowerOneSigmaSeconds(Double lowerOneSigmaSeconds) {
        this.lowerOneSigmaSeconds = lowerOneSigmaSeconds;
    }

    public Double getUclSeconds() {
        return uclSeconds;
    }

    public void setUclSeconds(Double uclSeconds) {
        this.uclSeconds = uclSeconds;
    }

    public Double getLclSeconds() {
        return lclSeconds;
    }

    public void setLclSeconds(Double lclSeconds) {
        this.lclSeconds = lclSeconds;
    }

    public Double getStandardSeconds() {
        return standardSeconds;
    }

    public void setStandardSeconds(Double standardSeconds) {
        this.standardSeconds = standardSeconds;
    }

    public Double getPracticalStandardSeconds() {
        return practicalStandardSeconds;
    }

    public void setPracticalStandardSeconds(Double practicalStandardSeconds) {
        this.practicalStandardSeconds = practicalStandardSeconds;
    }

    public Double getPerformanceRate() {
        return performanceRate;
    }

    public void setPerformanceRate(Double performanceRate) {
        this.performanceRate = performanceRate;
    }

    public String getAnalysisMessage() {
        return analysisMessage;
    }

    public void setAnalysisMessage(String analysisMessage) {
        this.analysisMessage = analysisMessage;
    }
}
