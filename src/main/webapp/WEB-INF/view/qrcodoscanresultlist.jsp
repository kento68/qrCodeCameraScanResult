<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8" import="model.*,java.util.*"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%!
    // 画面表示時にHTMLとして解釈される文字をエスケープし、一覧表示の崩れを防止する。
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

%>

<%
    // ------------------------------------------------------------
    // 処理概要：読取履歴一覧と検索・集計に必要な値をServlet/requestから受け取る
    // 目的　　：Qrcodoscanloglist Servlet、DAO、JSP間の受け渡しを明確にする
    // 注意点　：未設定の値は空文字へ統一し、JSP表示時のnull表示やNullPointerExceptionを防止する
    // ------------------------------------------------------------
    List<Qrcodoscanlog> list = (List<Qrcodoscanlog>) request.getAttribute("list");
    Qrcodoscanlog qrcodoscanlog = (Qrcodoscanlog) request.getAttribute("qrcodoscanlog");

    // qrcodoscanlogが未設定の場合でも、画面表示でnullが出ないよう空文字を初期値にする。
    String id = qrcodoscanlog == null ? "" : String.valueOf(qrcodoscanlog.getId());
    String recorddate = qrcodoscanlog == null ? "" : String.valueOf(qrcodoscanlog.getRecorddate());
    String recordtime = qrcodoscanlog == null ? "" : String.valueOf(qrcodoscanlog.getRecordtime());
    String department = qrcodoscanlog == null ? "" : qrcodoscanlog.getDepartment();
    String name = qrcodoscanlog == null ? "" : qrcodoscanlog.getName();
    String qrcodo = qrcodoscanlog == null ? "" : qrcodoscanlog.getQrcodo();
    String partnumber = qrcodoscanlog == null ? "" : qrcodoscanlog.getPartnumber();
    String quantity = qrcodoscanlog == null ? "" : String.valueOf(qrcodoscanlog.getQuantity());
    String inventorymanagementclassification = qrcodoscanlog == null ? "" : qrcodoscanlog.getInventorymanagementclassification();
    String identificationnumber = qrcodoscanlog == null ? "" : qrcodoscanlog.getIdentificationnumber();
    String workitem = qrcodoscanlog == null ? "" : qrcodoscanlog.getWorkitem();

    String err = (String) request.getAttribute("err");
    String msg = (String) request.getAttribute("msg");

    // セッションからログインユーザーを取得し、ヘッダー表示とUserリンク表示可否に使用する。
    User loginUser = (User) session.getAttribute("loginUser");
    boolean isAdmin = loginUser != null && loginUser.isAdmin();

    // 検索フォームで選択された品番。再表示時に選択状態を保持する。
    String selectedPartnumber = (String) request.getAttribute("partnumber");
    if (selectedPartnumber == null) {
        selectedPartnumber = request.getParameter("partnumber");
    }
    if (selectedPartnumber == null) {
        selectedPartnumber = "";
    }
    boolean isPartnumberSelected = selectedPartnumber != null && !selectedPartnumber.isEmpty();
    
    // 検索フォームで選択された作業項目。再表示時に選択状態を保持する。
    String selectedWorkitem = (String) request.getAttribute("workitem");
    if (selectedWorkitem == null) {
        selectedWorkitem = request.getParameter("workitem");
    }
    if (selectedWorkitem == null) {
        selectedWorkitem = "";
    }
    boolean isWorkitemSelected = selectedWorkitem != null && !selectedWorkitem.isEmpty();

    // 集計値は検索条件が選択されている場合だけ計算し、初期表示で全件合計が出ることを防ぐ。
    boolean isSearchSelected = isPartnumberSelected || isWorkitemSelected;
    
    // 画面に表示する集計値。未検索時は0として表示する。
    int todayTotalQuantity = 0;
    int thisMonthTotalQuantity = 0;
    int[] monthlyTotalQuantity = new int[12];

    // 本日判定用の日付。recorddateと比較して本日合計を算出する。
    java.time.LocalDate todayDate = java.time.LocalDate.now();

    // 今年・今月判定用。java.sql.Dateとの比較用にCalendarを使用する。
    java.util.Calendar todayCal = java.util.Calendar.getInstance();
    int currentYear = todayCal.get(java.util.Calendar.YEAR);
    int currentMonth = todayCal.get(java.util.Calendar.MONTH);

    if (isSearchSelected && list != null && !list.isEmpty()) {
        for (Qrcodoscanlog q : list) {
            // recorddateがnullのデータは日付集計できないため、集計対象から除外する。
            if (q.getRecorddate() != null) {
                int qty = q.getQuantity();

                // 記録日が本日と一致する場合、本日の合計個数へ加算する。
                if (q.getRecorddate().toLocalDate().equals(todayDate)) {
                    todayTotalQuantity += qty;
                }

                java.util.Calendar recordCal = java.util.Calendar.getInstance();
                recordCal.setTime(q.getRecorddate());

                int recordYear = recordCal.get(java.util.Calendar.YEAR);
                int recordMonth = recordCal.get(java.util.Calendar.MONTH);

                // 今年のデータだけを月別集計し、前年以前の実績が混ざらないようにする。
                if (recordYear == currentYear) {
                    monthlyTotalQuantity[recordMonth] += qty;

                    // recordMonthは0始まりのため、Calendar.MONTH同士で比較する。
                    if (recordMonth == currentMonth) {
                        thisMonthTotalQuantity += qty;
                    }
                }
            }
        }
    }
