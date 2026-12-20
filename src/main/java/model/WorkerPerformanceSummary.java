package model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 作業者1名分の比較指標を保持するModel。
 *
 * 現時点では時間・数量指標を保持し、将来の不良率、品質、認定、標準時間は
 * 比較Servletを変更せず本Modelへ指標を追加できる構成とする。
 */
public class WorkerPerformanceSummary implements Serializable {
    private static final long serialVersionUID = 1L;

    private final WorkerCandidate worker;
    private int workCount;
    private long totalSeconds;
    private double averageSeconds;
    private double medianSeconds;
    private long shortestSeconds;
    private long longestSeconds;
    private long totalQuantity;
    private double averageQuantity;
    private int quantityWorkCount;
    private long quantityDurationSeconds;
    private int unmatchedWorkScanCount;
    private int noQuantityIntervalCount;
    private int zeroDurationIntervalCount;
    private int longDurationIntervalCount;
    private int stopIntervalCount;
    private Double secondsPerUnit;
    private double standardDeviationSeconds;
    private String variabilityLevel = "－";
    private LocalDate lastWorkDate;
    private String recentStatus = "－";
    private List<WorkPerformanceRecord> history = Collections.emptyList();
    private List<MonthlyWorkPerformance> monthlyPerformance = Collections.emptyList();

    public WorkerPerformanceSummary(WorkerCandidate worker) {
        this.worker = worker;
    }

    public WorkerCandidate getWorker() {
        return worker;
    }

    public int getWorkCount() {
        return workCount;
    }

    public void setWorkCount(int workCount) {
        this.workCount = workCount;
    }

    public long getTotalSeconds() {
        return totalSeconds;
    }

    public void setTotalSeconds(long totalSeconds) {
        this.totalSeconds = totalSeconds;
    }

    public double getAverageSeconds() {
        return averageSeconds;
    }

    public void setAverageSeconds(double averageSeconds) {
        this.averageSeconds = averageSeconds;
    }

    public double getMedianSeconds() {
        return medianSeconds;
    }

    public void setMedianSeconds(double medianSeconds) {
        this.medianSeconds = medianSeconds;
    }

    public long getShortestSeconds() {
        return shortestSeconds;
    }

    public void setShortestSeconds(long shortestSeconds) {
        this.shortestSeconds = shortestSeconds;
    }

    public long getLongestSeconds() {
        return longestSeconds;
    }

    public void setLongestSeconds(long longestSeconds) {
        this.longestSeconds = longestSeconds;
    }

    public long getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(long totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public double getAverageQuantity() {
        return averageQuantity;
    }

    public void setAverageQuantity(double averageQuantity) {
        this.averageQuantity = averageQuantity;
    }

    /** 数量が1以上で、個当たり時間の計算に採用した作業区間数。 */
    public int getQuantityWorkCount() {
        return quantityWorkCount;
    }

    public void setQuantityWorkCount(int quantityWorkCount) {
        this.quantityWorkCount = quantityWorkCount;
    }

    /** 数量が1以上の区間に対応する作業時間の合計秒数。 */
    public long getQuantityDurationSeconds() {
        return quantityDurationSeconds;
    }

    public void setQuantityDurationSeconds(long quantityDurationSeconds) {
        this.quantityDurationSeconds = quantityDurationSeconds;
    }

    /** 対象品番・作業項目だが、対応する直前記録がないQR読取件数。 */
    public int getUnmatchedWorkScanCount() {
        return unmatchedWorkScanCount;
    }

    public void setUnmatchedWorkScanCount(int unmatchedWorkScanCount) {
        this.unmatchedWorkScanCount = unmatchedWorkScanCount;
    }

    /** 時間集計には含むが、秒/個の計算には含まない数量0の区間件数。 */
    public int getNoQuantityIntervalCount() {
        return noQuantityIntervalCount;
    }

    public void setNoQuantityIntervalCount(int noQuantityIntervalCount) {
        this.noQuantityIntervalCount = noQuantityIntervalCount;
    }

    public int getZeroDurationIntervalCount() {
        return zeroDurationIntervalCount;
    }

    public void setZeroDurationIntervalCount(int zeroDurationIntervalCount) {
        this.zeroDurationIntervalCount = zeroDurationIntervalCount;
    }

    public int getLongDurationIntervalCount() {
        return longDurationIntervalCount;
    }

    public void setLongDurationIntervalCount(int longDurationIntervalCount) {
        this.longDurationIntervalCount = longDurationIntervalCount;
    }

    public int getStopIntervalCount() {
        return stopIntervalCount;
    }

    public void setStopIntervalCount(int stopIntervalCount) {
        this.stopIntervalCount = stopIntervalCount;
    }

    public Double getSecondsPerUnit() {
        return secondsPerUnit;
    }

    public void setSecondsPerUnit(Double secondsPerUnit) {
        this.secondsPerUnit = secondsPerUnit;
    }

    public double getStandardDeviationSeconds() {
        return standardDeviationSeconds;
    }

    public void setStandardDeviationSeconds(double standardDeviationSeconds) {
        this.standardDeviationSeconds = standardDeviationSeconds;
    }

    public String getVariabilityLevel() {
        return variabilityLevel;
    }

    public void setVariabilityLevel(String variabilityLevel) {
        this.variabilityLevel = variabilityLevel;
    }

    public LocalDate getLastWorkDate() {
        return lastWorkDate;
    }

    public void setLastWorkDate(LocalDate lastWorkDate) {
        this.lastWorkDate = lastWorkDate;
    }

    public String getRecentStatus() {
        return recentStatus;
    }

    public void setRecentStatus(String recentStatus) {
        this.recentStatus = recentStatus;
    }

    public List<WorkPerformanceRecord> getHistory() {
        return history;
    }

    public void setHistory(List<WorkPerformanceRecord> history) {
        this.history = Collections.unmodifiableList(new ArrayList<>(history));
    }

    public List<MonthlyWorkPerformance> getMonthlyPerformance() {
        return monthlyPerformance;
    }

    public void setMonthlyPerformance(List<MonthlyWorkPerformance> monthlyPerformance) {
        this.monthlyPerformance = Collections.unmodifiableList(new ArrayList<>(monthlyPerformance));
    }
}
