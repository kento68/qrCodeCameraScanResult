<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.Collections,java.util.List,java.util.Locale" %>
<%@ page import="model.IntervalChartData,model.IntervalChartData.Point,model.User" %>
<%!
    /** HTMLへ表示する文字列をエスケープし、検索候補による画面崩れを防止する。 */
    private String h(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    /** JavaScript文字列へ埋め込む横軸ラベルを安全にエスケープする。 */
    private String js(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("<", "\\u003c")
                .replace(">", "\\u003e")
                .replace("&", "\\u0026");
    }

    /** nullをJavaScriptのnull、それ以外を小数値として出力する。 */
    private String jsNumber(Double value) {
        return value == null ? "null" : Double.toString(value);
    }

    /** 秒をExcelの[m]:ssと同じ「総分:秒」形式へ変換する。 */
    private String formatSeconds(Double value) {
        if (value == null) {
            return "－";
        }
        long totalSeconds = Math.max(0L, Math.round(value));
        return String.format(Locale.US, "%d:%02d", totalSeconds / 60L, totalSeconds % 60L);
    }

    /** 計算根拠では、分:秒に加えて元の秒数も表示し、式との対応を確認できるようにする。 */
    private String formatSecondsWithRaw(Double value) {
        if (value == null) {
            return "－";
        }

        String sign = value < 0.0d ? "-" : "";
        long totalSeconds = Math.round(Math.abs(value));
        String minuteSecond = String.format(
                Locale.US, "%s%d:%02d", sign, totalSeconds / 60L, totalSeconds % 60L);
        return minuteSecond + String.format(Locale.US, "（%.1f秒）", value);
    }
%>
<%
    List<String> partnumberOptions = (List<String>) request.getAttribute("partnumberOptions");
    List<String> nameOptions = (List<String>) request.getAttribute("nameOptions");
    List<String> recorddateOptions = (List<String>) request.getAttribute("recorddateOptions");
    List<String> workitemOptions = (List<String>) request.getAttribute("workitemOptions");

    if (partnumberOptions == null) partnumberOptions = Collections.emptyList();
    if (nameOptions == null) nameOptions = Collections.emptyList();
    if (recorddateOptions == null) recorddateOptions = Collections.emptyList();
    if (workitemOptions == null) workitemOptions = Collections.emptyList();

    String action = (String) request.getAttribute("action");
    String selectedPartnumber = (String) request.getAttribute("partnumber");
    String selectedName = (String) request.getAttribute("name");
    String selectedRecorddate = (String) request.getAttribute("recorddate");
    String selectedWorkitem = (String) request.getAttribute("workitem");
    String standardMinutes = (String) request.getAttribute("standardMinutes");
    String err = (String) request.getAttribute("err");
    IntervalChartData chartData = (IntervalChartData) request.getAttribute("chartData");

    if (action == null) action = "";
    if (selectedPartnumber == null) selectedPartnumber = "";
    if (selectedName == null) selectedName = "";
    if (selectedRecorddate == null) selectedRecorddate = "";
    if (selectedWorkitem == null) selectedWorkitem = "";
    if (standardMinutes == null || standardMinutes.isEmpty()) standardMinutes = "30";
    boolean hasSelectedPartnumber = !selectedPartnumber.isEmpty();

    User loginUser = (User) session.getAttribute("loginUser");

    String performanceClass = "performance-normal";
    if (chartData != null && chartData.getPerformanceRate() != null) {
        if (chartData.getPerformanceRate() >= 100.0d) {
            performanceClass = "performance-good";
        } else if (chartData.getPerformanceRate() < 90.0d) {
            performanceClass = "performance-low";
        }
    }
%>
<!DOCTYPE html>
<html lang="ja">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no">

<link rel="stylesheet" href="https://maxcdn.bootstrapcdn.com/bootstrap/4.0.0-beta/css/bootstrap.min.css" crossorigin="anonymous">
<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/app-common.css?v=20260720_required_inline">
<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/chart.css?v=20260719_encoding_fix">

<title>間隔管理図 - QR CodeCameraScan</title>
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

<main class="container-fluid chart-page-container">
    <h1 class="list-page-title">間隔管理図</h1>

    <% if (err != null && !err.isEmpty()) { %>
        <div class="alert alert-danger" role="alert"><%= h(err) %></div>
    <% } %>

    <!--
        form action：Qrcodoscanchart Servlet
        method     ：GET。分析条件をURLへ保持し、再表示時も選択状態を維持する
        parameter  ：partnumber、name、recorddate、workitem、standardMinutes
    -->
    <form action="<%= request.getContextPath() %>/Qrcodoscanchart" method="get" id="chartSearchForm">
        <input type="hidden" name="action" id="chartAction" value="search">

        <fieldset class="chart-search-panel">
            <legend>分析条件</legend>
            <p class="chart-search-note">
                品番で担当者を絞り込み、担当者を選択すると記録日・作業項目をさらに絞り込みます。
            </p>

            <div class="chart-condition-grid">
                <div class="chart-condition-item">
                    <label for="partnumber">品番 <span class="required-mark">必須</span></label>
                    <select id="partnumber" name="partnumber" class="form-control" required>
                        <option value="">品番を選択してください</option>
                        <% for (String option : partnumberOptions) { %>
                            <option value="<%= h(option) %>" <%= option.equals(selectedPartnumber) ? "selected" : "" %>>
                                <%= h(option) %>
                            </option>
                        <% } %>
                    </select>
                </div>

                <div class="chart-condition-item">
                    <label for="name">担当者</label>
                    <select id="name" name="name" class="form-control"
                            <%= hasSelectedPartnumber ? "" : "disabled" %>>
                        <option value=""><%= hasSelectedPartnumber ? "すべての担当者" : "品番を先に選択してください" %></option>
                        <% for (String option : nameOptions) { %>
                            <option value="<%= h(option) %>" <%= option.equals(selectedName) ? "selected" : "" %>>
                                <%= h(option) %>
                            </option>
                        <% } %>
                    </select>
                </div>

                <div class="chart-condition-item">
                    <label for="recorddate">記録日</label>
                    <select id="recorddate" name="recorddate" class="form-control"
                            <%= hasSelectedPartnumber ? "" : "disabled" %>>
                        <option value=""><%= hasSelectedPartnumber ? "すべての記録日" : "品番を先に選択してください" %></option>
                        <% for (String option : recorddateOptions) { %>
                            <option value="<%= h(option) %>" <%= option.equals(selectedRecorddate) ? "selected" : "" %>>
                                <%= h(option) %>
                            </option>
                        <% } %>
                    </select>
                </div>

                <div class="chart-condition-item">
                    <label for="workitem">作業項目</label>
                    <select id="workitem" name="workitem" class="form-control"
                            <%= hasSelectedPartnumber ? "" : "disabled" %>>
                        <option value=""><%= hasSelectedPartnumber ? "すべての作業項目" : "品番を先に選択してください" %></option>
                        <% for (String option : workitemOptions) { %>
                            <option value="<%= h(option) %>" <%= option.equals(selectedWorkitem) ? "selected" : "" %>>
                                <%= h(option) %>
                            </option>
                        <% } %>
                    </select>
                </div>

                <div class="chart-condition-item">
                    <label for="standardMinutes">標準時間（分） <span class="required-mark">必須</span></label>
                    <input type="number" id="standardMinutes" name="standardMinutes" class="form-control"
                           value="<%= h(standardMinutes) %>" min="0.01" max="1440" step="0.01" required>
                </div>
            </div>

            <div class="chart-action-row">
                <button type="submit" class="btn chart-search-button">グラフ表示</button>
                <a href="<%= request.getContextPath() %>/Qrcodoscanchart" class="btn chart-reset-button">条件リセット</a>
            </div>
        </fieldset>
    </form>

    <% if (chartData != null && chartData.isAnalyzable()) { %>
        <!-- Excel上部の集計値に相当する分析結果を、グラフを見る前に確認できるようにする。 -->
        <section class="chart-summary-grid" aria-label="分析結果">
            <div class="chart-summary-card">
                <span class="chart-summary-label">対象記録</span>
                <strong><%= chartData.getRecordCount() %>件</strong>
            </div>
            <div class="chart-summary-card">
                <span class="chart-summary-label">実績標準時間</span>
                <strong><%= formatSeconds(chartData.getPracticalStandardSeconds()) %></strong>
            </div>
            <div class="chart-summary-card">
                <span class="chart-summary-label">平均間隔</span>
                <strong><%= formatSeconds(chartData.getAverageSeconds()) %></strong>
            </div>
            <div class="chart-summary-card">
                <span class="chart-summary-label">σ（MAD推定）</span>
                <strong><%= formatSeconds(chartData.getSigmaSeconds()) %></strong>
            </div>
            <div class="chart-summary-card">
                <span class="chart-summary-label">標準時間</span>
                <strong><%= formatSeconds(chartData.getStandardSeconds()) %></strong>
            </div>
            <div class="chart-summary-card <%= performanceClass %>">
                <span class="chart-summary-label">稼働率</span>
                <strong><%= chartData.getPerformanceRate() == null
                        ? "－"
                        : String.format(Locale.US, "%.1f%%", chartData.getPerformanceRate()) %></strong>
            </div>
        </section>

        <section class="chart-panel">
            <div class="chart-panel-heading">
                <div>
                    <h2>間隔管理図</h2>
                    <p>黒線が実績間隔、赤丸が管理限界外の異常値です。</p>
                </div>
                <div class="chart-range-text">
                    UCL <%= formatSeconds(chartData.getUclSeconds()) %>
                    ／ LCL <%= formatSeconds(chartData.getLclSeconds()) %>
                </div>
            </div>

            <!--
                表示切替はグラフ上の点だけを対象とし、平均・σ・管理限界の計算仕様は変更しない。
                全データと異常値除外後の見え方を、再検索せずその場で比較できるようにする。
            -->
            <div class="chart-display-switch" aria-label="グラフに表示する記録の切り替え">
                <div class="chart-display-buttons" role="group" aria-label="表示モード">
                    <button type="button" class="chart-mode-button is-active"
                            data-chart-mode="all" aria-pressed="true">
                        すべて表示
                        <span><%= chartData.getIntervalCount() %>件</span>
                    </button>
                    <button type="button" class="chart-mode-button"
                            data-chart-mode="normal" aria-pressed="false">
                        異常値を除外
                        <span><%= chartData.getIntervalCount() - chartData.getOutlierCount() %>件</span>
                    </button>
                    <button type="button" class="chart-mode-button"
                            data-chart-mode="outlier" aria-pressed="false"
                            <%= chartData.getOutlierCount() == 0 ? "disabled" : "" %>>
                        異常値のみ
                        <span><%= chartData.getOutlierCount() %>件</span>
                    </button>
                </div>
                <p id="chartDisplayStatus" class="chart-display-status" aria-live="polite">
                    すべての間隔 <%= chartData.getIntervalCount() %>件を表示しています。
                </p>
                <p class="chart-display-note">
                    表示だけを切り替えます。平均・σ・UCL/LCL・実績標準時間・稼働率は、すべての対象データで計算した値のままです。
                </p>
            </div>

            <div class="chart-scroll-area">
                <svg id="intervalControlChart" role="img"
                     aria-label="記録時間ごとの作業間隔、平均、標準時間、管理限界を示す間隔管理図"></svg>
            </div>

            <div class="chart-legend" aria-label="グラフ凡例">
                <span><i class="legend-band"></i>±1σ帯</span>
                <span><i class="legend-average"></i>平均</span>
                <span><i class="legend-interval"></i>間隔</span>
                <span><i class="legend-outlier"></i>異常値</span>
                <span><i class="legend-standard"></i>標準時間</span>
                <span><i class="legend-limit"></i>UCL/LCL</span>
            </div>
        </section>

        <!--
            間隔管理図の用語、計算方法、今回の実数根拠、例題をまとめて表示する。
            現場作業者が統計用語を知らなくても、グラフの線と数値の意味を確認できるようにする。
        -->
        <section class="chart-explanation-panel" aria-labelledby="chartExplanationTitle">
            <div class="chart-explanation-heading">
                <span class="chart-explanation-icon" aria-hidden="true">?</span>
                <div>
                    <h2 id="chartExplanationTitle">このグラフと数字の見方</h2>
                    <p>難しい統計用語を、計算の順番・今回の実数・簡単な例題に分けて説明します。</p>
                </div>
            </div>

            <section class="calculation-overview" aria-labelledby="calculationOverviewTitle">
                <h3 id="calculationOverviewTitle">計算方法の概要</h3>
                <div class="calculation-flow" aria-label="間隔管理図の計算手順">
                    <div class="calculation-step">
                        <span class="calculation-step-number">1</span>
                        <strong>時刻の差を出す</strong>
                        <p>現在時刻－直前時刻で、1回ごとの作業間隔を秒にします。</p>
                    </div>
                    <div class="calculation-step">
                        <span class="calculation-step-number">2</span>
                        <strong>中央を探す</strong>
                        <p>間隔の中央値と、中央値からのずれ（MAD）を求めます。</p>
                    </div>
                    <div class="calculation-step">
                        <span class="calculation-step-number">3</span>
                        <strong>ばらつきを出す</strong>
                        <p>MAD × 1.4826で、通常のばらつきσを推定します。</p>
                    </div>
                    <div class="calculation-step">
                        <span class="calculation-step-number">4</span>
                        <strong>管理線を引く</strong>
                        <p>平均±3σをUCL/LCLとし、範囲外を赤丸にします。</p>
                    </div>
                    <div class="calculation-step">
                        <span class="calculation-step-number">5</span>
                        <strong>稼働率を出す</strong>
                        <p>入力した標準時間÷実績標準時間×100で計算します。</p>
                    </div>
                </div>
            </section>

            <div class="explanation-visual-grid">
                <article class="explanation-card control-chart-picture">
                    <h3>絵で見る管理線</h3>
                    <p>点が中央付近にまとまっていれば安定、管理限界を越えた赤丸は確認が必要な記録です。</p>
                    <svg viewBox="0 0 560 250" role="img"
                         aria-label="平均、1シグマ帯、UCL、LCL、正常点、異常点の位置関係を示す図">
                        <rect x="72" y="34" width="420" height="182" rx="8" class="explanation-svg-bg"></rect>
                        <rect x="72" y="89" width="420" height="64" class="explanation-sigma-band"></rect>
                        <line x1="72" y1="55" x2="492" y2="55" class="explanation-limit-line"></line>
                        <line x1="72" y1="121" x2="492" y2="121" class="explanation-average-line"></line>
                        <line x1="72" y1="190" x2="492" y2="190" class="explanation-limit-line"></line>
                        <polyline points="92,130 148,111 204,143 260,98 316,126 372,41 428,116 478,137"
                                  class="explanation-interval-line"></polyline>
                        <g class="explanation-normal-points">
                            <circle cx="92" cy="130" r="5"></circle><circle cx="148" cy="111" r="5"></circle>
                            <circle cx="204" cy="143" r="5"></circle><circle cx="260" cy="98" r="5"></circle>
                            <circle cx="316" cy="126" r="5"></circle><circle cx="428" cy="116" r="5"></circle>
                            <circle cx="478" cy="137" r="5"></circle>
                        </g>
                        <circle cx="372" cy="41" r="8" class="explanation-outlier-point"></circle>
                        <text x="18" y="60">UCL</text>
                        <text x="18" y="126">平均</text>
                        <text x="18" y="195">LCL</text>
                        <text x="80" y="104" class="explanation-band-label">通常のばらつき目安（±1σ）</text>
                        <text x="385" y="30" class="explanation-outlier-label">要確認</text>
                        <text x="205" y="238" class="explanation-axis-label">記録の順番 →</text>
                    </svg>
                    <p class="explanation-caution">赤丸＝不良確定ではありません。休憩、段取り、設備停止、読取漏れなどの原因確認を促す印です。</p>
                </article>

                <article class="explanation-card glossary-card">
                    <h3>単語の意味</h3>
                    <dl>
                        <dt>間隔</dt>
                        <dd>連続する2つの記録時刻の差です。先頭行と「再開」行には間隔を付けません。</dd>
                        <dt>中央値</dt>
                        <dd>数字を小さい順に並べた中央の値です。極端に長い1件の影響を受けにくい値です。</dd>
                        <dt>MAD</dt>
                        <dd>各間隔が中央値からどれだけ離れたかを求め、そのずれの中央値を取ったものです。</dd>
                        <dt>σ（シグマ）</dt>
                        <dd>通常どの程度ばらつくかの目安です。この画面では「MAD × 1.4826」で推定します。</dd>
                        <dt>±1σ帯</dt>
                        <dd>平均の周辺にある通常のばらつき目安です。合否判定線ではありません。</dd>
                        <dt>UCL / LCL</dt>
                        <dd>上側／下側管理限界です。平均±3σで計算し、LCLが0以下なら画面には表示しません。</dd>
                        <dt>標準時間</dt>
                        <dd>条件欄で入力した目標時間です。実績から自動計算した値ではありません。</dd>
                        <dt>実績標準時間</dt>
                        <dd>平均±2σの範囲内にある間隔だけを再平均した、通常作業の実績目安です。</dd>
                        <dt>稼働率</dt>
                        <dd>標準時間÷実績標準時間×100です。100%は同等、100%超は標準より短時間です。</dd>
                    </dl>
                </article>
            </div>

            <section class="calculation-evidence" aria-labelledby="calculationEvidenceTitle">
                <h3 id="calculationEvidenceTitle">今回表示されている数字の根拠</h3>
                <div class="calculation-source-summary">
                    <strong>計算対象</strong>
                    <span>記録 <%= chartData.getRecordCount() %>件のうち、時刻差を計算できた間隔は
                        <%= chartData.getIntervalCount() %>件です。</span>
                    <small>先頭の記録、「再開」、時刻がない記録は間隔計算から除きます。</small>
                </div>

                <div class="formula-card-grid">
                    <article class="formula-card">
                        <span class="formula-card-number">1</span>
                        <h4>中央値</h4>
                        <p>間隔<%= chartData.getIntervalCount() %>件を小さい順に並べた中央</p>
                        <strong><%= formatSecondsWithRaw(chartData.getMedianSeconds()) %></strong>
                    </article>

                    <article class="formula-card">
                        <span class="formula-card-number">2</span>
                        <h4>MADとσ</h4>
                        <p>MAD＝中央値からのずれの中央値</p>
                        <strong><%= formatSecondsWithRaw(chartData.getMadSeconds()) %></strong>
                        <p class="formula-expression">
                            σ＝<%= String.format(Locale.US, "%.1f", chartData.getMadSeconds()) %>秒 × 1.4826
                            ＝ <%= formatSecondsWithRaw(chartData.getSigmaSeconds()) %>
                        </p>
                    </article>

                    <article class="formula-card">
                        <span class="formula-card-number">3</span>
                        <h4>平均間隔</h4>
                        <p>中央値±2σの範囲だけを採用</p>
                        <p class="formula-range">
                            <%= formatSecondsWithRaw(chartData.getAverageRangeLowerSeconds()) %>
                            ～ <%= formatSecondsWithRaw(chartData.getAverageRangeUpperSeconds()) %>
                        </p>
                        <p class="formula-expression">
                            <%= String.format(Locale.US, "%.1f", chartData.getAverageSourceTotalSeconds()) %>秒
                            ÷ <%= chartData.getAverageSourceCount() %>件
                            ＝ <strong><%= formatSecondsWithRaw(chartData.getAverageSeconds()) %></strong>
                        </p>
                    </article>

                    <article class="formula-card">
                        <span class="formula-card-number">4</span>
                        <h4>管理限界</h4>
                        <p class="formula-expression">
                            UCL＝平均＋3σ<br>
                            ＝ <strong><%= formatSecondsWithRaw(chartData.getUclSeconds()) %></strong>
                        </p>
                        <p class="formula-expression">
                            LCL＝平均－3σ<br>
                            ＝ <strong><%= chartData.getLclSeconds() == null
                                    ? "0以下のため非表示"
                                    : formatSecondsWithRaw(chartData.getLclSeconds()) %></strong>
                        </p>
                        <p>管理限界外：<strong><%= chartData.getOutlierCount() %>件</strong></p>
                    </article>

                    <article class="formula-card">
                        <span class="formula-card-number">5</span>
                        <h4>実績標準時間</h4>
                        <p>確定した平均±2σの範囲だけを再平均</p>
                        <p class="formula-range">
                            <%= formatSecondsWithRaw(chartData.getPracticalRangeLowerSeconds()) %>
                            ～ <%= formatSecondsWithRaw(chartData.getPracticalRangeUpperSeconds()) %>
                        </p>
                        <p class="formula-expression">
                            <%= String.format(Locale.US, "%.1f", chartData.getPracticalSourceTotalSeconds()) %>秒
                            ÷ <%= chartData.getPracticalSourceCount() %>件
                            ＝ <strong><%= formatSecondsWithRaw(chartData.getPracticalStandardSeconds()) %></strong>
                        </p>
                    </article>

                    <article class="formula-card">
                        <span class="formula-card-number">6</span>
                        <h4>稼働率</h4>
                        <% if (chartData.getPerformanceRate() != null) { %>
                            <p class="formula-expression">
                                <%= String.format(Locale.US, "%.1f", chartData.getStandardSeconds()) %>秒（標準）
                                ÷ <%= String.format(Locale.US, "%.1f", chartData.getPracticalStandardSeconds()) %>秒（実績）
                                × 100
                            </p>
                            <strong><%= String.format(Locale.US, "%.1f%%", chartData.getPerformanceRate()) %></strong>
                        <% } else { %>
                            <strong>実績時間が0秒のため計算不可</strong>
                        <% } %>
                    </article>
                </div>
            </section>

            <section class="worked-example" aria-labelledby="workedExampleTitle">
                <h3 id="workedExampleTitle">例題：3回の記録から計算してみる</h3>
                <p>標準時間を10分とし、記録時刻が「09:00 → 09:10 → 09:21」だった場合です。</p>

                <div class="worked-example-layout">
                    <div class="example-timeline-wrap">
                        <svg viewBox="0 0 700 190" role="img"
                             aria-label="9時、9時10分、9時21分の記録と、10分、11分の間隔を示す例題">
                            <defs>
                                <marker id="exampleArrow" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
                                    <path d="M0,0 L8,4 L0,8 Z" class="example-arrow-head"></path>
                                </marker>
                            </defs>
                            <line x1="110" y1="95" x2="590" y2="95" class="example-timeline-line"></line>
                            <line x1="130" y1="62" x2="332" y2="62" class="example-interval-arrow" marker-end="url(#exampleArrow)"></line>
                            <line x1="368" y1="62" x2="570" y2="62" class="example-interval-arrow" marker-end="url(#exampleArrow)"></line>
                            <circle cx="110" cy="95" r="14" class="example-time-point"></circle>
                            <circle cx="350" cy="95" r="14" class="example-time-point"></circle>
                            <circle cx="590" cy="95" r="14" class="example-time-point"></circle>
                            <text x="76" y="132">09:00</text>
                            <text x="316" y="132">09:10</text>
                            <text x="556" y="132">09:21</text>
                            <text x="195" y="48" class="example-interval-label">10分＝600秒</text>
                            <text x="435" y="48" class="example-interval-label">11分＝660秒</text>
                            <text x="78" y="170" class="example-note-label">1件目は直前記録がないため、間隔なし</text>
                        </svg>
                    </div>

                    <ol class="example-calculation-list">
                        <li><strong>間隔：</strong>600秒、660秒</li>
                        <li><strong>中央値：</strong>（600＋660）÷2＝630秒（10:30）</li>
                        <li><strong>ずれ：</strong>|600－630|＝30秒、|660－630|＝30秒</li>
                        <li><strong>MAD：</strong>30秒</li>
                        <li><strong>σ：</strong>30×1.4826＝44.5秒</li>
                        <li><strong>平均：</strong>600秒と660秒の平均＝630秒（10:30）</li>
                        <li><strong>UCL：</strong>630＋3×44.5＝763.4秒（約12:43）</li>
                        <li><strong>LCL：</strong>630－3×44.5＝496.6秒（約8:17）</li>
                        <li><strong>稼働率：</strong>600秒÷630秒×100＝95.2%</li>
                    </ol>
                </div>

                <div class="example-conclusion">
                    <strong>この例の読み方</strong>
                    <p>実績標準時間10分30秒に対し、入力した標準時間は10分なので稼働率は95.2%です。
                       目標より平均30秒長いことを示しますが、品質の良否を直接判定する数字ではありません。</p>
                </div>
            </section>
        </section>
    <% } else if (action.isEmpty() || "filter".equals(action)) { %>
        <div class="chart-empty-guide">
            <%= hasSelectedPartnumber
                    ? "候補を絞り込みました。必要な条件を選択して「グラフ表示」を押してください。"
                    : "最初に品番を選択してください。" %>
        </div>
    <% } %>
</main>

<footer>
    <ul>
        <li><a href="<%= request.getContextPath() %>/Qrcodoscanresultlist">戻る</a></li>
        <li class="contact"><a href="<%= request.getContextPath() %>/Logout">Logout</a></li>
    </ul>
</footer>

<script>
// ------------------------------------------------------------
// 処理概要：標準時間入力を登録前に半角数値へ正規化し、必須条件を確認する
// 目的　　：全角数字による検索失敗と、品番未選択の誤操作を防止する
// ------------------------------------------------------------
const chartSearchForm = document.getElementById("chartSearchForm");
const chartActionInput = document.getElementById("chartAction");
const partnumberSelect = document.getElementById("partnumber");
const nameSelect = document.getElementById("name");
const recorddateSelect = document.getElementById("recorddate");
const workitemSelect = document.getElementById("workitem");
const standardMinutesInput = document.getElementById("standardMinutes");

function normalizeNumericInput(value) {
    return (value || "")
        .replace(/[０-９．]/g, function(character) {
            return character === "．" ? "." : String.fromCharCode(character.charCodeAt(0) - 0xFEE0);
        })
        .replace(/\u3000/g, " ")
        .trim();
}

if (standardMinutesInput) {
    standardMinutesInput.addEventListener("change", function() {
        this.value = normalizeNumericInput(this.value);
    });
}

// 品番変更時は、以前の品番で選択した従属条件をクリアしてから候補を再取得する。
if (partnumberSelect && chartSearchForm && chartActionInput) {
    partnumberSelect.addEventListener("change", function() {
        [nameSelect, recorddateSelect, workitemSelect].forEach(function(selectElement) {
            if (selectElement) {
                selectElement.value = "";
            }
        });

        chartActionInput.value = "filter";
        chartSearchForm.submit();
    });
}

// 担当者変更時は、以前の担当者で選択した記録日・作業項目をクリアして候補を再取得する。
if (nameSelect && chartSearchForm && chartActionInput) {
    nameSelect.addEventListener("change", function() {
        [recorddateSelect, workitemSelect].forEach(function(selectElement) {
            if (selectElement) {
                selectElement.value = "";
            }
        });

        chartActionInput.value = "filter";
        chartSearchForm.submit();
    });
}

if (chartSearchForm) {
    chartSearchForm.addEventListener("submit", function(event) {
        standardMinutesInput.value = normalizeNumericInput(standardMinutesInput.value);

        if (!partnumberSelect.value) {
            event.preventDefault();
            alert("品番を選択してください。");
            partnumberSelect.focus();
            return;
        }

        const minutes = Number(standardMinutesInput.value);
        if (!Number.isFinite(minutes) || minutes <= 0 || minutes > 1440) {
            event.preventDefault();
            alert("標準時間は0より大きく1440以下の数値で入力してください。");
            standardMinutesInput.focus();
        }
    });
}
</script>

<% if (chartData != null && chartData.isAnalyzable()) { %>
<script>
// Servletで計算済みの管理値と各時刻の間隔だけを画面描画へ使用する。
const intervalChartData = {
    labels: [
        <% for (Point point : chartData.getPoints()) { %>"<%= js(point.getLabel()) %>",<% } %>
    ],
    intervals: [
        <% for (Point point : chartData.getPoints()) { %><%= jsNumber(point.getIntervalSeconds()) %>,<% } %>
    ],
    outliers: [
        <% for (Point point : chartData.getPoints()) { %><%= point.isOutlier() %>,<% } %>
    ],
    average: <%= jsNumber(chartData.getAverageSeconds()) %>,
    sigma: <%= jsNumber(chartData.getSigmaSeconds()) %>,
    standard: <%= jsNumber(chartData.getStandardSeconds()) %>,
    ucl: <%= jsNumber(chartData.getUclSeconds()) %>,
    lcl: <%= jsNumber(chartData.getLclSeconds()) %>
};

// ------------------------------------------------------------
// 処理概要：Excelの複合グラフをSVGで再現する
// 目的　　：追加ライブラリなしで、表示モードに応じた実績・標準時間・管理限界を表示する
// ------------------------------------------------------------
function drawIntervalControlChart(data) {
    const svg = document.getElementById("intervalControlChart");
    if (!svg) {
        return;
    }

    // 表示モードを切り替えるたびに、直前のSVG要素をすべて消して再描画する。
    while (svg.firstChild) {
        svg.removeChild(svg.firstChild);
    }

    const SVG_NS = "http://www.w3.org/2000/svg";
    const width = 1200;
    const height = 520;
    const margin = { top: 28, right: 35, bottom: 105, left: 88 };
    const plotWidth = width - margin.left - margin.right;
    const plotHeight = height - margin.top - margin.bottom;

    svg.setAttribute("viewBox", "0 0 " + width + " " + height);
    svg.setAttribute("preserveAspectRatio", "xMidYMid meet");

    function appendElement(tagName, attributes, text, parent) {
        const element = document.createElementNS(SVG_NS, tagName);
        Object.keys(attributes || {}).forEach(function(key) {
            element.setAttribute(key, attributes[key]);
        });
        if (text !== undefined && text !== null) {
            element.textContent = text;
        }
        (parent || svg).appendChild(element);
        return element;
    }

    if (!data.labels.length) {
        appendElement("rect", {
            x: 0, y: 0, width: width, height: height, fill: "#ffffff"
        });
        appendElement("text", {
            x: width / 2,
            y: height / 2,
            "text-anchor": "middle",
            fill: "#566262",
            "font-size": 18,
            "font-weight": "bold"
        }, "この表示モードに該当する間隔はありません。");
        return;
    }

    function formatDuration(seconds) {
        if (seconds === null || !Number.isFinite(seconds)) {
            return "－";
        }
        const rounded = Math.max(0, Math.round(seconds));
        return Math.floor(rounded / 60) + ":" + String(rounded % 60).padStart(2, "0");
    }

    const numericIntervals = data.intervals.filter(function(value) {
        return value !== null && Number.isFinite(value);
    });
    const scaleValues = numericIntervals.concat([
        data.average + data.sigma,
        Math.max(0, data.average - data.sigma),
        data.standard,
        data.ucl,
        data.lcl
    ].filter(function(value) {
        return value !== null && Number.isFinite(value);
    }));

    const yMin = 0;
    const maximum = Math.max.apply(null, scaleValues);
    const yMax = maximum > 0 ? maximum * 1.08 : 60;
    const x = function(index) {
        return data.labels.length === 1
                ? margin.left + plotWidth / 2
                : margin.left + (index / (data.labels.length - 1)) * plotWidth;
    };
    const y = function(value) {
        return margin.top + ((yMax - value) / (yMax - yMin)) * plotHeight;
    };

    // グラフ背景と横方向の目盛線を描画する。
    appendElement("rect", {
        x: margin.left,
        y: margin.top,
        width: plotWidth,
        height: plotHeight,
        fill: "#ffffff"
    });

    const gridCount = 6;
    for (let index = 0; index <= gridCount; index++) {
        const value = yMax * (gridCount - index) / gridCount;
        const gridY = y(value);
        appendElement("line", {
            x1: margin.left,
            y1: gridY,
            x2: margin.left + plotWidth,
            y2: gridY,
            stroke: "#d9dee3",
            "stroke-width": 1
        });
        appendElement("text", {
            x: margin.left - 10,
            y: gridY + 4,
            "text-anchor": "end",
            fill: "#4f5964",
            "font-size": 12
        }, formatDuration(value));
    }

    // 平均±1σの範囲をExcelと同じ薄青色の帯として表示する。
    const bandUpper = Math.min(yMax, data.average + data.sigma);
    const bandLower = Math.max(0, data.average - data.sigma);
    appendElement("rect", {
        x: margin.left,
        y: y(bandUpper),
        width: plotWidth,
        height: Math.max(1, y(bandLower) - y(bandUpper)),
        fill: "#c8c8ff",
        "fill-opacity": 0.55
    });

    function drawHorizontalLine(value, color, dash, widthValue) {
        if (value === null || !Number.isFinite(value)) {
            return;
        }
        const attributes = {
            x1: margin.left,
            y1: y(value),
            x2: margin.left + plotWidth,
            y2: y(value),
            stroke: color,
            "stroke-width": widthValue || 2
        };
        if (dash) {
            attributes["stroke-dasharray"] = dash;
        }
        appendElement("line", attributes);
    }

    drawHorizontalLine(data.average, "#0070c0", null, 2);
    drawHorizontalLine(data.standard, "#e60000", "9 6", 2.5);
    drawHorizontalLine(data.ucl, "#f8b400", "9 4 2 4", 2);
    drawHorizontalLine(data.lcl, "#f8b400", "9 4 2 4", 2);

    // nullの間隔は飛ばし、ExcelのDisplayBlanksAs=xlInterpolatedと同じように前後を接続する。
    const linePoints = [];
    data.intervals.forEach(function(value, index) {
        if (value !== null && Number.isFinite(value)) {
            linePoints.push(x(index) + "," + y(value));
        }
    });
    appendElement("polyline", {
        points: linePoints.join(" "),
        fill: "none",
        stroke: "#111111",
        "stroke-width": 2,
        "stroke-linejoin": "round",
        "stroke-linecap": "round"
    });

    // 実績点は黒、UCL/LCL外の異常値は赤い大きな丸として強調する。
    data.intervals.forEach(function(value, index) {
        if (value === null || !Number.isFinite(value)) {
            return;
        }
        const isOutlier = data.outliers[index] === true;
        const circle = appendElement("circle", {
            cx: x(index),
            cy: y(value),
            r: isOutlier ? 5 : 3,
            fill: isOutlier ? "#ff0000" : "#111111",
            stroke: isOutlier ? "#b00000" : "#111111",
            "stroke-width": 1
        });
        appendElement("title", {}, data.labels[index] + "　間隔 " + formatDuration(value), circle);
    });

    // 縦軸・横軸と軸タイトルを最後に描画し、帯や線に隠れないようにする。
    appendElement("line", {
        x1: margin.left,
        y1: margin.top,
        x2: margin.left,
        y2: margin.top + plotHeight,
        stroke: "#333333",
        "stroke-width": 1.5
    });
    appendElement("line", {
        x1: margin.left,
        y1: margin.top + plotHeight,
        x2: margin.left + plotWidth,
        y2: margin.top + plotHeight,
        stroke: "#333333",
        "stroke-width": 1.5
    });

    const labelStep = Math.max(1, Math.ceil(data.labels.length / 12));
    data.labels.forEach(function(label, index) {
        if (index % labelStep !== 0 && index !== data.labels.length - 1) {
            return;
        }
        const labelX = x(index);
        const labelY = margin.top + plotHeight + 18;
        appendElement("text", {
            x: labelX,
            y: labelY,
            transform: "rotate(45 " + labelX + " " + labelY + ")",
            "text-anchor": "start",
            fill: "#4f5964",
            "font-size": 11
        }, label);
    });

    appendElement("text", {
        x: margin.left + plotWidth / 2,
        y: height - 8,
        "text-anchor": "middle",
        fill: "#333333",
        "font-size": 13,
        "font-weight": "bold"
    }, "記録時間");

    appendElement("text", {
        x: 20,
        y: margin.top + plotHeight / 2,
        transform: "rotate(-90 20 " + (margin.top + plotHeight / 2) + ")",
        "text-anchor": "middle",
        fill: "#333333",
        "font-size": 13,
        "font-weight": "bold"
    }, "間隔（分:秒）");
}

/**
 * 表示モードに応じて実績点だけを抽出する。
 * 平均・σ・標準時間・UCL/LCLは元データの値を引き継ぎ、計算仕様を変更しない。
 */
function createChartDataForMode(sourceData, mode) {
    if (mode === "all") {
        return sourceData;
    }

    const labels = [];
    const intervals = [];
    const outliers = [];

    sourceData.intervals.forEach(function(value, index) {
        if (value === null || !Number.isFinite(value)) {
            return;
        }

        const isOutlier = sourceData.outliers[index] === true;
        const shouldInclude = mode === "normal" ? !isOutlier : isOutlier;
        if (shouldInclude) {
            labels.push(sourceData.labels[index]);
            intervals.push(value);
            outliers.push(isOutlier);
        }
    });

    return Object.assign({}, sourceData, {
        labels: labels,
        intervals: intervals,
        outliers: outliers
    });
}

// 表示切替ボタンからSVGを再描画し、現在何件を表示しているかを利用者へ通知する。
const chartModeButtons = document.querySelectorAll(".chart-mode-button");
const chartDisplayStatus = document.getElementById("chartDisplayStatus");

function switchChartDisplay(mode) {
    const displayData = createChartDataForMode(intervalChartData, mode);
    const allCount = intervalChartData.intervals.filter(function(value) {
        return value !== null && Number.isFinite(value);
    }).length;
    const outlierCount = intervalChartData.outliers.filter(function(value, index) {
        return value === true
                && intervalChartData.intervals[index] !== null
                && Number.isFinite(intervalChartData.intervals[index]);
    }).length;
    const displayedCount = displayData.intervals.filter(function(value) {
        return value !== null && Number.isFinite(value);
    }).length;

    let statusText = "すべての間隔 " + allCount + "件を表示しています。";
    if (mode === "normal") {
        statusText = "異常値 " + outlierCount + "件を除外し、通常値 "
                + displayedCount + "件を表示しています。";
    } else if (mode === "outlier") {
        statusText = "管理限界外の異常値 " + displayedCount + "件だけを表示しています。";
    }

    chartModeButtons.forEach(function(button) {
        const selected = button.getAttribute("data-chart-mode") === mode;
        button.classList.toggle("is-active", selected);
        button.setAttribute("aria-pressed", selected ? "true" : "false");
    });

    if (chartDisplayStatus) {
        chartDisplayStatus.textContent = statusText;
    }

    const svg = document.getElementById("intervalControlChart");
    if (svg) {
        svg.setAttribute("aria-label", statusText + " 平均、標準時間、管理限界は全データ基準です。");
    }
    drawIntervalControlChart(displayData);
}

chartModeButtons.forEach(function(button) {
    button.addEventListener("click", function() {
        if (!this.disabled) {
            switchChartDisplay(this.getAttribute("data-chart-mode"));
        }
    });
});

// 初期表示は従来仕様と同じく、すべての対象データを描画する。
switchChartDisplay("all");
</script>
<% } %>
</body>
</html>