%>

<!DOCTYPE html>
<html lang="ja">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no">

<link rel="stylesheet"
      href="https://maxcdn.bootstrapcdn.com/bootstrap/4.0.0-beta/css/bootstrap.min.css"
      integrity="sha384-/Y6pD6FV/Vv2HJnA6t+vslU6fwYXjCFtcEpHbNJ0lyAFsXTsjBbfaDjzALeQsN6M"
      crossorigin="anonymous">

<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/app-common.css?v=20260720_required_inline">
<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/Registration.css?v=20260719_encoding_fix">

<title>QR CodeCameraScan</title>
</head>

<body>

<% if (err != null) { %>
<div class="alert alert-danger" id="errorMessage" role="alert">
    <%= err %>
</div>
<% } %>

<% if (msg != null) { %>
<div class="alert alert-success" id="successMessage" role="alert">
    <%= msg %>
</div>
<% } %>

<header>
    <ul>
        <%-- ユーザーマスタ一覧は管理者向け機能のため、管理者ログイン時だけ表示する。 --%>
        <% if (isAdmin) { %>
            <li><a href="<%= request.getContextPath() %>/Qrcodoscanloglist">Log</a></li>
        <% } %>
        <%-- 同一品番・同一作業項目の作業実績を作業者ごとに比較する画面。 --%>
        <li><a href="<%= request.getContextPath() %>/WorkerComparison">Compare</a></li>
        <%-- Excelの間隔管理図をアプリ上で確認するChart画面。Logタブの横に配置する。 --%>
        <li><a href="<%= request.getContextPath() %>/Qrcodoscanchart">Chart</a></li>
        <%-- セッションのログインユーザー名を表示し、現場端末で誰が操作中か確認できるようにする。 --%>
        <% if (loginUser != null) { %>
            <li class="contact">
                <c:out value="${loginUser.name}" />:ﾛｸﾞｲﾝ中
            </li>
        <% } else { %>
            <li class="contact">
                <c:out value="Noname" />:ﾛｸﾞｲﾝ中
            </li>
        <% } %>
    </ul>
</header>

<div class="container-fluid" style="margin-top:20px;">

<!-- 検索フォーム -->
<!--
    form action：Qrcodoscanresultlist Servlet
    method     ：GET。検索条件をURLパラメータとして保持し、画面再表示時に選択状態を復元する
    parameter  ：action=searchCondition、partnumber、workitem
