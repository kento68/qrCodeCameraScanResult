<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8" import="model.*,java.util.*"%>

<%!
    // ------------------------------------------------------------
    // 処理概要：画面表示値をHTMLエスケープする
    // 目的　　：DB値や入力値にHTMLとして解釈される文字が含まれても、画面崩れやXSSを防止する
    // 注意点　：DB登録前の不正文字チェックとは別に、表示時も必ずエスケープする
    // ------------------------------------------------------------
    private String h(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    // 日付・時刻・数量などObject型の値を表示用文字列へ変換する
    private String h(Object value) {
        return value == null ? "" : h(String.valueOf(value));
    }

    // selectの現在値と候補値が一致する場合のみselected属性を出力する
    private String selected(String currentValue, String optionValue) {
        return optionValue.equals(currentValue) ? "selected" : "";
    }
%>

<%
    // ------------------------------------------------------------
    // 処理概要：QrcodoscanlogForm Servletから渡された編集対象データを受け取る
    // 目的　　：更新画面の各入力欄へ既存のqrlogsテーブル値を表示する
    // 注意点　：新規表示や対象未取得時でもnullが画面に出ないよう、空文字を初期値にする
    // ------------------------------------------------------------
    Qrcodoscanlog qrcodoscanlog = (Qrcodoscanlog) request.getAttribute("qrcodoscanlog");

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
    String workstatus = qrcodoscanlog == null ? "" : qrcodoscanlog.getWorkstatus();

    String err = (String) request.getAttribute("err");
    String msg = (String) request.getAttribute("msg");

    // ------------------------------------------------------------
    // 処理概要：ログインユーザー情報をセッションから取得する
    // 目的　　：ヘッダーに現在のログインユーザー名を表示する
    // 注意点　：Login Servletではmodel.Userを保存しているため、UserInfoへキャストしない
    // ------------------------------------------------------------
    User loginUser = (User) session.getAttribute("loginUser");

    // ------------------------------------------------------------
    // 処理概要：部署selectの標準候補と現在値を準備する
    // 目的　　：DBに標準候補外の部署名が入っている場合でも、更新画面で現在値を保持して表示する
    // 注意点　：部署名は完全一致でselected判定されるため、候補に無い現在値は追加候補として表示する
    // ------------------------------------------------------------
    List<String> departmentOptions = Arrays.asList(
            "滋賀事業所 検査・物流",
            "滋賀事業所 営業G",
            "滋賀事業所 品質管理",
            "滋賀工場 樹脂製造G",
            "滋賀工場 ゴム製造G",
            "本社 技術センター",
            "管理者"
    );
    boolean hasCurrentDepartmentOption = department != null
            && !department.isEmpty()
            && departmentOptions.contains(department);
%>

<!DOCTYPE html>
<html lang="ja">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no">

<!-- Bootstrap：既存画面のform-control、btn、alertなどの見た目を維持する -->
<link rel="stylesheet"
      href="https://maxcdn.bootstrapcdn.com/bootstrap/4.0.0-beta/css/bootstrap.min.css"
      integrity="sha384-/Y6pD6FV/Vv2HJnA6t+vslU6fwYXjCFtcEpHbNJ0lyAFsXTsjBbfaDjzALeQsN6M"
      crossorigin="anonymous">

<!-- 共通CSS：qrCodeCameraScanの更新フォームと同じく、必須表示をapp-common.css側で統一する -->
<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/app-common.css?v=20260720_required_inline">

<title>QR CodeCameraScan</title>
</head>

<body>

<% if (err != null) { %>
<div class="alert alert-danger" id="errorMessage" role="alert">
    <%= h(err) %>
</div>
<% } %>

<% if (msg != null) { %>
<div class="alert alert-success" id="successMessage" role="alert">
    <%= h(msg) %>
</div>
<% } %>

<div class="container-fluid" style="margin-top:20px;">

<header>
    <ul>
        <!-- セッションのログインユーザー名を表示し、現場端末で誰が作業中か分かるようにする -->
        <% if (loginUser != null) { %>
            <li class="contact"><%= h(loginUser.getName()) %>:ログイン中</li>
        <% } else { %>
            <li class="contact">Noname:ログイン中</li>
        <% } %>
    </ul>
</header>

<!--
    読み取り履歴の登録・更新フォーム。
    form action：QrcodoscanlogForm Servlet
    method     ：POST
    parameter  ：id、recorddate、recordtime、department、name、qrcodo、partnumber、quantity、
                 inventorymanagementclassification、identificationnumber、workitem、workstatus
-->
<form id="Form" action="<%= request.getContextPath() %>/QrcodoscanlogForm" method="POST">

    <div class="form-row">
        <div class="form-group col-sm-6">
            <label for="recorddate" class="required-label" id="recorddate_label"><b>記録日:</b><span class="required-badge">【必須】</span></label>
            <!-- 記録日は読み取り時点の履歴日付。画面では編集不可だが、更新処理に必要なため送信直前にdisabledを解除する。 -->
            <input type="date" class="form-control" id="recorddate" name="recorddate"
                   value="<%= h(recorddate) %>" placeholder="記録日を入力してください" required disabled>
        </div>

        <div class="form-group col-sm-6">
            <label for="recordtime" class="required-label" id="recordtime_label"><b>記録時間:</b><span class="required-badge">【必須】</span></label>
            <!-- 記録時間は読み取り時点の履歴時刻。画面では編集不可だが、更新処理に必要なため送信直前にdisabledを解除する。 -->
            <input type="time" class="form-control" id="recordtime" name="recordtime"
                   value="<%= h(recordtime) %>" placeholder="記録時間を入力してください" required disabled>
        </div>
    </div>

    <div class="form-row">
        <div class="form-group col-sm-6">
            <label for="department" class="required-label" id="department_label"><b>部署:</b><span class="required-badge">【必須】</span></label>
            <!-- 部署は作業部門を示す必須項目。未選択による登録漏れを防ぐためselectで固定候補から選択する。 -->
            <select class="form-control" id="department" name="department" required>
                <option id="department_comment" value="">部署を選択してください</option>
                <% for (String option : departmentOptions) { %>
                    <option value="<%= h(option) %>" <%= selected(department, option) %>><%= h(option) %></option>
                <% } %>
                <% if (department != null && !department.isEmpty() && !hasCurrentDepartmentOption) { %>
                    <option value="<%= h(department) %>" selected><%= h(department) %>（現在の部署）</option>
                <% } %>
            </select>
        </div>

        <div class="form-group col-sm-6">
            <label for="name" class="required-label" id="name_label"><b>名前(担当者):</b><span class="required-badge">【必須】</span></label>
            <!-- 名前は日本語を許可するが、Servlet側で前後スペース除去と空白整理を行って表記ゆれを防止する。 -->
            <input type="text" class="form-control" id="name" name="name"
                   value="<%= h(name) %>" placeholder="名前(担当者)を入力してください" required>
        </div>
    </div>

    <div class="form-row">
        <div class="form-group col-sm-6">
            <label for="qrcodo" class="required-label" id="qrcodo_label"><b>QRコード情報:</b><span class="required-badge">【必須】</span></label>
            <!-- QRコード情報は読み取り履歴の元情報。品番や登録No.の確認元になるため必須にする。 -->
            <input type="text" class="form-control" id="qrcodo" name="qrcodo"
                   value="<%= h(qrcodo) %>" placeholder="QRコード情報を入力してください" required>
        </div>
    </div>

    <div class="form-row">
        <div class="form-group col-sm-6">
            <label for="partnumber" class="required-label" id="partnumber_label"><b>品番:</b><span class="required-badge">【必須】</span></label>
            <!-- 品番は検索・CSV出力で使用するため、Servlet側で半角変換と不正文字チェックを行う。 -->
            <input type="text" class="form-control" id="partnumber" name="partnumber"
                   value="<%= h(partnumber) %>" placeholder="品番を入力してください" required>
        </div>

        <div class="form-group col-sm-6">
            <label for="quantity" class="required-label" id="quantity_label"><b>数量:</b><span class="required-badge">【必須】</span></label>
            <!-- 数量はDBの数値項目。Servlet側でInteger変換し、数値以外は更新処理を止める。 -->
            <input type="number" class="form-control" id="quantity" name="quantity"
                   value="<%= h(quantity) %>" placeholder="数量を入力してください" required>
        </div>
    </div>

    <div class="form-row">
        <div class="form-group col-sm-6">
            <label for="inventorymanagementclassification" class="required-label" id="inventorymanagementclassification_label"><b>在庫管理区分:</b><span class="required-badge">【必須】</span></label>
            <!-- 在庫管理区分は在庫扱いを判定する業務項目。空欄登録を防ぐため必須にする。 -->
            <input type="text" class="form-control" id="inventorymanagementclassification"
                   name="inventorymanagementclassification"
                   value="<%= h(inventorymanagementclassification) %>"
                   placeholder="在庫管理区分を入力してください" required>
        </div>

        <div class="form-group col-sm-6">
            <label for="identificationnumber" class="required-label" id="identificationnumber_label"><b>登録No:</b><span class="required-badge">【必須】</span></label>
            <!-- 登録No.は後続確認や検索で使用する識別番号。Servlet側で前後スペース除去を行う。 -->
            <input type="text" class="form-control" id="identificationnumber"
                   name="identificationnumber"
                   value="<%= h(identificationnumber) %>"
                   placeholder="登録No.を入力してください" required>
        </div>
    </div>

    <div class="form-row">
        <div class="form-group col-sm-6">
            <label for="workitem" class="required-label" id="workitem_label"><b>作業項目:</b><span class="required-badge">【必須】</span></label>
            <!-- 作業項目は読み取り履歴の作業分類。結果一覧の絞り込みにも関係するため必須にする。 -->
            <input type="text" class="form-control" id="workitem" name="workitem"
                   value="<%= h(workitem) %>" placeholder="作業項目を入力してください" required>
        </div>

        <div class="form-group col-sm-6">
            <label for="workstatus" class="required-label" id="workstatus_label"><b>作業状態:</b><span class="required-badge">【必須】</span></label>
            <!-- 作業状態は更新時に必ず確認する。hiddenではなく選択式にし、固定候補から選択する。 -->
            <select class="form-control" id="workstatus" name="workstatus" required>
                <option value="">作業状態を選択してください</option>
                <option value="開始" <%= selected(workstatus, "開始") %>>開始</option>
                <option value="停止" <%= selected(workstatus, "停止") %>>停止</option>
                <option value="再開" <%= selected(workstatus, "再開") %>>再開</option>
                <option value="作業中" <%= selected(workstatus, "作業中") %>>作業中</option>
            </select>
        </div>
    </div>

    <% if (!id.isEmpty()) { %>
        <!-- 更新対象のDB主キー。新規登録時は空のため送信しない。 -->
        <input type="hidden" name="id" value="<%= h(id) %>">
    <% } %>

    <!-- 更新ボタン。送信前にdisabled項目を有効化し、Servletへ必要な値を渡す。 -->
    <button type="submit" class="btn btn-primary custom-btn" id="registration" style="margin-left: 15px;" onclick="submitForm(event)">
        <%= id.isEmpty() ? "登録" : "更新" %>
    </button>

    <footer>
        <ul class="d-flex justify-content-between align-items-center">
            <li><a href="<%= request.getContextPath() %>/Qrcodoscanloglist">戻る</a></li>
        </ul>
    </footer>
</form>

</div>

<script>
// ------------------------------------------------------------
// 処理概要：入力開始時に古いメッセージを非表示にする
// 目的　　：修正入力中に過去のエラー・成功メッセージが残り、作業者が誤認することを防止する
// ------------------------------------------------------------
const forms = document.getElementsByClassName("form-control");
const alerts = document.getElementsByClassName("alert");

for (let i = 0; i < forms.length; i++) {
    forms[i].addEventListener("focus", () => {
        for (let j = 0; j < alerts.length; j++) {
            alerts[j].style.display = "none";
        }
    });
}

// ------------------------------------------------------------
// 処理概要：disabled項目を有効化してからフォーム送信する
// 目的　　：recorddate、recordtimeは画面上では編集不可にしつつ、Servletの更新処理へ値を渡す
// 注意点　：disabledのままだとHTTP parameterとして送信されない
// ------------------------------------------------------------
function submitForm(event) {
    event.preventDefault();
    const form = document.getElementById("Form");
    document.getElementById("recorddate").removeAttribute("disabled");
    document.getElementById("recordtime").removeAttribute("disabled");

    // required項目をブラウザ側でも確認してから送信し、作業状態の未選択を防止する。
    if (!form.checkValidity()) {
        form.reportValidity();
        return;
    }

    form.submit();
}
</script>
</body>
</html>
