package service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import model.MonthlyWorkPerformance;
import model.Qrcodoscanlog;
import model.UserInfo;
import model.WorkPerformanceRecord;
import model.WorkerCandidate;
import model.WorkerPerformanceSummary;
import util.FormValueNormalizer;

/**
 * QR読取履歴を作業区間へ変換し、作業者比較指標を計算するService。
 *
 * DB取得と画面表示から集計規則を分離し、将来の異常値除外条件、品質指標、
 * 標準時間を追加する場合も既存のQR登録処理へ影響しないようにする。
 */
public class WorkerComparisonService {
    private static final String STATUS_START = "開始";
    private static final String STATUS_STOP = "停止";
    private static final String STATUS_RESUME = "再開";
    private static final String STATUS_WORKING = "作業中";

    // ばらつきは標準偏差を平均で割った変動係数で判定する。閾値は将来設定値へ移しやすい定数とする。
    private static final double SMALL_VARIABILITY_LIMIT = 0.15d;
    private static final double MEDIUM_VARIABILITY_LIMIT = 0.30d;
    // 長時間区間は削除せず、確認対象としてだけ数える。
    private static final long LONG_INTERVAL_SECONDS = 12L * 60L * 60L;

    /**
     * 同じ正規化氏名の履歴を1名へまとめ、IDが一意なら部署違いも同じ人として扱う。
     * 同名の異なるIDが台帳に複数ある場合は誤統合を避け、元の部署＋名前を維持する。
     */
    public List<WorkerCandidate> resolveUserIds(
            List<WorkerCandidate> candidates, List<UserInfo> users) {

        Map<String, List<UserInfo>> usersByWorkerKey = new HashMap<>();
        Map<String, Set<String>> userIdsByName = new HashMap<>();
        if (users != null) {
            for (UserInfo user : users) {
                String key = WorkerCandidate.createWorkerKey(user.getDepartment(), user.getName());
                usersByWorkerKey.computeIfAbsent(key, ignored -> new ArrayList<>()).add(user);
                String normalizedName = normalizeWorkerName(user.getName());
                String userid = safe(user.getUserid());
                if (!normalizedName.isEmpty() && !userid.isEmpty()) {
                    userIdsByName.computeIfAbsent(normalizedName, ignored -> new LinkedHashSet<>()).add(userid);
                }
            }
        }

        List<WorkerCandidate> resolved = new ArrayList<>();
        if (candidates == null) {
            return resolved;
        }

        Map<String, List<WorkerCandidate>> sourcesByName = new LinkedHashMap<>();
        for (WorkerCandidate candidate : candidates) {
            String normalizedName = normalizeWorkerName(candidate.getName());
            sourcesByName.computeIfAbsent(normalizedName, ignored -> new ArrayList<>()).add(candidate);
        }

        for (Map.Entry<String, List<WorkerCandidate>> group : sourcesByName.entrySet()) {
            String normalizedName = group.getKey();
            Set<String> userIds = userIdsByName.getOrDefault(normalizedName, Collections.emptySet());
            if (userIds.size() <= 1) {
                String userid = userIds.isEmpty() ? "" : userIds.iterator().next();
                String identityKey = userid.isEmpty()
                        ? "name\u001f" + normalizedName
                        : "id\u001f" + userid + "\u001f" + normalizedName;
                resolved.add(WorkerCandidate.grouped(identityKey, userid, normalizedName, group.getValue()));
            } else {
                // 同姓同名の別IDを1名にしない。元の部署＋名前でのみ一意照合する。
                for (WorkerCandidate candidate : group.getValue()) {
                    List<UserInfo> exactMatches = usersByWorkerKey.get(candidate.getWorkerKey());
                    String userid = exactMatches != null && exactMatches.size() == 1
                            ? safe(exactMatches.get(0).getUserid()) : "";
                    resolved.add(WorkerCandidate.grouped(
                            "source\u001f" + candidate.getWorkerKey(), userid,
                            normalizedName, Collections.singletonList(candidate)));
                }
            }
        }
        return resolved;
    }

    /** 全角・半角ｶﾀｶﾅと文字間空白を揃え、見た目が同じ氏名の表記差を吸収する。 */
    private String normalizeWorkerName(String name) {
        return FormValueNormalizer.normalizeForDisplay(name);
    }

