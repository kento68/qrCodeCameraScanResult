package service;

import java.sql.Date;
import java.sql.Time;
import java.time.LocalDate;
import java.util.List;

import model.Qrcodoscanlog;
import model.WorkerCandidate;
import model.WorkerPerformanceSummary;
import model.UserInfo;

/** DBを変更せず、開始・停止・再開の区間集計を確認する実行型テスト。 */
public class WorkerComparisonServiceCheck {
    private static final String PART = "P-100";
    private static final String WORK = "組立";
    private final WorkerComparisonService service = new WorkerComparisonService();
    private final WorkerCandidate worker = new WorkerCandidate("U001", "製造", "担当A");

    private static Qrcodoscanlog row(String date, String time, String part,
            String work, String status, int quantity) {
        return rowFor("製造", "担当A", date, time, part, work, status, quantity);
    }

    private static Qrcodoscanlog rowFor(String department, String name, String date, String time,
            String part, String work, String status, int quantity) {
        return new Qrcodoscanlog(Date.valueOf(date), Time.valueOf(time), department, name,
                "QR", part, quantity, "", "", work, status);
    }

    private WorkerPerformanceSummary analyze(LocalDate from, LocalDate to, Qrcodoscanlog... rows) {
        return service.analyze(List.of(rows), List.of(worker), PART, WORK, from, to).get(0);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private void stopAndResume() {
        WorkerPerformanceSummary result = analyze(LocalDate.parse("2026-09-22"), LocalDate.parse("2026-09-22"),
                row("2026-09-22", "08:00:00", PART, WORK, "開始", 0),
                row("2026-09-22", "08:30:00", PART, WORK, "作業中", 10),
                row("2026-09-22", "09:00:00", "", WORK, "停止", 0),
                row("2026-09-22", "10:00:00", PART, WORK, "再開", 0),
                row("2026-09-22", "10:20:00", PART, WORK, "作業中", 20),
                row("2026-09-22", "10:30:00", "", WORK, "停止", 0));
        check(result.getWorkCount() == 4, "停止までの区間を含む作業回数");
        check(result.getTotalSeconds() == 5400L, "停止後から再開前は除外");
        check(result.getTotalQuantity() == 30L, "数量はQR読取からのみ取得");
        check(result.getSecondsPerUnit() == 100.0d, "数量なし停止区間を秒/個から除外");
        check(result.getStopIntervalCount() == 2, "停止区間数");
        check(result.getNoQuantityIntervalCount() == 2, "数量なし区間数");
        check(result.getHistory().stream().filter(record -> record.isStopBoundary()).count() == 2L,
                "停止終点を履歴へ保持");
    }

    private void unmatchedAndPartSwitch() {
        WorkerPerformanceSummary result = analyze(LocalDate.parse("2026-09-22"), LocalDate.parse("2026-09-22"),
                row("2026-09-22", "08:00:00", PART, WORK, "作業中", 5),
                row("2026-09-22", "08:30:00", PART, WORK, "作業中", 5),
                row("2026-09-22", "09:00:00", "P-200", WORK, "作業中", 5),
                row("2026-09-22", "09:30:00", "", WORK, "停止", 0));
        check(result.getUnmatchedWorkScanCount() == 1, "開始点なし読取");
        check(result.getWorkCount() == 1 && result.getTotalSeconds() == 1800L,
                "別品番の停止区間は混ぜない");
    }

    private void midnightAndLegacyStop() {
        WorkerPerformanceSummary result = analyze(LocalDate.parse("2026-09-22"), LocalDate.parse("2026-09-22"),
                row("2026-09-21", "23:50:00", PART, WORK, "開始", 0),
                row("2026-09-22", "00:10:00", "", "停止", "", 0));
        check(result.getWorkCount() == 1 && result.getTotalSeconds() == 1200L,
                "前日開始と旧形式停止を連結");
        check(result.getHistory().get(0).getStartDate().equals(LocalDate.parse("2026-09-21")),
                "日付またぎの開始日を履歴に保持");
    }

    private void editedStopWithQuantity() {
        WorkerPerformanceSummary result = analyze(LocalDate.parse("2026-09-22"), LocalDate.parse("2026-09-22"),
                row("2026-09-22", "08:00:00", PART, WORK, "開始", 0),
                row("2026-09-22", "08:10:00", PART, WORK, "停止", 5));
        check(result.getWorkCount() == 1 && result.getTotalQuantity() == 5L,
                "品番付き停止へ編集されたQR数量を保持");
        check(result.getNoQuantityIntervalCount() == 0, "数量あり停止は秒/個に含める");
    }

    private void zeroAndLongIntervals() {
        WorkerPerformanceSummary result = analyze(LocalDate.parse("2026-09-22"), LocalDate.parse("2026-09-23"),
                row("2026-09-22", "08:00:00", PART, WORK, "開始", 0),
                row("2026-09-22", "08:00:00", "", WORK, "停止", 0),
                row("2026-09-22", "08:00:00", PART, WORK, "再開", 0),
                row("2026-09-23", "09:00:00", "", WORK, "停止", 0));
        check(result.getWorkCount() == 2, "0秒と長時間を除外しない");
        check(result.getZeroDurationIntervalCount() == 1, "0秒の確認件数");
        check(result.getLongDurationIntervalCount() == 1, "12時間以上の確認件数");
    }

    private void ambiguousUserId() {
        WorkerCandidate candidate = new WorkerCandidate("", "製造", "担当A");
        UserInfo first = new UserInfo("U001", "製造", "担当A", "", "", "");
        UserInfo second = new UserInfo("U002", "製造", "担当A", "", "", "");
        check("U001".equals(service.resolveUserIds(List.of(candidate), List.of(first)).get(0).getUserid()),
                "一意照合した場合のみIDを表示");
        check(service.resolveUserIds(List.of(candidate), List.of(first, second)).get(0).getUserid().isEmpty(),
                "同名複数IDを誤って紐付けない");
    }

    private void sameNameAcrossDepartments() {
        String half = "ﾌｧﾑ ﾃｨ ﾘｭｳ";
        String full = "ファム　ティ　リュウ";
        WorkerCandidate old = new WorkerCandidate("", "旧部署", half);
        WorkerCandidate current = new WorkerCandidate("", "現部署", full);
        UserInfo user = new UserInfo("U162", "現部署", full, "", "", "");
        List<WorkerCandidate> resolved = service.resolveUserIds(List.of(old, current), List.of(user));
        check(resolved.size() == 1, "同じ正規化氏名を1候補に統合");
        WorkerCandidate merged = resolved.get(0);
        check("U162".equals(merged.getUserid()) && merged.getSourceIdentities().size() == 2,
                "部署違いの元記録を残してIDを一意照合");
        check("複数部署".equals(merged.getDepartment()), "表示上の部署を誤認しない");

        WorkerPerformanceSummary summary = service.analyze(List.of(
                rowFor("現部署", full, "2026-09-22", "10:00:00", PART, WORK, "開始", 0),
                rowFor("現部署", full, "2026-09-22", "10:10:00", PART, WORK, "作業中", 10),
                rowFor("旧部署", half, "2026-09-21", "09:00:00", PART, WORK, "開始", 0),
                rowFor("旧部署", half, "2026-09-21", "09:20:00", PART, WORK, "作業中", 20)),
                resolved, PART, WORK, LocalDate.parse("2026-09-21"), LocalDate.parse("2026-09-22")).get(0);
        check(summary.getWorkCount() == 2 && summary.getTotalQuantity() == 30L,
                "部署・表記違いの実績を合算");
        check(summary.getLastWorkDate().equals(LocalDate.parse("2026-09-22")),
                "元部署の並び順ではなく最終作業日を表示");

        WorkerPerformanceSummary unpaired = service.analyze(List.of(
                rowFor("現部署", full, "2026-09-22", "10:00:00", PART, WORK, "開始", 0),
                rowFor("旧部署", half, "2026-09-22", "10:10:00", PART, WORK, "作業中", 10)),
                resolved, PART, WORK, LocalDate.parse("2026-09-22"), LocalDate.parse("2026-09-22")).get(0);
        check(unpaired.getWorkCount() == 0 && unpaired.getUnmatchedWorkScanCount() == 1,
                "別部署の開始と読取を誤連結しない");
    }

    private void differentIdsKeepSeparate() {
        WorkerCandidate first = new WorkerCandidate("", "A部署", "同名");
        WorkerCandidate second = new WorkerCandidate("", "B部署", "同名");
        UserInfo firstUser = new UserInfo("U001", "A部署", "同名", "", "", "");
        UserInfo secondUser = new UserInfo("U002", "B部署", "同名", "", "", "");
        check(service.resolveUserIds(List.of(first, second), List.of(firstUser, secondUser)).size() == 2,
                "異なるIDの同名作業者は統合しない");
        check(service.resolveUserIds(List.of(first, second), List.of()).size() == 1,
                "IDのない同名履歴は依頼どおり統合");
    }

    public static void main(String[] args) {
        WorkerComparisonServiceCheck check = new WorkerComparisonServiceCheck();
        check.stopAndResume();
        check.unmatchedAndPartSwitch();
        check.midnightAndLegacyStop();
        check.editedStopWithQuantity();
        check.zeroAndLongIntervals();
        check.ambiguousUserId();
        check.sameNameAcrossDepartments();
        check.differentIdsKeepSeparate();
        System.out.println("WorkerComparisonServiceCheck OK");
    }
}
