package servlet;

import java.io.IOException;
import java.util.List;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import dao.QrcodoscanlogDAO;
import dao.UserDAO;
import model.Qrcodoscanlog;
import model.User;
import model.UserInfo;

/**
 * ﾛｸﾞｲﾝ処理用Servlet。
 *
 * GETではﾛｸﾞｲﾝ候補を取得してindex.jspへ表示し、
 * POSTでは選択ﾕｰｻﾞｰとPINを検証して読取履歴一覧へ遷移する。
 */
@WebServlet("/Login")
@MultipartConfig
public class Login extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String REQUIRED_MESSAGE = "未記入の項目があります。必須項目を確認してください。";
    private QrcodoscanlogDAO dao = new QrcodoscanlogDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        System.out.println("DEBUG : Login doGet");

        // index.jspを直接開いた場合でもﾕｰｻﾞｰ選択ﾘｽﾄを表示できるようにする。
        UserDAO userDAO = new UserDAO();
        request.setAttribute("userinfolist", userDAO.findLoginCandidates());

        RequestDispatcher rd = request.getRequestDispatcher("/index.jsp");
        rd.forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        // 前後空白と全角ｽﾍﾟｰｽを吸収し、入力ゆれによる認証失敗を減らす。
        String name = normalize(request.getParameter("userid"));
        String pass = normalize(request.getParameter("pass"));

        System.out.println("DEBUG : Login doPost");
        System.out.println("DEBUG : Login userid = " + name);

        UserDAO userDAO = new UserDAO();

        if (name.isEmpty()) {
            System.out.println("DEBUG : Login validation = required blank");
            forwardLoginError(request, response, userDAO, name, REQUIRED_MESSAGE);
            return;
        }

        // 共通ﾕｰｻﾞｰだけはPINなしを許可し、DBの権限ではなく作業者権限に固定する。
        // 定数や入力値が未設定でもNullPointerExceptionにならないよう、Objects.equalsで比較する。
        boolean isCommonUser = java.util.Objects.equals(UserDAO.COMMON_USER_NAME, name);
        boolean isPasswordlessCommonLogin = isCommonUser && pass.isEmpty();

        if (!isCommonUser && pass.isEmpty()) {
            System.out.println("DEBUG : Login validation = required blank");
            forwardLoginError(request, response, userDAO, name, REQUIRED_MESSAGE);
            return;
        }

        if (isPasswordlessCommonLogin) {
            System.out.println("DEBUG : Login mode = common user");
        }

        UserInfo loginUserInfo = isPasswordlessCommonLogin
                ? new UserInfo(name, "", name, "", UserDAO.WORKER_AUTHORITY, "")
                : userDAO.findLoginUser(name, pass);

        // 認証失敗時は候補ﾘｽﾄと入力済みﾕｰｻﾞｰを戻し、ﾛｸﾞｲﾝ画面を再表示する。
        if (loginUserInfo == null) {
            System.out.println("DEBUG : Login result = failed");
            forwardLoginError(request, response, userDAO, name,
                    "\uff9b\uff78\uff9e\uff72\uff9d\u60c5\u5831\u3092\u78ba\u8a8d\u3057\u3066\u304f\u3060\u3055\u3044\u3002");
            return;
        }

        System.out.println("DEBUG : Login result = success");

        // 以降の画面ではsession上のloginUserを参照して表示・権限制御を行う。
        String authority = isPasswordlessCommonLogin ? UserDAO.WORKER_AUTHORITY : loginUserInfo.getAuthority();
        User user = new User(loginUserInfo.getName(), loginUserInfo.getPin(), authority);

        HttpSession session = request.getSession();
        session.setAttribute("loginUser", user);

        // 既存仕様に合わせ、ﾛｸﾞｲﾝ成功後は読取履歴一覧を初期表示する。
        List<Qrcodoscanlog> list = dao.findAll();
        request.setAttribute("list", list);

        RequestDispatcher rd =
                request.getRequestDispatcher("/WEB-INF/view/qrcodoscanresultlist.jsp");
        rd.forward(request, response);
    }

    /**
     * 画面入力値を認証前に正規化する。
     */
    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        // 全角スペースを半角スペースへ変換し、前後スペースと連続空白を整理する。
        return value.replace('\u3000', ' ').trim().replaceAll("[ \\t\\r\\n]+", " ");
    }

    private void forwardLoginError(HttpServletRequest request, HttpServletResponse response,
            UserDAO userDAO, String userid, String message)
            throws ServletException, IOException {
        request.setAttribute("err", message);
        request.setAttribute("userid", userid);
        request.setAttribute("userinfolist", userDAO.findLoginCandidates());

        RequestDispatcher rd = request.getRequestDispatcher("/index.jsp");
        rd.forward(request, response);
    }
}