    /**
     * 指定した同一品番・同一作業項目について、作業者別の比較指標を計算する。
     *
     * @param records 作業者ごと・日時順に取得したQR読取履歴
     * @param workers 比較対象作業者
     * @param partnumber 比較対象品番（完全一致）
     * @param workitem 比較対象作業項目（完全一致）
     * @param startDate 集計開始日
     * @param endDate 集計終了日
     * @return 入力された作業者順の比較結果
     */
    public List<WorkerPerformanceSummary> analyze(
            List<Qrcodoscanlog> records,
            List<WorkerCandidate> workers,
            String partnumber,
            String workitem,
            LocalDate startDate,
            LocalDate endDate) {

        Map<String, Accumulator> accumulators = new LinkedHashMap<>();
        Map<String, Accumulator> accumulatorsBySource = new HashMap<>();
        for (WorkerCandidate worker : workers) {
            Accumulator accumulator = new Accumulator(worker);
            accumulators.put(worker.getWorkerKey(), accumulator);
            for (WorkerCandidate.SourceIdentity source : worker.getSourceIdentities()) {
                accumulatorsBySource.put(source.getWorkerKey(), accumulator);
            }
        }

        Map<String, Anchor> anchors = new HashMap<>();
        if (records != null) {
            for (Qrcodoscanlog record : records) {
                processRecord(record, partnumber, workitem, startDate, endDate, accumulatorsBySource, anchors);
            }
        }

        List<WorkerPerformanceSummary> summaries = new ArrayList<>();
        for (Accumulator accumulator : accumulators.values()) {
            summaries.add(accumulator.toSummary());
        }
        return summaries;
    }

    /**
     * 1件の記録を状態遷移として処理する。
     * 停止までの経過時間を区間として確定し、停止後から再開前の時間は含めない。
     * 再開記録は次の作業区間の開始点として扱う。
     */
    private void processRecord(
            Qrcodoscanlog record,
            String selectedPartnumber,
            String selectedWorkitem,
            LocalDate startDate,
            LocalDate endDate,
            Map<String, Accumulator> accumulators,
            Map<String, Anchor> anchors) {

        if (record == null || record.getRecorddate() == null || record.getRecordtime() == null) {
            return;
        }

        String workerKey = WorkerCandidate.createWorkerKey(record.getDepartment(), record.getName());
        Accumulator accumulator = accumulators.get(workerKey);
        if (accumulator == null) {
            return;
        }

        LocalDateTime timestamp = LocalDateTime.of(
                record.getRecorddate().toLocalDate(), record.getRecordtime().toLocalTime());
        String storedWorkitem = safe(record.getWorkitem());
        String storedStatus = safe(record.getWorkstatus());
        boolean legacyStatusRow = storedStatus.isEmpty() && isStatus(storedWorkitem);
        String status = storedStatus.isEmpty()
                ? (legacyStatusRow ? storedWorkitem : STATUS_WORKING)
                : storedStatus;
        String actualWorkitem = legacyStatusRow ? "" : storedWorkitem;

        Anchor previous = anchors.get(workerKey);

        if (STATUS_STOP.equals(status)) {
            // 通常の停止記録は品番・数量が空。更新画面で品番付きへ編集された場合も別品番とは連結しない。
            String stopPartnumber = safe(record.getPartnumber());
            if (previous != null && previous.matches(selectedPartnumber, selectedWorkitem)
                    && (stopPartnumber.isEmpty() || selectedPartnumber.equals(stopPartnumber))
                    && (legacyStatusRow || storedWorkitem.isEmpty()
                            || selectedWorkitem.equals(storedWorkitem))
                    && isInPeriod(timestamp.toLocalDate(), startDate, endDate)) {
                long durationSeconds = Duration.between(previous.timestamp, timestamp).getSeconds();
                if (shouldIncludeInterval(durationSeconds)) {
                    // 品番付き停止へ編集された記録だけ、そのQR自身の数量を使用する。
                    int stopQuantity = stopPartnumber.isEmpty() ? 0 : record.getQuantity();
                    accumulator.addRecord(new WorkPerformanceRecord(
                            previous.timestamp.toLocalDate(),
                            timestamp.toLocalDate(),
                            previous.timestamp.toLocalTime(),
                            timestamp.toLocalTime(),
                            selectedPartnumber, selectedWorkitem, stopQuantity, durationSeconds, true));
                }
                accumulator.setRecentStatus(STATUS_STOP, timestamp);
            }
            anchors.remove(workerKey);
            return;
        }

        Anchor current = new Anchor(
                timestamp,
                safe(record.getPartnumber()),
                actualWorkitem,
                legacyStatusRow);

        if (STATUS_START.equals(status) || STATUS_RESUME.equals(status)) {
            // 開始・再開は時間確定行ではなく、次回読取りに対する開始点として保持する。
            anchors.put(workerKey, current);
            if (current.matches(selectedPartnumber, selectedWorkitem)
                    && isInPeriod(timestamp.toLocalDate(), startDate, endDate)) {
                accumulator.setRecentStatus(status, timestamp);
            }
            return;
        }

        boolean currentMatches = current.matches(selectedPartnumber, selectedWorkitem);
        if (currentMatches && isInPeriod(timestamp.toLocalDate(), startDate, endDate)) {
            if (previous == null
                    || !previous.isCompatibleWith(current, selectedPartnumber, selectedWorkitem)) {
                // 開始点がない読取は所要時間を推定せず、未対応件数として示す。
                accumulator.unmatchedWorkScanCount++;
            } else {
                long durationSeconds = Duration.between(previous.timestamp, current.timestamp).getSeconds();
                if (shouldIncludeInterval(durationSeconds)) {
                    accumulator.addRecord(new WorkPerformanceRecord(
                            previous.timestamp.toLocalDate(),
                            timestamp.toLocalDate(),
                            previous.timestamp.toLocalTime(),
                            timestamp.toLocalTime(),
                            selectedPartnumber,
                            selectedWorkitem,
                            record.getQuantity(),
                            durationSeconds, false));
                }
            }
        }

        // 品番・作業切替も次の区間を正しく判定できるよう、比較対象外の通常記録も開始点として更新する。
        anchors.put(workerKey, current);
        if (currentMatches && isInPeriod(timestamp.toLocalDate(), startDate, endDate)) {
            accumulator.setRecentStatus(status.isEmpty() ? STATUS_WORKING : status, timestamp);
        }
    }

