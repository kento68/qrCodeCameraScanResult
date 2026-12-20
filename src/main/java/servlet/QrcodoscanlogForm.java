package servlet;

import java.io.IOException;
import java.sql.Date;
import java.sql.Time;
import java.util.List;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import dao.QrcodoscanlogDAO;
import model.Qrcodoscanlog;
import model.User;
import util.FormValueNormalizer;

/*
 * 読取り記録編集画面用Servlet。
 * 一覧から選択された読取り記録の表示と更新処理を担当する。
 */
@WebServlet("/QrcodoscanlogForm")
public class QrcodoscanlogForm extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String REQUIRED_ERROR_MESSAGE = "未記入の項目があります。必須項目を確認してください。";

    private QrcodoscanlogDAO dao = new QrcodoscanlogDAO();

    /*
     * 読取り記録編集画面を表示する。
     * action=update の場合は、対象IDの読取り記録を取得して編集画面へ渡す。
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // JSP/Servlet間で日本語項目が文字化けしないよう、リクエスト・レスポンスをUTF-8に統一する
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        String action = request.getParameter("action");
        String id = request.getParameter("id");
        System.out.println("DEBUG : QrcodoscanlogForm doGet action = " + action);
        System.out.println("DEBUG : QrcodoscanlogForm doGet id = " + id);

        if ("update".equals(action) && id != null && !id.isEmpty()) {
            try {
                // 一覧画面から渡されたIDを数値化し、対象の読み取り履歴をDBから1件取得する
                Qrcodoscanlog qrcodoscanlog = dao.findOne(Integer.parseInt(id));
                request.setAttribute("qrcodoscanlog", qrcodoscanlog);
                request.setAttribute("msg", "項目を編集してください。");
            } catch (NumberFormatException e) {
                System.out.println("DEBUG : QrcodoscanlogForm validation = id format error");
                request.setAttribute("err", "編集対象のIDが不正です。");
            }
        }

        setCommonAttributes(request);
        forwardForm(request, response);
    }

    /*
     * 読取り記録更新処理。
     * JSPから受け取ったform入力値を正規化し、DB更新前に必須・形式チェックを行う。
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // 更新登録では日本語名・部署名を扱うため、文字コードを先に固定してからparameterを取得する
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        // ------------------------------------------------------------
        // 処理概要：form入力値をDB更新前に正規化する
        // 目的　　：全角英数字、全角スペース、前後スペース、不正文字による登録エラーを防止する
        // 注意点　：JavaScript側の入力チェックを通過していても、Servlet側で必ず再チェックする
        // ------------------------------------------------------------
        String id = FormValueNormalizer.normalize(request.getParameter("id"));
        String recorddate = FormValueNormalizer.normalize(request.getParameter("recorddate"));
        String recordtime = FormValueNormalizer.normalize(request.getParameter("recordtime"));
        String department = FormValueNormalizer.normalize(request.getParameter("department"));
        String name = FormValueNormalizer.normalize(request.getParameter("name"));
        String qrcodo = FormValueNormalizer.normalize(request.getParameter("qrcodo"));
        String partnumber = FormValueNormalizer.normalize(request.getParameter("partnumber"));
        String quantity = FormValueNormalizer.normalize(request.getParameter("quantity"));
        String inventorymanagementclassification = FormValueNormalizer.normalize(request.getParameter("inventorymanagementclassification"));
        String identificationnumber = FormValueNormalizer.normalize(request.getParameter("identificationnumber"));
        String workitem = FormValueNormalizer.normalize(request.getParameter("workitem"));
        String workstatus = FormValueNormalizer.normalize(request.getParameter("workstatus"));
        System.out.println("DEBUG : QrcodoscanlogForm doPost id = " + id);

        // 必須項目の未入力は、dailyMoldingWorkと同じ確認メッセージで統一する。
        if (id.equals("")
                || recorddate.equals("")
                || recordtime.equals("")
                || department.equals("")
                || name.equals("")
                || qrcodo.equals("")
                || partnumber.equals("")
                || quantity.equals("")
                || inventorymanagementclassification.equals("")
                || identificationnumber.equals("")
                || workitem.equals("")
                || workstatus.equals("")) {
            System.out.println("DEBUG : QrcodoscanlogForm validation = required blank");
            forwardFormWithError(request, response, REQUIRED_ERROR_MESSAGE);
            return;
        }

        try {
            // DBのDATE/TIME/INT型へ渡す前に、画面入力文字列をJavaの型へ変換する
            // 形式不正の場合はIllegalArgumentExceptionで捕捉し、DB更新を止める
            Date sqlDate = Date.valueOf(recorddate.replace("/", "-"));
            Time sqlTime = Time.valueOf(toSqlTimeText(recordtime));
            int quantityValue = Integer.parseInt(quantity);
            int logId = Integer.parseInt(id);

            System.out.println("DEBUG : QrcodoscanlogForm save mode = update");
            // qrlogsテーブルの該当IDを更新する。SQL実行はDAOに集約し、Servletでは画面値の整形と判定だけを行う
            boolean success = dao.updateOne(new Qrcodoscanlog(
                    logId,
                    sqlDate,
                    sqlTime,
                    department,
                    name,
                    qrcodo,
                    partnumber,
                    quantityValue,
                    inventorymanagementclassification,
                    identificationnumber,
                    workitem,
                    workstatus
            ));

            request.setAttribute("msg", success ? "1件更新しました。" : "更新に失敗しました。");

        } catch (IllegalArgumentException e) {
            System.out.println("DEBUG : QrcodoscanlogForm validation = date time number format error");
            request.setAttribute("err", "日付、時刻、数量の形式を確認してください。");
        }

		// 更新後は一覧へ戻すため、最新のqrlogs一覧を再取得してrequestへ設定する
		request.setAttribute("list", dao.findAll());

		RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/qrcodoscanloglist.jsp");
		rd.forward(request, response);
    }

    // 画面再表示に必要な一覧データとログインユーザーをrequestへ設定する。
    private void setCommonAttributes(HttpServletRequest request) {
        List<Qrcodoscanlog> list = dao.findAll();
        request.setAttribute("list", list);

        HttpSession session = request.getSession();
        // セッションにはLogin Servletでmodel.Userを保存しているため、同じ型で取得する
        User loginUser = (User) session.getAttribute("loginUser");
        request.setAttribute("loginUser", loginUser);
    }

    // 読取り記録編集画面へforwardする共通処理。
    private void forwardForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/qrcodoscanlogform.jsp");
        rd.forward(request, response);
    }

    // 入力エラー時は共通メッセージを設定して編集画面へ戻す。
    private void forwardFormWithError(HttpServletRequest request, HttpServletResponse response, String errorMessage)
            throws ServletException, IOException {

        request.setAttribute("err", errorMessage);
        setCommonAttributes(request);
        forwardForm(request, response);
    }

    // HTML time入力が HH:mm の場合でも、java.sql.Timeで扱える HH:mm:ss へ補完する。
    private String toSqlTimeText(String recordtime) {
        if (recordtime != null && recordtime.matches("^\\d{2}:\\d{2}$")) {
            return recordtime + ":00";
        }

        return recordtime;
    }
}
