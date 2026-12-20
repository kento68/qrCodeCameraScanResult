package servlet;

import java.io.IOException;
import java.util.List;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.QrcodoscanlogDAO;
import model.Qrcodoscanlog;
import util.FormValueNormalizer;


@WebServlet("/Qrcodoscanresultlist")
public class Qrcodoscanresultlist extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String REQUIRED_MESSAGE = "未記入の項目があります。必須項目を確認してください。";
    private QrcodoscanlogDAO dao = new QrcodoscanlogDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // 結果一覧画面では品番・作業項目など日本語を含む条件を扱うため、文字コードをUTF-8に統一する
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        // 検索フォームから渡された条件を前後スペース除去・全角スペース変換して表記ゆれを抑える
        String action = normalize(request.getParameter("action"));
        String partnumber = normalize(request.getParameter("partnumber"));
        String workitem = normalize(request.getParameter("workitem"));

        System.out.println("DEBUG : Qrcodoscanresultlist doGet action = " + action);
        System.out.println("DEBUG : Qrcodoscanresultlist partnumber = " + partnumber);
        System.out.println("DEBUG : Qrcodoscanresultlist workitem = " + workitem);


        // 検索条件の有無を明確にし、品番または作業項目が選択された時だけ検索・集計対象を絞り込む
        boolean hasPartnumber = partnumber != null && !partnumber.isEmpty();
        boolean hasWorkitem = workitem != null && !workitem.isEmpty();
        boolean isSearchCondition = "searchCondition".equals(action);

        List<Qrcodoscanlog> list;
        if (isSearchCondition && !hasPartnumber && !hasWorkitem) {
            // 画面側JavaScriptを通らない直接アクセスでも、未選択検索は全件へ戻して共通メッセージを表示する。
            System.out.println("DEBUG : Qrcodoscanresultlist validation = required blank");
            request.setAttribute("err", REQUIRED_MESSAGE);
            list = dao.findAll();
        } else if (isSearchCondition) {
            // 品番・作業項目の選択条件をDAOへ渡し、選択された条件だけで検索する。
            System.out.println("DEBUG : Qrcodoscanresultlist searchByPartnumberAndWorkitem = execute");
            list = dao.searchByPartnumberAndWorkitem(partnumber, workitem);
        } else {
            // 初期表示・リセット時は検索条件を適用せず全件を表示する。
            System.out.println("DEBUG : Qrcodoscanresultlist action blank = findAll");
            list = dao.findAll();
        }

        request.setAttribute("action", action);
        request.setAttribute("partnumber", partnumber);
        request.setAttribute("workitem", workitem);
        showList(request, response, list);
    }

    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
    	request.setCharacterEncoding("UTF-8");
	    response.setCharacterEncoding("UTF-8");

        String transition = request.getParameter("transition");
        String action = request.getParameter("action");
        String[] selectedIds = request.getParameterValues("selectedIds");

        System.out.println("DEBUG : Qrcodoscanresultlist doPost transition = " + transition);
        System.out.println("DEBUG : Qrcodoscanresultlist doPost action = " + action);
        System.out.println("DEBUG : Qrcodoscanresultlist doPost selectedIds = " +
                (selectedIds == null ? 0 : selectedIds.length));

            // POST後は既存仕様どおり一覧全件を再表示する。
            List<Qrcodoscanlog> list = dao.findAll();
            request.setAttribute("list", list);

            RequestDispatcher rd =
                request.getRequestDispatcher("/WEB-INF/view/qrcodoscanresultlist.jsp");
            rd.forward(request, response);
    }
    // 一覧表示のforwardを共通化し、JSP指定が処理ごとに散らばらないようにする。
    private void showList(HttpServletRequest request, HttpServletResponse response, List<Qrcodoscanlog> list)
            throws ServletException, IOException {

        request.setAttribute("list", list);

        RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/qrcodoscanresultlist.jsp");
        rd.forward(request, response);
    }

    
    private String normalize(String value) {
        // 検索条件もform入力値と同じルールで正規化し、全角英数字・全角スペース・表記ゆれを防止する。
        return FormValueNormalizer.normalize(value);
    }
}
