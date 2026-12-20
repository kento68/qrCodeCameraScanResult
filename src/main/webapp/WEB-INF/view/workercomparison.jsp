<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.time.LocalDate" %>
<%@ page import="java.time.format.DateTimeFormatter" %>
<%@ page import="java.util.ArrayList" %>
<%@ page import="java.util.Collections" %>
<%@ page import="java.util.HashSet" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Locale" %>
<%@ page import="java.util.Set" %>
<%@ page import="model.MonthlyWorkPerformance" %>
<%@ page import="model.User" %>
<%@ page import="model.WorkPerformanceRecord" %>
<%@ page import="model.WorkerCandidate" %>
<%@ page import="model.WorkerPerformanceSummary" %>
<%@ page import="model.WorkerRankingResult" %>

<%!
    // DB値・検索条件をHTMLへ出力する際に特殊文字をｴｽｹｰﾌﾟする。
    private String h(Object value) {
        if (value == null) return "";
        return String.valueOf(value)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    // 1時間未満は分、1分未満は秒、1時間以上は時間と分で表示する。
    private String formatDuration(double seconds) {
        if (seconds < 60.0d) {
            return String.format(Locale.JAPAN, "%.0f秒", seconds);
        }
        if (seconds < 3600.0d) {
            double minutes = seconds / 60.0d;
            return Math.abs(minutes - Math.rint(minutes)) < 0.05d
                    ? String.format(Locale.JAPAN, "%.0f分", minutes)
                    : String.format(Locale.JAPAN, "%.1f分", minutes);
        }
        long roundedSeconds = Math.round(seconds);
        long hours = roundedSeconds / 3600L;
        long minutes = (roundedSeconds % 3600L) / 60L;
        return minutes == 0L ? hours + "時間" : hours + "時間" + minutes + "分";
    }

    private String formatTotalHours(long seconds) {
        return String.format(Locale.JAPAN, "%.1f時間", seconds / 3600.0d);
    }

    private String formatUnitSeconds(Double seconds) {
        return seconds == null ? "－" : String.format(Locale.JAPAN, "%.1f秒/個", seconds);
    }

    private String formatNumber(double value) {
        return Math.abs(value - Math.rint(value)) < 0.05d
                ? String.format(Locale.JAPAN, "%,.0f", value)
                : String.format(Locale.JAPAN, "%,.1f", value);
    }

    private String selected(String actual, String expected) {
        return expected.equals(actual) ? "selected" : "";
    }

    private String checked(String actual, String expected) {
        return expected.equals(actual) ? "checked" : "";
    }
%>

<%
    String err = (String) request.getAttribute("err");
    String department = (String) request.getAttribute("department");
    String partnumber = (String) request.getAttribute("partnumber");
    String workitem = (String) request.getAttribute("workitem");
    String period = (String) request.getAttribute("period");
    String fromDate = (String) request.getAttribute("fromDate");
    String toDate = (String) request.getAttribute("toDate");
    String compareMode = (String) request.getAttribute("compareMode");
    String rankMetric = (String) request.getAttribute("rankMetric");
    LocalDate periodStartDate = (LocalDate) request.getAttribute("periodStartDate");
    LocalDate periodEndDate = (LocalDate) request.getAttribute("periodEndDate");

    if (department == null) department = "";
    if (partnumber == null) partnumber = "";
    if (workitem == null) workitem = "";
    if (period == null) period = "month";
    if (fromDate == null) fromDate = "";
    if (toDate == null) toDate = "";
    if (compareMode == null) compareMode = "all";
    if (rankMetric == null) rankMetric = "unit";

    List<String> departmentOptions = (List<String>) request.getAttribute("departmentOptions");
    List<String> partnumberOptions = (List<String>) request.getAttribute("partnumberOptions");
    List<String> workitemOptions = (List<String>) request.getAttribute("workitemOptions");
    List<WorkerCandidate> workerCandidates = (List<WorkerCandidate>) request.getAttribute("workerCandidates");
    List<String> selectedWorkerTokens = (List<String>) request.getAttribute("selectedWorkerTokens");
    List<WorkerPerformanceSummary> summaries = (List<WorkerPerformanceSummary>) request.getAttribute("summaries");
    WorkerPerformanceSummary detailSummary =
            (WorkerPerformanceSummary) request.getAttribute("detailSummary");
    WorkerRankingResult ranking = (WorkerRankingResult) request.getAttribute("ranking");
    boolean searchExecuted = Boolean.TRUE.equals(request.getAttribute("searchExecuted"));

    if (departmentOptions == null) departmentOptions = Collections.emptyList();
    if (partnumberOptions == null) partnumberOptions = Collections.emptyList();
    if (workitemOptions == null) workitemOptions = Collections.emptyList();
    if (workerCandidates == null) workerCandidates = Collections.emptyList();
    if (selectedWorkerTokens == null) selectedWorkerTokens = Collections.emptyList();
    if (summaries == null) summaries = Collections.emptyList();
    Set<String> selectedWorkerTokenSet = new HashSet<>(selectedWorkerTokens);

    User loginUser = (User) session.getAttribute("loginUser");
    boolean isAdmin = loginUser != null && loginUser.isAdmin();
    DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");
%>
<!DOCTYPE html>
<html lang="ja">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no">
<title>作業者比較</title>
<link rel="stylesheet" href="https://maxcdn.bootstrapcdn.com/bootstrap/4.0.0-beta/css/bootstrap.min.css" crossorigin="anonymous">
<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/app-common.css?v=20260918_worker_comparison">
<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/worker-comparison.css?v=20260922_title">
</head>
<body>

<header>
    <ul>
        <%-- グラフ画面のヘッダーはタブを表示せず、ログイン利用者だけを表示する。 --%>
        <% if (loginUser != null) { %>
            <li class="contact"><%= h(loginUser.getName()) %>:ログイン中</li>
        <% } else { %>
            <li class="contact">Noname:ログイン中</li>
        <% } %>
    </ul>
</header>

<main class="worker-comparison-page">
    <% if (err != null && !err.isEmpty()) { %>
        <div class="alert alert-danger" id="serverMessage" role="alert"><%= h(err) %></div>
    <% } %>

    <h1 class="list-page-title">作業者比較</h1>

    <%--
        form action：WorkerComparison Servlet
        method     ：GET。比較条件をURLへ保持し、候補更新・詳細表示でも同じ条件を維持する
        parameter  ：部署、品番、作業項目、期間、作業者token
    --%>
    <form action="<%= request.getContextPath() %>/WorkerComparison"
          method="get" id="comparisonForm" class="comparison-search-form">
        <input type="hidden" name="action" id="comparisonAction" value="search">
        <input type="hidden" name="detailWorkerToken" id="detailWorkerToken" value="">

        <fieldset class="comparison-condition-panel">
            <legend>比較条件</legend>

            <div class="comparison-condition-grid">
                <div class="comparison-condition-item">
                    <label for="department">部署</label>
                    <select id="department" name="department" class="form-control"
                            onchange="refreshComparisonOptions();">
                        <option value="">全部署</option>
                        <% for (String option : departmentOptions) { %>
                            <option value="<%= h(option) %>" <%= selected(department, option) %>><%= h(option) %></option>
                        <% } %>
                    </select>
                </div>

                <div class="comparison-condition-item">
                    <label for="partnumber">品番 <span class="required-badge">【必須】</span></label>
                    <select id="partnumber" name="partnumber" class="form-control" required
                            onchange="refreshComparisonOptions();">
                        <option value="">品番を選択</option>
                        <% for (String option : partnumberOptions) { %>
                            <option value="<%= h(option) %>" <%= selected(partnumber, option) %>><%= h(option) %></option>
                        <% } %>
                    </select>
                </div>

                <div class="comparison-condition-item">
                    <label for="workitem">作業項目 <span class="required-badge">【必須】</span></label>
                    <select id="workitem" name="workitem" class="form-control" required
                            onchange="refreshComparisonOptions();">
                        <option value="">作業項目を選択</option>
                        <% for (String option : workitemOptions) { %>
                            <option value="<%= h(option) %>" <%= selected(workitem, option) %>><%= h(option) %></option>
                        <% } %>
                    </select>
                </div>

                <div class="comparison-condition-item">
                    <label for="period">対象期間</label>
                    <select id="period" name="period" class="form-control" onchange="periodChanged();">
                        <option value="today" <%= selected(period, "today") %>>本日</option>
                        <option value="week" <%= selected(period, "week") %>>今週</option>
                        <option value="month" <%= selected(period, "month") %>>今月</option>
                        <option value="threeMonths" <%= selected(period, "threeMonths") %>>直近3か月</option>
                        <option value="custom" <%= selected(period, "custom") %>>期間指定</option>
                    </select>
                </div>

                <div class="comparison-condition-item custom-date-item">
                    <label for="fromDate">開始日</label>
                    <input type="date" id="fromDate" name="fromDate" class="form-control"
                           value="<%= h(fromDate) %>" onchange="customDateChanged();">
                </div>

                <div class="comparison-condition-item custom-date-item">
                    <label for="toDate">終了日</label>
                    <input type="date" id="toDate" name="toDate" class="form-control"
                           value="<%= h(toDate) %>" onchange="customDateChanged();">
                </div>
            </div>

            <div class="worker-selection-row">
                <div class="comparison-mode-group" role="group" aria-label="作業者選択方法">
                    <label class="comparison-radio">
                        <input type="radio" name="compareMode" value="all"
                               <%= checked(compareMode, "all") %> onchange="updateWorkerSelection();">
                        全員比較
                    </label>
                    <label class="comparison-radio">
                        <input type="radio" name="compareMode" value="selected"
                               <%= checked(compareMode, "selected") %> onchange="updateWorkerSelection();">
                        2～4名を選択
                    </label>
                </div>

                <div class="worker-multiple-select">
                    <label for="workers">作業者</label>
                    <select id="workers" name="workers" class="form-control" multiple size="5">
                        <% for (WorkerCandidate worker : workerCandidates) { %>
                            <option value="<%= h(worker.getWorkerToken()) %>"
                                    <%= selectedWorkerTokenSet.contains(worker.getWorkerToken()) ? "selected" : "" %>>
                                <%= h(worker.getDisplayName()) %> / <%= h(worker.getDepartment()) %>
                            </option>
                        <% } %>
                    </select>
                    <% if (workerCandidates.isEmpty()) { %>
                        <span class="worker-selection-status">指定期間に比較可能な作業者はいません。</span>
                    <% } else { %>
                        <span class="worker-selection-status"><%= workerCandidates.size() %>名</span>
                    <% } %>
                </div>
                <div class="comparison-rank-setting">
                    <label for="rankMetric">順位の基準</label>
                    <select id="rankMetric" name="rankMetric" class="form-control">
                        <option value="unit" <%= selected(rankMetric, "unit") %>>1個当たり作業時間</option>
                        <option value="median" <%= selected(rankMetric, "median") %>>作業時間の中央値</option>
                    </select>
                </div>
            </div>

            <div class="comparison-search-actions">
                <button type="submit" class="btn comparison-search-button" onclick="return prepareComparisonSearch();">比較表示</button>
                <a href="<%= request.getContextPath() %>/WorkerComparison" class="btn comparison-reset-button">条件解除</a>
            </div>
        </fieldset>
    </form>

    <% if (searchExecuted) { %>
        <section class="comparison-result-section" aria-labelledby="comparisonResultHeading">
            <div class="comparison-section-heading">
                <div>
                    <h2 id="comparisonResultHeading">比較結果</h2>
                    <p><%= h(partnumber) %> × <%= h(workitem) %> / <%= h(periodStartDate) %> ～ <%= h(periodEndDate) %></p>
                </div>
                <span class="comparison-count"><%= summaries.size() %>名</span>
            </div>

            <% if (summaries.isEmpty()) { %>
                <div class="alert alert-warning" role="alert">比較できる作業実績がありません。</div>
            <% } else { %>
                <%-- 表示方式だけを切り替え、検索結果と計算根拠は維持する。 --%>
                <div class="comparison-view-switch" role="tablist" aria-label="比較結果の表示方式">
                    <button type="button" id="tabRanking" class="comparison-view-button is-active" role="tab"
                            aria-selected="true" aria-controls="viewRanking" data-view="viewRanking">ﾗﾝｷﾝｸﾞ</button>
                    <button type="button" id="tabTable" class="comparison-view-button" role="tab"
                            aria-selected="false" aria-controls="viewTable" data-view="viewTable">比較表</button>
                    <button type="button" id="tabChart" class="comparison-view-button" role="tab"
                            aria-selected="false" aria-controls="viewChart" data-view="viewChart">ｸﾞﾗﾌ</button>
                </div>
                <%-- 順位は品番・作業項目・期間が一致する検索結果だけで作る。 --%>
                <section class="ranking-section comparison-view-panel" id="viewRanking" role="tabpanel" aria-labelledby="tabRanking">
                    <div class="ranking-headline">
                        <h3 id="rankingHeading">時間指標ﾗﾝｷﾝｸﾞ</h3>
                        <p><%= "unit".equals(rankMetric) ? "1個当たり作業時間" : "作業時間の中央値" %>
                            / 対象 <%= ranking.getEligibleCount() %>名
                            <% if (ranking.getGroupMedianSeconds() != null) { %>
                                / 比較群の中央値 <strong><%= "unit".equals(rankMetric)
                                        ? formatUnitSeconds(ranking.getGroupMedianSeconds())
                                        : formatDuration(ranking.getGroupMedianSeconds()) %></strong>
                            <% } %>
                        </p>
                    </div>
                    <% if (ranking.getGroupMedianSeconds() == null) { %>
                        <p class="ranking-unavailable">順位には有効な実績がある作業者が2名以上必要です。</p>
                    <% } %>
                    <div class="ranking-list">
                        <% for (WorkerRankingResult.Entry entry : ranking.getEntries()) {
                            WorkerPerformanceSummary ranked = entry.getSummary();
                            String badgeClass = entry.getRank() == 0 ? "not-ranked"
                                    : entry.getRank() == 1 ? "rank-first" : "rank-other";
                            String assessmentClass = "時間面で優位".equals(entry.getAssessment()) ? "assessment-favorable"
                                    : "時間面で劣位".equals(entry.getAssessment()) ? "assessment-unfavorable" : "";
                        %>
                            <div class="ranking-row">
                                <span class="ranking-position <%= badgeClass %>"><%= entry.getRank() == 0 ? "－" : entry.getRank() + "位" %></span>
                                <button type="button" class="ranking-worker-name"
                                        onclick="showWorkerDetail('<%= h(ranked.getWorker().getWorkerToken()) %>');">
                                    <%= h(ranked.getWorker().getDisplayName()) %>
                                </button>
                                <span class="ranking-value"><%= entry.getMetricSeconds() == null ? "－"
                                        : "unit".equals(rankMetric) ? formatUnitSeconds(entry.getMetricSeconds())
                                        : formatDuration(entry.getMetricSeconds()) %></span>
                                <span class="ranking-assessment <%= assessmentClass %>"><%= h(entry.getAssessment()) %></span>
                                <span class="ranking-difference"><%= entry.getDifferencePercent() == null
                                        ? "－"
                                        : String.format(Locale.JAPAN, "%+.1f%%", entry.getDifferencePercent()) %></span>
                                <% if (ranked.getWorkCount() > 0 && ranked.getWorkCount() < 3) { %>
                                    <span class="ranking-sample-note">少数実績</span>
                                <% } %>
                            </div>
                        <% } %>
                    </div>
                    <p class="ranking-caution">順位と優劣はこの時間指標だけの相対比較です。品質・不良率・安全性・担当工程の差は評価していません。</p>
                </section>

                <%-- 作業者を横方向へ並べ、同じ指標を列単位で比較する。 --%>
                <div class="comparison-table-wrap comparison-view-panel" id="viewTable" role="tabpanel" aria-labelledby="tabTable">
                    <table class="comparison-table">
                        <thead>
                            <tr>
                                <th scope="col">比較項目</th>
                                <% for (WorkerPerformanceSummary summary : summaries) { %>
                                    <th scope="col">
                                        <button type="button" class="worker-detail-link"
                                                onclick="showWorkerDetail('<%= h(summary.getWorker().getWorkerToken()) %>');">
                                            <%= h(summary.getWorker().getDisplayName()) %>
                                        </button>
                                        <small><%= h(summary.getWorker().getDepartment()) %></small>
                                    </th>
                                <% } %>
                            </tr>
                        </thead>
                        <tbody>
                            <tr><th scope="row">時間指標順位</th><% for (WorkerPerformanceSummary s : summaries) {
                                WorkerRankingResult.Entry entry = ranking.findByWorkerToken(s.getWorker().getWorkerToken()); %>
                                <td><%= entry == null || entry.getRank() == 0 ? "－" : entry.getRank() + "位" %></td><% } %></tr>
                            <tr><th scope="row">時間面の判定</th><% for (WorkerPerformanceSummary s : summaries) {
                                WorkerRankingResult.Entry entry = ranking.findByWorkerToken(s.getWorker().getWorkerToken()); %>
                                <td><%= entry == null ? "－" : h(entry.getAssessment()) %></td><% } %></tr>
                            <tr><th scope="row">作業回数</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= s.getWorkCount() %>回</td><% } %></tr>
                            <tr><th scope="row">累計作業時間</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= formatTotalHours(s.getTotalSeconds()) %></td><% } %></tr>
                            <tr><th scope="row">平均作業時間</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= s.getWorkCount() == 0 ? "－" : formatDuration(s.getAverageSeconds()) %></td><% } %></tr>
                            <tr><th scope="row">中央値</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= s.getWorkCount() == 0 ? "－" : formatDuration(s.getMedianSeconds()) %></td><% } %></tr>
                            <tr><th scope="row">最短作業時間</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= s.getWorkCount() == 0 ? "－" : formatDuration(s.getShortestSeconds()) %></td><% } %></tr>
                            <tr><th scope="row">最長作業時間</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= s.getWorkCount() == 0 ? "－" : formatDuration(s.getLongestSeconds()) %></td><% } %></tr>
                            <tr><th scope="row">合計生産数量</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= String.format(Locale.JAPAN, "%,d個", s.getTotalQuantity()) %></td><% } %></tr>
                            <tr><th scope="row">平均生産数量</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= s.getTotalQuantity() == 0 ? "－" : formatNumber(s.getAverageQuantity()) + "個" %></td><% } %></tr>
                            <tr><th scope="row">1個当たり作業時間</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= formatUnitSeconds(s.getSecondsPerUnit()) %></td><% } %></tr>
                            <tr><th scope="row">作業時間ばらつき</th><% for (WorkerPerformanceSummary s : summaries) { %><td><span class="variability variability--<%= h(s.getVariabilityLevel()) %>"><%= h(s.getVariabilityLevel()) %></span></td><% } %></tr>
                            <tr><th scope="row">最近の作業状態</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= h(s.getRecentStatus()) %></td><% } %></tr>
                            <tr><th scope="row">最終作業日</th><% for (WorkerPerformanceSummary s : summaries) { %><td><%= s.getLastWorkDate() == null ? "－" : dateFormatter.format(s.getLastWorkDate()) %></td><% } %></tr>
                        </tbody>
                    </table>
                </div>

                <section class="comparison-chart-section comparison-view-panel" id="viewChart" role="tabpanel" aria-labelledby="tabChart">
                    <div class="comparison-section-heading comparison-chart-heading">
                        <div>
                            <h2 id="averageChartHeading">作業時間比較</h2>
                            <p id="metricDescription">平均作業時間</p>
                        </div>
                        <div class="metric-switch" role="group" aria-label="表示指標">
                            <button type="button" class="metric-button is-active" data-metric="average">平均作業時間</button>
                            <button type="button" class="metric-button" data-metric="unit">1個当たり</button>
                        </div>
                    </div>

                    <%
                        double maxAverage = 0.0d;
                        double maxUnit = 0.0d;
                        for (WorkerPerformanceSummary s : summaries) {
                            maxAverage = Math.max(maxAverage, s.getAverageSeconds());
                            if (s.getSecondsPerUnit() != null) maxUnit = Math.max(maxUnit, s.getSecondsPerUnit());
                        }
                    %>
                    <div class="worker-bar-chart" id="workerBarChart" aria-label="作業者別作業時間棒ｸﾞﾗﾌ">
                        <div class="bar-axis-label" id="barAxisLabel">平均作業時間</div>
                        <div class="bar-chart-plot">
                            <% for (WorkerPerformanceSummary s : summaries) {
                                double averageHeight = maxAverage > 0.0d ? (s.getAverageSeconds() / maxAverage) * 190.0d : 0.0d;
                                double unitHeight = maxUnit > 0.0d && s.getSecondsPerUnit() != null
                                        ? (s.getSecondsPerUnit() / maxUnit) * 190.0d : 0.0d;
                            %>
                                <div class="worker-bar-column">
                                    <span class="worker-bar-value"><%= s.getWorkCount() == 0 ? "－" : formatDuration(s.getAverageSeconds()) %></span>
                                    <div class="worker-bar-fill"
                                         data-average-height="<%= String.format(Locale.ROOT, "%.2f", averageHeight) %>"
                                         data-unit-height="<%= String.format(Locale.ROOT, "%.2f", unitHeight) %>"
                                         data-average-label="<%= h(s.getWorkCount() == 0 ? "－" : formatDuration(s.getAverageSeconds())) %>"
                                         data-unit-label="<%= h(formatUnitSeconds(s.getSecondsPerUnit())) %>"
                                         style="height:<%= String.format(Locale.ROOT, "%.2f", averageHeight) %>px;"></div>
                                    <span class="worker-bar-name"><%= h(s.getWorker().getName()) %></span>
                                </div>
                            <% } %>
                        </div>
                    </div>
                </section>
                <%-- 管理図と同様、使用した式と今回の実数を検索結果の直後に示す。 --%>
                <section class="comparison-evidence" aria-labelledby="comparisonEvidenceHeading">
                    <div class="comparison-section-heading">
                        <div>
                            <h2 id="comparisonEvidenceHeading">計算方法と数字の根拠</h2>
                            <p>比較対象：<%= h(partnumber) %> × <%= h(workitem) %> / <%= h(periodStartDate) %> ～ <%= h(periodEndDate) %></p>
                        </div>
                    </div>
                    <div class="calculation-steps">
                        <div><span>01</span><strong>区間を確定</strong><p>同じ作業者・品番・作業項目の直前記録から、次のQR読取または停止までを1回とします。停止後から再開前は含めません。</p></div>
                        <div><span>02</span><strong>時間と数量を集計</strong><p>平均＝全区間の合計秒数÷作業回数。数量は終了側QRから取得します。通常の停止記録は数量0で時間のみ加算します。</p></div>
                        <div><span>03</span><strong>順位と判定</strong><p>選択した時間指標が短い順に順位を付けます。同値は同順位。比較群の中央値から±10%以内を同程度とします。</p></div>
                    </div>
                    <details class="evidence-details" open>
                        <summary>今回の実数を確認</summary>
                        <div class="evidence-table-wrap">
                            <table class="evidence-table">
                                <thead>
                                    <tr><th>作業者</th><th>ID照合</th><th>作業回数</th><th>累計秒数</th><th>平均の計算</th><th>数量あり区間</th><th>数量あり秒数</th><th>合計数量</th><th>1個当たりの計算</th></tr>
                                </thead>
                                <tbody>
                                    <% for (WorkerPerformanceSummary s : summaries) { %>
                                        <tr>
                                            <th scope="row"><%= h(s.getWorker().getDisplayName()) %></th>
                                            <td><%= s.getWorker().getUserid().isEmpty() ? "未照合" : h(s.getWorker().getUserid()) %></td>
                                            <td><%= s.getWorkCount() %>回</td>
                                            <td><%= String.format(Locale.JAPAN, "%,d秒", s.getTotalSeconds()) %></td>
                                            <td><%= s.getWorkCount() == 0 ? "－"
                                                    : String.format(Locale.JAPAN, "%,d ÷ %d = %.1f秒",
                                                            s.getTotalSeconds(), s.getWorkCount(), s.getAverageSeconds()) %></td>
                                            <td><%= s.getQuantityWorkCount() %>回</td>
                                            <td><%= String.format(Locale.JAPAN, "%,d秒", s.getQuantityDurationSeconds()) %></td>
                                            <td><%= String.format(Locale.JAPAN, "%,d個", s.getTotalQuantity()) %></td>
                                            <td><%= s.getTotalQuantity() == 0 ? "－"
                                                    : String.format(Locale.JAPAN, "%,d ÷ %,d = %.1f秒/個",
                                                            s.getQuantityDurationSeconds(), s.getTotalQuantity(),
                                                            s.getSecondsPerUnit()) %></td>
                                        </tr>
                                    <% } %>
                                </tbody>
                            </table>
                        </div>
                    </details>
                    <%-- 集計対象外と要確認の区間を分け、順位の数字を追跡できるようにする。 --%>
                    <details class="evidence-details diagnostics-details" open>
                        <summary>集計対象外・要確認の内訳</summary>
                        <div class="evidence-table-wrap">
                            <table class="evidence-table diagnostics-table">
                                <thead>
                                    <tr>
                                        <th>作業者</th>
                                        <th>開始点なしQR<br>時間集計外</th>
                                        <th>数量なし区間<br>秒/個のみ対象外</th>
                                        <th>停止終点区間<br>時間集計内</th>
                                        <th>0秒区間<br>時間集計内</th>
                                        <th>12時間以上<br>時間集計内</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% for (WorkerPerformanceSummary s : summaries) { %>
                                        <tr>
                                            <th scope="row"><%= h(s.getWorker().getDisplayName()) %></th>
                                            <td><%= s.getUnmatchedWorkScanCount() %>件</td>
                                            <td><%= s.getNoQuantityIntervalCount() %>件</td>
                                            <td><%= s.getStopIntervalCount() %>件</td>
                                            <td><%= s.getZeroDurationIntervalCount() %>件</td>
                                            <td><%= s.getLongDurationIntervalCount() %>件</td>
                                        </tr>
                                    <% } %>
                                </tbody>
                            </table>
                        </div>
                    </details>
                    <div class="calculation-notes">
                        <p><strong>中央値：</strong>作業時間を短い順に並べ、件数が偶数なら中央2件の平均を取ります。区間ごとの値は作業者詳細の履歴で確認できます。</p>
                        <p><strong>ばらつき：</strong>標準偏差＝√［Σ(各区間秒数－平均秒数)² ÷ 作業回数］。変動係数＝標準偏差÷平均。15%未満は小、15%以上30%未満は中、30%以上は大です。</p>
                        <p><strong>判定：</strong>順位対象は実績のある2名以上です。1個当たり基準では数量0・未入力は除き、中央値基準では数量がなくても対象です。比較群の中央値より10%超短ければ「時間面で優位」、10%超長ければ「時間面で劣位」です。</p>
                        <p><strong>境界：</strong>同値は同順位（1位が2名なら次は3位）。比較群の中央値が0秒の場合は割合を計算できないため、0秒以外の判定は「比較不可」です。</p>
                        <p><strong>留意点：</strong>0秒と12時間以上の区間も自動除外しません。数量なし区間は平均・中央値には含め、秒/個からは除きます。作業回数3回未満には「少数実績」を付けます。</p>
                        <p><strong>作業者識別：</strong>実績にIDがないため、全角・半角ｶﾀｶﾅと空白を揃えた同名履歴を統合します。ﾕｰｻﾞｰﾏｽﾀでIDが一意なら部署違いも同じ人として扱います。同名の異なるIDが複数ある場合は誤統合しません。IDのない同姓同名は区別できない点に注意してください。</p>
                    </div>
                </section>
            <% } %>
        </section>
    <% } %>

    <% if (detailSummary != null) { %>
        <%-- 比較表の作業者名から選択された1名分の詳細と根拠履歴を表示する。 --%>
        <section class="worker-detail-section" id="workerDetail" aria-labelledby="workerDetailHeading">
            <div class="comparison-section-heading">
                <div>
                    <h2 id="workerDetailHeading">作業者詳細：<%= h(detailSummary.getWorker().getDisplayName()) %></h2>
                    <p><%= h(detailSummary.getWorker().getDepartment()) %> / <%= h(partnumber) %> / <%= h(workitem) %></p>
                </div>
            </div>

            <dl class="worker-detail-grid">
                <div><dt>作業回数</dt><dd><%= detailSummary.getWorkCount() %>回</dd></div>
                <div><dt>累計作業時間</dt><dd><%= formatTotalHours(detailSummary.getTotalSeconds()) %></dd></div>
                <div><dt>平均作業時間</dt><dd><%= detailSummary.getWorkCount() == 0 ? "－" : formatDuration(detailSummary.getAverageSeconds()) %></dd></div>
                <div><dt>中央値</dt><dd><%= detailSummary.getWorkCount() == 0 ? "－" : formatDuration(detailSummary.getMedianSeconds()) %></dd></div>
                <div><dt>最短時間</dt><dd><%= detailSummary.getWorkCount() == 0 ? "－" : formatDuration(detailSummary.getShortestSeconds()) %></dd></div>
                <div><dt>最長時間</dt><dd><%= detailSummary.getWorkCount() == 0 ? "－" : formatDuration(detailSummary.getLongestSeconds()) %></dd></div>
                <div><dt>合計数量</dt><dd><%= String.format(Locale.JAPAN, "%,d個", detailSummary.getTotalQuantity()) %></dd></div>
                <div><dt>1個当たり</dt><dd><%= formatUnitSeconds(detailSummary.getSecondsPerUnit()) %></dd></div>
                <div><dt>標準偏差</dt><dd><%= detailSummary.getWorkCount() == 0 ? "－" : formatDuration(detailSummary.getStandardDeviationSeconds()) %></dd></div>
                <div><dt>最終作業日</dt><dd><%= detailSummary.getLastWorkDate() == null ? "－" : dateFormatter.format(detailSummary.getLastWorkDate()) %></dd></div>
            </dl>

            <section class="worker-trend-section" aria-labelledby="workerTrendHeading">
                <h3 id="workerTrendHeading">月別平均作業時間の推移</h3>
                <%
                    List<MonthlyWorkPerformance> monthly = detailSummary.getMonthlyPerformance();
                    double maxMonthlySeconds = 0.0d;
                    for (MonthlyWorkPerformance item : monthly) {
                        maxMonthlySeconds = Math.max(maxMonthlySeconds, item.getAverageSeconds());
                    }
                    StringBuilder trendPoints = new StringBuilder();
                    List<Double> pointXs = new ArrayList<>();
                    List<Double> pointYs = new ArrayList<>();
                    for (int i = 0; i < monthly.size(); i++) {
                        double x = monthly.size() == 1 ? 390.0d : 60.0d + (690.0d * i / (monthly.size() - 1));
                        double y = maxMonthlySeconds > 0.0d
                                ? 20.0d + (1.0d - monthly.get(i).getAverageSeconds() / maxMonthlySeconds) * 170.0d
                                : 190.0d;
                        pointXs.add(x);
                        pointYs.add(y);
                        if (trendPoints.length() > 0) trendPoints.append(' ');
                        trendPoints.append(String.format(Locale.ROOT, "%.1f,%.1f", x, y));
                    }
                %>
                <% if (monthly.isEmpty()) { %>
                    <p class="empty-detail-message">月別推移を表示できる作業実績がありません。</p>
                <% } else { %>
                    <div class="trend-chart-wrap">
                        <svg class="trend-chart" viewBox="0 0 780 250" role="img" aria-label="月別平均作業時間推移">
                            <line x1="60" y1="20" x2="60" y2="190" class="trend-axis"></line>
                            <line x1="60" y1="190" x2="750" y2="190" class="trend-axis"></line>
                            <line x1="60" y1="105" x2="750" y2="105" class="trend-grid-line"></line>
                            <text x="52" y="25" text-anchor="end" class="trend-axis-text"><%= formatDuration(maxMonthlySeconds) %></text>
                            <text x="52" y="110" text-anchor="end" class="trend-axis-text"><%= formatDuration(maxMonthlySeconds / 2.0d) %></text>
                            <text x="52" y="195" text-anchor="end" class="trend-axis-text">0分</text>
                            <% if (monthly.size() > 1) { %>
                                <polyline points="<%= trendPoints %>" class="trend-line"></polyline>
                            <% } %>
                            <% for (int i = 0; i < monthly.size(); i++) {
                                MonthlyWorkPerformance item = monthly.get(i);
                                double x = pointXs.get(i);
                                double y = pointYs.get(i);
                            %>
                                <circle cx="<%= String.format(Locale.ROOT, "%.1f", x) %>"
                                        cy="<%= String.format(Locale.ROOT, "%.1f", y) %>" r="5" class="trend-point">
                                    <title><%= h(item.getMonth()) %>：<%= h(formatDuration(item.getAverageSeconds())) %></title>
                                </circle>
                                <text x="<%= String.format(Locale.ROOT, "%.1f", x) %>" y="214"
                                      text-anchor="middle" class="trend-month-label"><%= item.getMonth().getMonthValue() %>月</text>
                                <text x="<%= String.format(Locale.ROOT, "%.1f", x) %>" y="232"
                                      text-anchor="middle" class="trend-month-value"><%= h(formatDuration(item.getAverageSeconds())) %></text>
                            <% } %>
                        </svg>
                    </div>
                <% } %>
            </section>

            <section class="worker-history-section" aria-labelledby="workerHistoryHeading">
                <h3 id="workerHistoryHeading">作業履歴</h3>
                <div class="worker-history-wrap">
                    <table class="worker-history-table">
                        <thead>
                            <tr>
                                <th>作業日</th>
                                <th>品番</th>
                                <th>作業項目</th>
                                <th>数量</th>
                                <th>開始</th>
                                <th>終了</th>
                                <th>終点</th>
                                <th>作業時間</th>
                                <th>1個当たり</th>
                            </tr>
                        </thead>
                        <tbody>
                            <%
                                List<WorkPerformanceRecord> history = detailSummary.getHistory();
                                int historyDisplayCount = Math.min(history.size(), 100);
                                for (int i = 0; i < historyDisplayCount; i++) {
                                    WorkPerformanceRecord record = history.get(i);
                            %>
                                <tr>
                                    <td><%= dateFormatter.format(record.getWorkDate()) %></td>
                                    <td><%= h(record.getPartnumber()) %></td>
                                    <td><%= h(record.getWorkitem()) %></td>
                                    <td><%= record.getQuantity() > 0 ? String.format(Locale.JAPAN, "%,d", record.getQuantity()) : "－" %></td>
                                    <td><%= record.getStartDate().equals(record.getWorkDate())
                                            ? timeFormatter.format(record.getStartTime())
                                            : dateFormatter.format(record.getStartDate()) + " " + timeFormatter.format(record.getStartTime()) %></td>
                                    <td><%= timeFormatter.format(record.getEndTime()) %></td>
                                    <td><%= record.isStopBoundary() ? "停止" : "QR読取" %></td>
                                    <td><%= formatDuration(record.getDurationSeconds()) %></td>
                                    <td><%= formatUnitSeconds(record.getSecondsPerUnit()) %></td>
                                </tr>
                            <% } %>
                            <% if (history.isEmpty()) { %>
                                <tr><td colspan="9" class="empty-table-cell">表示できる作業履歴がありません。</td></tr>
                            <% } %>
                        </tbody>
                    </table>
                </div>
                <% if (detailSummary.getHistory().size() > 100) { %>
                    <p class="history-limit-note">画面負荷を抑えるため、最新100件を表示しています。</p>
                <% } %>
            </section>
        </section>
    <% } %>