-->
<form action="<%= request.getContextPath() %>/Qrcodoscanresultlist" method="GET" id="searchForm">

    <fieldset class="form-frame">
        <legend>検索フォーム</legend>

        <div class="frame-note">
            検索情報を入力します。
        </div>

        <input type="hidden" name="action" value="searchCondition">

        <div class="search-form-row">

            <%-- 品番検索条件。選択肢は現在取得済みのlistから重複なしで生成する。 --%>
            <label for="partnumber" class="search-label" id="partnumber_label">
                検索品番
            </label>

            <select id="partnumber" name="partnumber" class="form-control search-select">
                <option value="" id="partnumber_comment">品番を選択してください</option>

                <%
                    if (list != null && !list.isEmpty()) {
                        // LinkedHashSetを使用し、一覧の出現順を保ったまま品番の重複を除外する。
                        Set<String> partnumberSet = new LinkedHashSet<>();

                        for (Qrcodoscanlog q : list) {
                            // 空欄品番は検索候補に出さず、作業者の誤選択を防止する。
                            if (q.getPartnumber() != null && !q.getPartnumber().isEmpty()) {
                                partnumberSet.add(q.getPartnumber());
                            }
                        }

                        for (String pn : partnumberSet) {
                %>
                            <option value="<%= h(pn) %>" <%= pn.equals(selectedPartnumber) ? "selected" : "" %>>
                                <%= h(pn) %>
                            </option>
                <%
                        }
                    }
                %>
            </select>


            <%-- 作業項目検索条件。現場で使用する固定選択肢だけを表示する。 --%>
            <label for="workitem" class="search-label" id="workitem_label">
                作業項目
            </label>

            <select id="workitem" name="workitem" class="form-control search-select">
            	<option value="">作業項目を選択してください</option>
            	<option value="成形" <%= "成形".equals(selectedWorkitem) ? "selected" : "" %>>成形</option>
            	<option value="組立" <%= "組立".equals(selectedWorkitem) ? "selected" : "" %>>組立</option>
            	<option value="検査" <%= "検査".equals(selectedWorkitem) ? "selected" : "" %>>検査</option>
            	<option value="型替" <%= "型替".equals(selectedWorkitem) ? "selected" : "" %>>型替</option>
            </select>

            <button type="submit" class="btn action-button action-button--search">
                検索
            </button>

            <a href="<%= request.getContextPath() %>/Qrcodoscanresultlist" class="btn action-button action-button--reset">
                リセット
            </a>

        </div>

    </fieldset>

</form>


<form action="<%= request.getContextPath() %>/Qrcodoscanresultlist" method="POST">

    <!-- 個数集計 -->
    <!--
        検索結果listをもとに、本日・今月・月別の個数を表示する。
        検索条件未選択時は集計対象を確定できないため、0表示のままにする。
    -->
    <fieldset class="form-frame summary-frame">
        <legend>個数集計</legend>


<div class="selected-info-area">

    <span class="selected-info-label">選択品番</span>

    <% if (isPartnumberSelected) { %>
        <span class="selected-info-value">
            <%= h(selectedPartnumber) %>
        </span>
    <% } else { %>
        <span class="selected-info-value no-selected">
            未選択
        </span>
    <% } %>

    <span class="selected-info-label">選択項目</span>

    <% if (isWorkitemSelected) { %>
        <span class="selected-info-value workitem-value">
            <%= h(selectedWorkitem) %>
        </span>
    <% } else { %>
        <span class="selected-info-value workitem-value no-selected">
            未選択
        </span>
    <% } %>