    /**
     * 作業区間を集計対象へ含めるか判定する。
     *
     * 現仕様では異常に長い作業時間も除外せず、日時順の同時刻記録は0秒として含める。
     * 将来、画面設定で異常値除外を追加する場合はこの判定へ条件を集約する。
     */
    private boolean shouldIncludeInterval(long durationSeconds) {
        return durationSeconds >= 0L;
    }

    private boolean isStatus(String value) {
        return STATUS_START.equals(value)
                || STATUS_STOP.equals(value)
                || STATUS_RESUME.equals(value)
                || STATUS_WORKING.equals(value);
    }

    private boolean isInPeriod(LocalDate date, LocalDate startDate, LocalDate endDate) {
        return date != null && !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * 次の作業完了記録まで保持する開始点。
     */
    private static class Anchor {
        private final LocalDateTime timestamp;
        private final String partnumber;
        private final String workitem;
        private final boolean wildcardWorkitem;

        private Anchor(LocalDateTime timestamp, String partnumber, String workitem,
                boolean wildcardWorkitem) {
            this.timestamp = timestamp;
            this.partnumber = partnumber;
            this.workitem = workitem;
            this.wildcardWorkitem = wildcardWorkitem;
        }

        private boolean matches(String selectedPartnumber, String selectedWorkitem) {
            return selectedPartnumber.equals(partnumber)
                    && (wildcardWorkitem || selectedWorkitem.equals(workitem));
        }

        private boolean isCompatibleWith(Anchor current, String selectedPartnumber, String selectedWorkitem) {
            return matches(selectedPartnumber, selectedWorkitem)
                    && current.matches(selectedPartnumber, selectedWorkitem);
        }
    }

    /**
     * 作業者1名分の作業区間を蓄積し、平均・中央値・標準偏差等を一度だけ計算する。
     */
    private static class Accumulator {
        private final WorkerCandidate worker;
        private final List<WorkPerformanceRecord> records = new ArrayList<>();
        private String recentStatus = "－";
        private LocalDateTime recentStatusTimestamp;
        private int unmatchedWorkScanCount;

        private Accumulator(WorkerCandidate worker) {
            this.worker = worker;
        }

        private void addRecord(WorkPerformanceRecord record) {
            records.add(record);
        }

        // 別名ごとにDB履歴が並ぶため、最後に処理した行ではなく最新時刻の状態を残す。
        private void setRecentStatus(String status, LocalDateTime timestamp) {
            if (recentStatusTimestamp == null || !timestamp.isBefore(recentStatusTimestamp)) {
                recentStatus = status;
                recentStatusTimestamp = timestamp;
            }
        }

        private WorkerPerformanceSummary toSummary() {
            WorkerPerformanceSummary summary = new WorkerPerformanceSummary(worker);
            summary.setRecentStatus(recentStatus);
            summary.setUnmatchedWorkScanCount(unmatchedWorkScanCount);

            if (records.isEmpty()) {
                summary.setHistory(Collections.emptyList());
                summary.setMonthlyPerformance(Collections.emptyList());
                return summary;
            }

            List<Long> durations = new ArrayList<>();
            long totalSeconds = 0L;
            long totalQuantity = 0L;
            long quantityDurationSeconds = 0L;
            int quantityRecordCount = 0;
            int noQuantityIntervalCount = 0;
            int zeroDurationIntervalCount = 0;
            int longDurationIntervalCount = 0;
            int stopIntervalCount = 0;

            for (WorkPerformanceRecord record : records) {
                durations.add(record.getDurationSeconds());
                totalSeconds += record.getDurationSeconds();
                if (record.getQuantity() > 0) {
                    totalQuantity += record.getQuantity();
                    quantityDurationSeconds += record.getDurationSeconds();
                    quantityRecordCount++;
                } else {
                    noQuantityIntervalCount++;
                }
                if (record.getDurationSeconds() == 0L) zeroDurationIntervalCount++;
                if (record.getDurationSeconds() >= LONG_INTERVAL_SECONDS) longDurationIntervalCount++;
                if (record.isStopBoundary()) stopIntervalCount++;
            }

            Collections.sort(durations);
            double average = (double) totalSeconds / records.size();
            double median = median(durations);
            double standardDeviation = standardDeviation(durations, average);

            summary.setWorkCount(records.size());
            summary.setTotalSeconds(totalSeconds);
            summary.setAverageSeconds(average);
            summary.setMedianSeconds(median);
            summary.setShortestSeconds(durations.get(0));
            summary.setLongestSeconds(durations.get(durations.size() - 1));
            summary.setTotalQuantity(totalQuantity);
            summary.setAverageQuantity(quantityRecordCount > 0
                    ? (double) totalQuantity / quantityRecordCount
                    : 0.0d);
            summary.setQuantityWorkCount(quantityRecordCount);
            summary.setQuantityDurationSeconds(quantityDurationSeconds);
            summary.setNoQuantityIntervalCount(noQuantityIntervalCount);
            summary.setZeroDurationIntervalCount(zeroDurationIntervalCount);
            summary.setLongDurationIntervalCount(longDurationIntervalCount);
            summary.setStopIntervalCount(stopIntervalCount);
            summary.setSecondsPerUnit(totalQuantity > 0
                    ? (double) quantityDurationSeconds / totalQuantity
                    : null);
            summary.setStandardDeviationSeconds(standardDeviation);
            summary.setVariabilityLevel(toVariabilityLevel(average, standardDeviation));
            List<WorkPerformanceRecord> descendingHistory = new ArrayList<>(records);
            descendingHistory.sort(Comparator.comparing(WorkPerformanceRecord::getWorkDate)
                    .thenComparing(WorkPerformanceRecord::getEndTime)
                    .reversed());
            summary.setLastWorkDate(descendingHistory.get(0).getWorkDate());
            summary.setHistory(descendingHistory);
            summary.setMonthlyPerformance(createMonthlyPerformance(records));
            return summary;
        }

        private double median(List<Long> sortedDurations) {
            int middle = sortedDurations.size() / 2;
            if (sortedDurations.size() % 2 == 0) {
                return (sortedDurations.get(middle - 1) + sortedDurations.get(middle)) / 2.0d;
            }
            return sortedDurations.get(middle);
        }

        private double standardDeviation(List<Long> durations, double average) {
            double squaredTotal = 0.0d;
            for (Long duration : durations) {
                double difference = duration - average;
                squaredTotal += difference * difference;
            }
            return Math.sqrt(squaredTotal / durations.size());
        }

        private String toVariabilityLevel(double average, double standardDeviation) {
            if (average <= 0.0d) {
                return standardDeviation <= 0.0d ? "小" : "大";
            }

            double coefficient = standardDeviation / average;
            if (coefficient < SMALL_VARIABILITY_LIMIT) {
                return "小";
            }
            if (coefficient < MEDIUM_VARIABILITY_LIMIT) {
                return "中";
            }
            return "大";
        }

        private List<MonthlyWorkPerformance> createMonthlyPerformance(
                List<WorkPerformanceRecord> sourceRecords) {

            Map<YearMonth, long[]> monthlyTotals = new LinkedHashMap<>();
            for (WorkPerformanceRecord record : sourceRecords) {
                YearMonth month = YearMonth.from(record.getWorkDate());
                long[] totalAndCount = monthlyTotals.computeIfAbsent(month, ignored -> new long[2]);
                totalAndCount[0] += record.getDurationSeconds();
                totalAndCount[1]++;
            }

            List<MonthlyWorkPerformance> monthly = new ArrayList<>();
            for (Map.Entry<YearMonth, long[]> entry : monthlyTotals.entrySet()) {
                long[] totalAndCount = entry.getValue();
                monthly.add(new MonthlyWorkPerformance(
                        entry.getKey(),
                        (int) totalAndCount[1],
                        (double) totalAndCount[0] / totalAndCount[1]));
            }
            monthly.sort(Comparator.comparing(MonthlyWorkPerformance::getMonth));
            return monthly;
        }
    }
}