</main>

<footer>
    <ul>
        <li><a href="<%= request.getContextPath() %>/Qrcodoscanresultlist">戻る</a></li>
        <li class="contact"><a href="<%= request.getContextPath() %>/Logout">Logout</a></li>
    </ul>
</footer>

<script>
const comparisonForm = document.getElementById("comparisonForm");
const comparisonAction = document.getElementById("comparisonAction");
const detailWorkerToken = document.getElementById("detailWorkerToken");
const periodSelect = document.getElementById("period");
const fromDateInput = document.getElementById("fromDate");
const toDateInput = document.getElementById("toDate");
const workersSelect = document.getElementById("workers");

// 部署・品番・作業項目を変更した際、次のselect候補だけを再取得する。
function refreshComparisonOptions() {
    comparisonAction.value = "options";
    detailWorkerToken.value = "";
    comparisonForm.submit();
}

// 期間指定時だけ開始日・終了日を入力可能にし、既定期間変更時は作業者候補を更新する。
function periodChanged() {
    updateCustomDateState();
    if (periodSelect.value !== "custom") {
        refreshComparisonOptions();
    }
}

function updateCustomDateState() {
    const customPeriod = periodSelect.value === "custom";
    fromDateInput.disabled = !customPeriod;
    toDateInput.disabled = !customPeriod;
    fromDateInput.required = customPeriod;
    toDateInput.required = customPeriod;
}

