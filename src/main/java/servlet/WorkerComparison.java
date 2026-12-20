package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.naming.NamingException;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.UserDAO;
import dao.WorkerComparisonDAO;
import model.Qrcodoscanlog;
import model.UserInfo;
import model.WorkerCandidate;
import model.WorkerPerformanceSummary;
import model.WorkerRankingResult;
import service.WorkerComparisonService;
import service.WorkerRankingService;
import util.FormValueNormalizer;

/**
 * 同一品番・同一作業項目における作業者比較画面を表示するServlet。
 *
 * GET検索条件を保持し、候補取得、対象期間判定、選択作業者検証、
 * DAO取得結果の集計Serviceへの受け渡しを担当する。
 */
@WebServlet("/WorkerComparison")
public class WorkerComparison extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private static final String ACTION_SEARCH = "search";
    private static final String PERIOD_TODAY = "today";
    private static final String PERIOD_WEEK = "week";
    private static final String PERIOD_MONTH = "month";
    private static final String PERIOD_THREE_MONTHS = "threeMonths";
    private static final String PERIOD_CUSTOM = "custom";
    private static final String MODE_ALL = "all";
    private static final String MODE_SELECTED = "selected";

    private final WorkerComparisonService comparisonService = new WorkerComparisonService();
    private final WorkerRankingService rankingService = new WorkerRankingService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html; charset=UTF-8");

        WorkerComparisonDAO comparisonDAO = new WorkerComparisonDAO();
        String action = FormValueNormalizer.normalize(request.getParameter("action"));
        String period = resolvePeriod(request.getParameter("period"));
        String compareMode = MODE_SELECTED.equals(request.getParameter("compareMode"))
                ? MODE_SELECTED
                : MODE_ALL;
        String customFrom = FormValueNormalizer.normalize(request.getParameter("fromDate"));
        String customTo = FormValueNormalizer.normalize(request.getParameter("toDate"));
        String rankMetric = WorkerRankingService.METRIC_MEDIAN.equals(request.getParameter("rankMetric"))
                ? WorkerRankingService.METRIC_MEDIAN
                : WorkerRankingService.METRIC_UNIT;
        request.setAttribute("rankMetric", rankMetric);

        DateRange dateRange;
        String dateError = null;
        try {
            dateRange = resolveDateRange(period, customFrom, customTo);
        } catch (IllegalArgumentException e) {
            dateRange = defaultMonthRange();
            dateError = e.getMessage();
        }

        try {
            // ------------------------------------------------------------
            // 処理概要：部署、品番、作業項目の順に実在候補を絞り込む
            // 目的　　：任意文字列をSQL条件へ渡さず、表記揺れと不正な検索条件を防止する
            // ------------------------------------------------------------
            List<String> departmentOptions = comparisonDAO.findDepartmentOptions();
            String department = resolveSelectedOption(
                    request.getParameter("department"), departmentOptions, true, true);

            List<String> partnumberOptions = comparisonDAO.findPartnumberOptions(department);
            String partnumber = resolveSelectedOption(
                    request.getParameter("partnumber"), partnumberOptions, false, true);

            List<String> workitemOptions = comparisonDAO.findWorkitemOptions(department, partnumber);
            String workitem = resolveSelectedOption(
                    request.getParameter("workitem"), workitemOptions, true, true);

            List<WorkerCandidate> workerCandidates = new ArrayList<>();
            if (!partnumber.isEmpty() && !workitem.isEmpty() && dateError == null) {
                workerCandidates = comparisonDAO.findWorkerCandidates(
                        department, partnumber, workitem, dateRange.startDate, dateRange.endDate);

                // 同じ正規化氏名を束ね、ﾕｰｻﾞｰﾏｽﾀにIDが一意なら部署違いの元記録も同じ候補へまとめる。
                List<UserInfo> users = new UserDAO().findAll();
                workerCandidates = comparisonService.resolveUserIds(workerCandidates, users);
            }

            List<String> selectedTokens = normalizeWorkerTokens(request.getParameterValues("workers"));
            setSearchAttributes(
                    request,
                    action,
                    department,
                    partnumber,
                    workitem,
                    period,
                    customFrom,
                    customTo,
                    compareMode,
                    selectedTokens,
                    dateRange,
                    departmentOptions,
                    partnumberOptions,
                    workitemOptions,
                    workerCandidates);

            if (!ACTION_SEARCH.equals(action)) {
                if (dateError != null) {
                    request.setAttribute("err", dateError);
                }
                forwardPage(request, response);
                return;
            }

            String validationError = validateSearch(
                    partnumber, workitem, compareMode, selectedTokens, workerCandidates, dateError);
            if (validationError != null) {
                request.setAttribute("err", validationError);
                forwardPage(request, response);
                return;
            }

            List<WorkerCandidate> comparedWorkers = MODE_ALL.equals(compareMode)
                    ? workerCandidates
                    : selectWorkers(workerCandidates, selectedTokens);

            List<Qrcodoscanlog> records = comparisonDAO.findComparisonRecords(
                    comparedWorkers, dateRange.endDate);
            List<WorkerPerformanceSummary> summaries = comparisonService.analyze(
                    records,
                    comparedWorkers,
                    partnumber,
                    workitem,
                    dateRange.startDate,
                    dateRange.endDate);
            // 同じ検索結果の時間指標のみを順位化し、入力条件が変われば順位も再計算する。
            WorkerRankingResult ranking = rankingService.rank(summaries, rankMetric);

            request.setAttribute("summaries", summaries);
            request.setAttribute("ranking", ranking);
            request.setAttribute("searchExecuted", Boolean.TRUE);

            String detailWorkerToken = normalizeWorkerToken(request.getParameter("detailWorkerToken"));
            WorkerPerformanceSummary detailSummary = findSummary(summaries, detailWorkerToken);
            request.setAttribute("detailWorkerToken", detailWorkerToken);
            request.setAttribute("detailSummary", detailSummary);

            System.out.println("DEBUG : WorkerComparison records = " + records.size()
                    + ", workers = " + summaries.size()
                    + ", partnumber = " + partnumber
                    + ", workitem = " + workitem);

            forwardPage(request, response);
        } catch (SQLException | NamingException e) {
            System.out.println("DEBUG : WorkerComparison DB error = " + e.getMessage());
            request.setAttribute("err", "作業者比較ﾃﾞｰﾀを取得できませんでした。DB接続とﾃｰﾌﾞﾙ構成を確認してください。");
            forwardPage(request, response);
        }
    }

    /**
     * 検索条件と候補をJSPへ渡し、候補更新時も入力値を保持する。
     */
    private void setSearchAttributes(
            HttpServletRequest request,
            String action,
            String department,
            String partnumber,
            String workitem,
            String period,
            String customFrom,
            String customTo,
            String compareMode,
            List<String> selectedTokens,
            DateRange dateRange,
            List<String> departmentOptions,
            List<String> partnumberOptions,
            List<String> workitemOptions,
            List<WorkerCandidate> workerCandidates) {

        request.setAttribute("action", action);
        request.setAttribute("department", department);
        request.setAttribute("partnumber", partnumber);
        request.setAttribute("workitem", workitem);
        request.setAttribute("period", period);
        request.setAttribute("fromDate", customFrom);
        request.setAttribute("toDate", customTo);
        request.setAttribute("compareMode", compareMode);
        request.setAttribute("selectedWorkerTokens", selectedTokens);
        request.setAttribute("periodStartDate", dateRange.startDate);
        request.setAttribute("periodEndDate", dateRange.endDate);
        request.setAttribute("departmentOptions", departmentOptions);
        request.setAttribute("partnumberOptions", partnumberOptions);
        request.setAttribute("workitemOptions", workitemOptions);
        request.setAttribute("workerCandidates", workerCandidates);
    }

    /**
     * 比較実行前に必須条件と任意選択人数を検証する。
     */
    private String validateSearch(
            String partnumber,
            String workitem,
            String compareMode,
            List<String> selectedTokens,
            List<WorkerCandidate> candidates,
            String dateError) {

        if (dateError != null) {
            return dateError;
        }
        if (partnumber.isEmpty() || workitem.isEmpty()) {
            return "未記入の項目があります。品番と作業項目を確認してください。";
        }
        if (candidates.isEmpty()) {
            return "指定条件に該当する作業者がいません。";
        }
        if (MODE_SELECTED.equals(compareMode)) {
            List<WorkerCandidate> selectedWorkers = selectWorkers(candidates, selectedTokens);
            if (selectedWorkers.size() < 2 || selectedWorkers.size() > 4) {
                return "任意比較では作業者を2～4名選択してください。";
            }
        }
        return null;
    }

    private List<WorkerCandidate> selectWorkers(
            List<WorkerCandidate> candidates, List<String> selectedTokens) {

        Map<String, WorkerCandidate> candidateByToken = new LinkedHashMap<>();
        for (WorkerCandidate candidate : candidates) {
            candidateByToken.put(candidate.getWorkerToken(), candidate);
        }

        List<WorkerCandidate> selected = new ArrayList<>();
        for (String token : selectedTokens) {
            WorkerCandidate candidate = candidateByToken.get(token);
            if (candidate != null) {
                selected.add(candidate);
            }
        }
        return selected;
    }

    private WorkerPerformanceSummary findSummary(
            List<WorkerPerformanceSummary> summaries, String workerToken) {
        if (workerToken.isEmpty()) {
            return null;
        }
        for (WorkerPerformanceSummary summary : summaries) {
            if (workerToken.equals(summary.getWorker().getWorkerToken())) {
                return summary;
            }
        }
        return null;
    }

    /**
     * selectから送信された値をDBの実在候補へ戻す。
     */
    private String resolveSelectedOption(
            String submittedValue,
            List<String> options,
            boolean japaneseText,
            boolean allowEmpty) {

        String normalized = japaneseText
                ? FormValueNormalizer.normalizeJapaneseText(submittedValue)
                : FormValueNormalizer.normalize(submittedValue);
        if (normalized.isEmpty() && allowEmpty) {
            return "";
        }

        for (String option : options) {
            String normalizedOption = japaneseText
                    ? FormValueNormalizer.normalizeJapaneseText(option)
                    : FormValueNormalizer.normalize(option);
            if (normalized.equals(normalizedOption)) {
                return option;
            }
        }
        return "";
    }

    private String resolvePeriod(String submittedPeriod) {
        String normalized = FormValueNormalizer.normalize(submittedPeriod);
        if (PERIOD_TODAY.equals(normalized)
                || PERIOD_WEEK.equals(normalized)
                || PERIOD_MONTH.equals(normalized)
                || PERIOD_THREE_MONTHS.equals(normalized)
                || PERIOD_CUSTOM.equals(normalized)) {
            return normalized;
        }
        return PERIOD_MONTH;
    }

    /**
     * 期間選択を集計開始日・終了日に変換する。
     */
    private DateRange resolveDateRange(String period, String customFrom, String customTo) {
        LocalDate today = LocalDate.now();
        if (PERIOD_TODAY.equals(period)) {
            return new DateRange(today, today);
        }
        if (PERIOD_WEEK.equals(period)) {
            return new DateRange(
                    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), today);
        }
        if (PERIOD_THREE_MONTHS.equals(period)) {
            return new DateRange(today.minusMonths(3).plusDays(1), today);
        }
        if (PERIOD_CUSTOM.equals(period)) {
            if (customFrom.isEmpty() || customTo.isEmpty()) {
                throw new IllegalArgumentException("期間指定では開始日と終了日を入力してください。");
            }
            try {
                LocalDate startDate = LocalDate.parse(customFrom);
                LocalDate endDate = LocalDate.parse(customTo);
                if (startDate.isAfter(endDate)) {
                    throw new IllegalArgumentException("対象期間の開始日は終了日以前を指定してください。");
                }
                return new DateRange(startDate, endDate);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("対象期間を正しい日付形式で指定してください。");
            }
        }
        return defaultMonthRange();
    }

    private DateRange defaultMonthRange() {
        LocalDate today = LocalDate.now();
        return new DateRange(today.withDayOfMonth(1), today);
    }

    /**
     * 作業者tokenは画面に出力したBase64URL文字だけを受け付け、重複を除去する。
     */
    private List<String> normalizeWorkerTokens(String[] submittedTokens) {
        Map<String, String> unique = new LinkedHashMap<>();
        if (submittedTokens != null) {
            for (String submittedToken : submittedTokens) {
                String token = normalizeWorkerToken(submittedToken);
                if (!token.isEmpty()) {
                    unique.put(token, token);
                }
            }
        }
        return new ArrayList<>(unique.values());
    }

    private String normalizeWorkerToken(String submittedToken) {
        String token = FormValueNormalizer.normalize(submittedToken);
        return token.matches("^[A-Za-z0-9_-]{1,500}$") ? token : "";
    }

    private void forwardPage(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        RequestDispatcher dispatcher = request.getRequestDispatcher(
                "/WEB-INF/view/workercomparison.jsp");
        dispatcher.forward(request, response);
    }

    /**
     * 検索期間の開始日・終了日をまとめて保持する内部値。
     */
    private static class DateRange {
        private final LocalDate startDate;
        private final LocalDate endDate;

        private DateRange(LocalDate startDate, LocalDate endDate) {
            this.startDate = startDate;
            this.endDate = endDate;
        }
    }
}