</div>


        <div class="summary-row">

            <div class="summary-box">
                <div class="summary-label">本日の合計個数</div>
                <div class="summary-value">
                    <%= todayTotalQuantity %><span>個</span>
                </div>
            </div>

            <div class="summary-box">
                <div class="summary-label">今月の合計個数</div>
                <div class="summary-value">
                    <%= thisMonthTotalQuantity %><span>個</span>
                </div>
            </div>

        </div>

        <div class="monthly-summary-title">
            今年の月別合計個数
        </div>

        <div class="monthly-summary-row">

            <% for (int i = 0; i < 12; i++) { %>
                <div class="monthly-summary-box">
                    <div class="monthly-label"><%= (i + 1) %>月</div>
                    <div class="monthly-value">
                        <%= monthlyTotalQuantity[i] %><span>個</span>
                    </div>
                </div>
            <% } %>

        </div>

    </fieldset>


    <!-- 読取履歴一覧 -->
    <!--
        QrcodoscanlogDAOで取得した読取履歴を一覧表示する。
        テーブル列はQrcodoscanlog ModelのgetterとDBカラムの対応を崩さない。
    -->
    <fieldset class="form-frame list-frame">
        <legend>読取履歴一覧</legend>

        <% if (list != null && list.size() > 0) { %>

            <div class="table-scroll-area">

                <table class="table table-striped">
                    <thead>
                        <tr>
                            <th>記録日</th>
                            <th>記録時間</th>
                            <th>部署</th>
                            <th>名前(担当者)</th>
                            <th>QRCode情報</th>
                            <th>品番</th>
                            <th>個数</th>
                            <th>在庫管理区分</th>
                            <th>登録No.</th>
                            <th>作業項目</th>
                            <th>作業状態</th>
                        </tr>
                    </thead>

                    <tbody>
                        <% for (Qrcodoscanlog q : list) { %>
                        <tr>
                            <td><%= h(String.valueOf(q.getRecorddate())) %></td>
                            <td><%= h(String.valueOf(q.getRecordtime())) %></td>
                            <td><%= h(q.getDepartment()) %></td>
                            <td><%= h(q.getName()) %></td>
                            <td><%= h(q.getQrcodo()) %></td>
                            <td><%= h(q.getPartnumber()) %></td>
                            <td><%= q.getQuantity() %></td>
                            <td><%= h(q.getInventorymanagementclassification()) %></td>
                            <td><%= h(q.getIdentificationnumber()) %></td>
                            <td><%= h(q.getWorkitem()) %></td>
                            <td><%= h(q.getWorkstatus()) %></td>
                        </tr>
                        <% } %>
                    </tbody>
                </table>

            </div>

        <% } else { %>

            <div class="alert alert-warning mt-3" role="alert">
                表示するデータがありません。
            </div>

        <% } %>

    </fieldset>

    <footer>
        <ul class="d-flex justify-content-between align-items-center">
            <li>
                <a href="<%= request.getContextPath() %>/Logout">Logout</a>
            </li>
        </ul>
    </footer>

</form>

</div>

<script>
// 検索フォーム内の入力部品。フォーカス時のメッセージ非表示処理に使用する。
const forms = document.getElementsByClassName("form-control");

// Servlet/JSPが表示したエラー・成功メッセージ。
const alerts = document.getElementsByClassName("alert");

// 検索フォーム。送信前の正規化と必須チェックを行う。
const searchForm = document.getElementById("searchForm");

// 品番・作業項目の検索条件。Servletへ送信する直前に空白を整理する。
const partnumberInput = document.getElementById("partnumber");
const workitemInput = document.getElementById("workitem");

// 品番または作業項目が未選択のまま検索された場合に表示するメッセージ。
const requiredMessage = "未記入の項目があります。必須項目を確認してください。";

// ------------------------------------------------------------
// 処理概要：Form送信前に空白のゆれをそろえる
// 目的　　：全角スペースや連続空白による検索条件の不一致を防止する
// 処理内容：全角スペースを半角へ変換し、前後スペース除去と連続空白整理を行う
// ------------------------------------------------------------
function normalizeFormValue(value) {
    return (value || "")
        // 全角スペースを半角スペースへ変換する。
        .replace(/\u3000/g, " ")
        // 前後スペースを削除し、空白だけの入力を空欄として扱えるようにする。
        .trim()
        // タブ、改行、連続する半角スペースを半角スペース1つへ整理する。
        .replace(/[ \t\r\n]+/g, " ");
}

if (searchForm) {
    searchForm.addEventListener("submit", function(event) {
        // Servletへ渡す前に、品番と作業項目の表記ゆれをそろえる。
        partnumberInput.value = normalizeFormValue(partnumberInput.value);
        workitemInput.value = normalizeFormValue(workitemInput.value);

        // 個数集計は検索条件選択時だけ行うため、どちらか一方を必須にする。
        if (!partnumberInput.value && !workitemInput.value) {
            event.preventDefault();
            alert(requiredMessage);
        }
    });
}

// 入力欄へフォーカスした時点で古いメッセージを非表示にし、再入力時の視認性を上げる。
for (let i = 0; i < forms.length; i++) {
    forms[i].addEventListener("focus", () => {
        for (let j = 0; j < alerts.length; j++) {
            alerts[j].style.display = "none";
        }
    });
}
</script>

</body>
</html>