// 期間指定の日付が両方そろった時点で、対象期間に実績がある作業者候補を更新する。
function customDateChanged() {
    if (periodSelect.value === "custom" && fromDateInput.value && toDateInput.value) {
        refreshComparisonOptions();
    }
}

// 全員比較では複数選択欄を送信対象外とし、前回の任意選択値は画面上に保持する。
function updateWorkerSelection() {
    const selectedMode = document.querySelector('input[name="compareMode"]:checked').value === "selected";
    workersSelect.disabled = !selectedMode;
}

// 比較実行前に画面側でも必須条件と2～4名選択を確認する。Servlet側でも同じ条件を再確認する。
function prepareComparisonSearch() {
    comparisonAction.value = "search";
    detailWorkerToken.value = "";

    if (!document.getElementById("partnumber").value || !document.getElementById("workitem").value) {
        alert("未記入の項目があります。品番と作業項目を確認してください。");
        return false;
    }

    if (periodSelect.value === "custom" && (!fromDateInput.value || !toDateInput.value)) {
        alert("期間指定では開始日と終了日を入力してください。");
        return false;
    }

    const selectedMode = document.querySelector('input[name="compareMode"]:checked').value === "selected";
    if (selectedMode) {
        const selectedCount = Array.from(workersSelect.options).filter(function(option) {
            return option.selected;
        }).length;
        if (selectedCount < 2 || selectedCount > 4) {
            alert("任意比較では作業者を2～4名選択してください。");
            return false;
        }
    }
    return true;
}

