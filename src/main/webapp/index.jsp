<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
    import="dao.UserDAO,java.util.*,model.UserInfo"%>
<%!
    private String escapeHtml(String value) {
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
    // Login Servletから戻されたｴﾗｰ表示、選択済みﾕｰｻﾞｰ、ﾌﾟﾙﾀﾞｳﾝ候補を受け取る。
    String err = (String) request.getAttribute("err");
    String selectedUserid = (String) request.getAttribute("userid");
    if (selectedUserid == null) {
        selectedUserid = request.getParameter("userid") == null ? "" : request.getParameter("userid");
    }

    List<UserInfo> userinfolist = (List<UserInfo>) request.getAttribute("userinfolist");
    if (userinfolist == null) {
        // dailyAssemblyWorkと同じく、初回表示時もﾌﾟﾙﾀﾞｳﾝ候補を取得して表示する。
        userinfolist = new UserDAO().findLoginCandidates();
    }
%>
<!DOCTYPE html>
<html lang="ja">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Login</title>
  <link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/login.css?v=20260719_encoding_fix">
</head>
<body>
  <div class="login-page">
    <% if (err != null) { %>
      <div class="login-page__error"><%= escapeHtml(err) %></div>
    <% } %>

    <form action="${pageContext.request.contextPath}/Login" method="post" name="form-login" id="loginForm">
      <div class="login-page__field">
        <span class="login-page__icon login-page__icon--user"></span>
        <%-- 手入力ではなく、user_master.usersの有効ﾕｰｻﾞｰから選択する。 --%>
        <select id="user" name="userid" required>
          <option value="">ﾕｰｻﾞｰ名を選択</option>
          <%-- 共通ﾕｰｻﾞｰはPINなし、作業者権限固定の共通ｱｶｳﾝﾄとして扱う。 --%>
          <option value="共通ﾕｰｻﾞｰ" <%= "共通ﾕｰｻﾞｰ".equals(selectedUserid) ? "selected" : "" %>>共通ﾕｰｻﾞｰ</option>
          <% for (UserInfo userinfo : userinfolist) {
                 String userid = userinfo.getUserid() == null ? "" : userinfo.getUserid();
                 String userName = userinfo.getName() == null ? "" : userinfo.getName();
                 if (userid.trim().isEmpty() || userName.trim().isEmpty()) {
                     continue;
                 }
          %>
            <option value="<%= escapeHtml(userid) %>"
                    <%= userid.equals(selectedUserid) ? "selected" : "" %>>
              <%= escapeHtml(userid) %> <%= escapeHtml(userName) %>
            </option>
          <% } %>
        </select>
      </div>

      <div class="login-page__field">
        <span class="login-page__icon login-page__icon--pin"></span>
        <input type="password" id="pass" placeholder="Password" name="pass">
      </div>

      <input type="submit" value="Login">
    </form>
  </div>

  <jsp:include page="/footer.jsp"/>

  <script>
    (function () {
      const loginForm = document.getElementById('loginForm');
      const userInput = document.getElementById('user');
      const passInput = document.getElementById('pass');
      const invalidPattern = /[<>"'`\\;&|\x00-\x1F\x7F]/;
      const requiredMessage = '未記入の項目があります。必須項目を確認してください。';

      // 認証前に空白のゆれをそろえ、不要な入力差分を減らす。
      function normalizeLoginValue(value) {
        return (value || '')
          .replace(/\u3000/g, ' ')
          .trim()
          .replace(/[ \t\r\n]+/g, ' ');
      }

      // 送信前に必須入力と禁止文字を確認し、Servletへ不正な値を送らないようにする。
      loginForm.addEventListener('submit', function (event) {
        userInput.value = normalizeLoginValue(userInput.value);
        passInput.value = normalizeLoginValue(passInput.value);

        if (!userInput.value) {
          event.preventDefault();
          alert(requiredMessage);
          return;
        }

        // 共通ﾕｰｻﾞｰだけPINなしを許可する。
        if (userInput.value !== '共通ﾕｰｻﾞｰ' && !passInput.value) {
          event.preventDefault();
          alert(requiredMessage);
          return;
        }

        if (invalidPattern.test(userInput.value) || invalidPattern.test(passInput.value)) {
          event.preventDefault();
          alert('使用できない文字が含まれています。');
        }
      });

      // 共通ﾕｰｻﾞｰ選択時はPIN不要であることを画面側でも明示する。
      userInput.addEventListener('change', function () {
        if (userInput.value === '共通ﾕｰｻﾞｰ') {
          passInput.value = '';
          passInput.placeholder = '共通ﾕｰｻﾞｰはPIN不要';
        } else {
          passInput.placeholder = 'Password';
        }
      });

      userInput.dispatchEvent(new Event('change'));
    })();
  </script>
</body>
</html>
