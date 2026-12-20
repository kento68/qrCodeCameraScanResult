package model;

import java.io.Serializable;
import java.time.YearMonth;

/**
 * 同一品番・同一作業項目における月別平均作業時間を保持するModel。
 */
public class MonthlyWorkPerformance implements Serializable {
    private static final long serialVersionUID = 1L;

    private final YearMonth month;
    private final int workCount;
    private final double averageSeconds;

    public MonthlyWorkPerformance(YearMonth month, int workCount, double averageSeconds) {
        this.month = month;
        this.workCount = workCount;
        this.averageSeconds = averageSeconds;
    }

    public YearMonth getMonth() {
        return month;
    }

    public int getWorkCount() {
        return workCount;
    }

    public double getAverageSeconds() {
        return averageSeconds;
    }
}
