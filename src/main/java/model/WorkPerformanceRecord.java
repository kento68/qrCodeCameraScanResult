package model;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 作業者比較で確定した作業区間1件分を保持するModel。
 * 開始側記録から終了側QR記録までの時間と、終了側QRの生産数量を対応付ける。
 */
public class WorkPerformanceRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    private final LocalDate startDate;
    private final LocalDate workDate;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final String partnumber;
    private final String workitem;
    private final int quantity;
    private final long durationSeconds;
    private final Double secondsPerUnit;
    private final boolean stopBoundary;

    public WorkPerformanceRecord(LocalDate workDate, LocalTime startTime, LocalTime endTime,
            String partnumber, String workitem, int quantity, long durationSeconds) {
        this(workDate, workDate, startTime, endTime, partnumber, workitem, quantity, durationSeconds, false);
    }

    /** 停止記録を終点とする区間は数量を持たないため、履歴で区別できるようにする。 */
    public WorkPerformanceRecord(LocalDate workDate, LocalTime startTime, LocalTime endTime,
            String partnumber, String workitem, int quantity, long durationSeconds, boolean stopBoundary) {
        this(workDate, workDate, startTime, endTime, partnumber, workitem, quantity, durationSeconds, stopBoundary);
    }

    /** 日付またぎの区間も開始日時を失わないよう、始点と終点の日付を分けて保持する。 */
    public WorkPerformanceRecord(LocalDate startDate, LocalDate workDate,
            LocalTime startTime, LocalTime endTime, String partnumber, String workitem,
            int quantity, long durationSeconds, boolean stopBoundary) {
        this.startDate = startDate;
        this.workDate = workDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.partnumber = partnumber;
        this.workitem = workitem;
        this.quantity = quantity;
        this.durationSeconds = durationSeconds;
        this.secondsPerUnit = quantity > 0 ? (double) durationSeconds / quantity : null;
        this.stopBoundary = stopBoundary;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public String getPartnumber() {
        return partnumber;
    }

    public String getWorkitem() {
        return workitem;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getDurationSeconds() {
        return durationSeconds;
    }

    public Double getSecondsPerUnit() {
        return secondsPerUnit;
    }

    public boolean isStopBoundary() {
        return stopBoundary;
    }
}