// 比較条件を維持したまま、作業者詳細を同じ画面下部へ表示する。
function showWorkerDetail(workerToken) {
    comparisonAction.value = "search";
    detailWorkerToken.value = workerToken;
    workersSelect.disabled = document.querySelector('input[name="compareMode"]:checked').value !== "selected";
    comparisonForm.submit();
}

// 棒ｸﾞﾗﾌは再検索せず、平均作業時間と1個当たり作業時間を切り替える。
document.querySelectorAll(".metric-button").forEach(function(button) {
    button.addEventListener("click", function() {
        const metric = button.dataset.metric;
        document.querySelectorAll(".metric-button").forEach(function(item) {
            item.classList.toggle("is-active", item === button);
        });

        document.querySelectorAll(".worker-bar-fill").forEach(function(bar) {
            const valueElement = bar.parentElement.querySelector(".worker-bar-value");
            if (metric === "unit") {
                bar.style.height = bar.dataset.unitHeight + "px";
                valueElement.textContent = bar.dataset.unitLabel;
            } else {
                bar.style.height = bar.dataset.averageHeight + "px";
                valueElement.textContent = bar.dataset.averageLabel;
            }
        });

        document.getElementById("metricDescription").textContent =
                metric === "unit" ? "1個当たり作業時間" : "平均作業時間";
        document.getElementById("barAxisLabel").textContent =
                metric === "unit" ? "秒/個" : "平均作業時間";
    });
});

updateCustomDateState();
updateWorkerSelection();

// 順位・比較表・ｸﾞﾗﾌは同じ検索結果を使い、表示だけを切り替える。
document.querySelectorAll(".comparison-view-button").forEach(function(button) {
    button.addEventListener("click", function() {
        document.querySelectorAll(".comparison-view-button").forEach(function(item) {
            const active = item === button;
            item.classList.toggle("is-active", active);
            item.setAttribute("aria-selected", String(active));
            document.getElementById(item.dataset.view).hidden = !active;
        });
    });
});
document.querySelectorAll(".comparison-view-button:not(.is-active)").forEach(function(button) {
    document.getElementById(button.dataset.view).hidden = true;
});

// 詳細表示後は対象領域を画面内へ移動し、作業者選択から探し直す手間を減らす。
<% if (detailSummary != null) { %>
document.getElementById("workerDetail").scrollIntoView({ block: "start" });
<% } %>
</script>
</body>
</html>
