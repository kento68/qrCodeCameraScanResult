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

/*
 * 読み取り履歴一覧画面用Servlet。
 * 一覧表示、検索、単件削除、単件CSV出力、選択削除、選択CSV出力を扱う。
 * DB処理はQrcodoscanlogDAOへ委譲し、Servletではrequest/responseと画面遷移を管理する。
 */
@WebServlet("/Qrcodoscanloglist")
public class Qrcodoscanloglist extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int DEFAULT_PAGE = 1;
    private QrcodoscanlogDAO dao = new QrcodoscanlogDAO();

    /*
     * GETは一覧表示、検索、単件削除、単件CSV出力を扱う。
     * JSPの検索フォームと操作リンクから渡されるaction/id/searchKeywordを確認して処理を分岐する。
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // 日本語の検索条件やメッセージが文字化けしないよう、parameter取得前にUTF-8を設定する
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        String action = request.getParameter("action");
        String id = request.getParameter("id");
        String searchKeyword = FormValueNormalizer.normalize(request.getParameter("searchKeyword"));
        int pageSize = normalizePageSize(request.getParameter("pageSize"));
        int page = normalizePage(request.getParameter("page"));
        System.out.println("DEBUG : Qrcodoscanloglist doGet action = " + action);
        System.out.println("DEBUG : Qrcodoscanloglist doGet id = " + id);
        System.out.println("DEBUG : Qrcodoscanloglist doGet searchKeyword = " + searchKeyword);
        System.out.println("DEBUG : Qrcodoscanloglist doGet pageSize = " + pageSize);
        System.out.println("DEBUG : Qrcodoscanloglist doGet page = " + page);

        if ("delete".equals(action)) {
            System.out.println("DEBUG : Qrcodoscanloglist doGet mode = delete");

            // 一覧の削除リンクから渡されたIDを数値化し、対象の読み取り履歴を1件削除する
            if (id != null && !id.isEmpty()) {
                try {
                    dao.deleteOne(Integer.parseInt(id));
                    request.setAttribute("msg", "1件削除しました。");
                } catch (NumberFormatException e) {
                    request.setAttribute("err", "削除対象のIDが不正です。");
                }
            }
        } else if ("download".equals(action)) {
            System.out.println("DEBUG : Qrcodoscanloglist doGet mode = download");

            // CSV作成処理はDAOへ集約し、Servletは対象IDと画面メッセージだけを扱う
            if (id != null && !id.isEmpty()) {
                try {
                    dao.downloadOne(Integer.parseInt(id));
                    request.setAttribute("msg", "1件ダウンロードしました。");
                } catch (NumberFormatException e) {
                    request.setAttribute("err", "CSV出力対象のIDが不正です。");
                }
            }
        }

        // 検索条件と表示件数に応じて、DB側で必要なページ分だけ取得する。
        // 全件をJSPへ渡すと削除・CSV出力後も画面が重くなるため、LIMIT/OFFSETを使用する。
        int totalCount = searchKeyword.isEmpty()
                ? dao.countAll()
                : dao.countSearch(searchKeyword);
        page = normalizePageRange(page, totalCount, pageSize);

        List<Qrcodoscanlog> list = searchKeyword.isEmpty()
                ? dao.findPage(toOffset(page, pageSize), pageSize)
                : dao.searchPage(searchKeyword, toOffset(page, pageSize), pageSize);

        request.setAttribute("searchKeyword", searchKeyword);
        request.setAttribute("pageSize", pageSize);
        request.setAttribute("page", page);
        request.setAttribute("totalCount", totalCount);
        request.setAttribute("totalPages", calculateTotalPages(totalCount, pageSize));
        showList(request, response, list);
    }

    /*
     * POSTは選択削除と選択CSV出力を扱う。
     * selectedIdsは一覧JSPのチェックボックスから送信される読み取り履歴ID。
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // POSTされた日本語メッセージや検索条件が文字化けしないようUTF-8を設定する
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        String action = request.getParameter("action");
        String[] selectedIds = request.getParameterValues("selectedIds");
        System.out.println("DEBUG : Qrcodoscanloglist doPost action = " + action);
        System.out.println("DEBUG : Qrcodoscanloglist doPost selected count = " + getSelectedCount(selectedIds));

        try {
            if ("deleteSelected".equals(action)) {
                System.out.println("DEBUG : Qrcodoscanloglist mode = deleteSelected");
                deleteSelectedLogs(selectedIds);
                request.setAttribute("msg", getSelectedCount(selectedIds) + "件削除しました。");

            } else if ("downloadSelected".equals(action)) {
                System.out.println("DEBUG : Qrcodoscanloglist mode = downloadSelected");

                // 未選択のままCSV出力されるとDAO側で対象なしになるため、Servlet側でも確認する
                if (selectedIds == null || selectedIds.length == 0) {
                    System.out.println("DEBUG : Qrcodoscanloglist validation = selected blank");
                    request.setAttribute("err", "CSV出力する項目を選択してください。");
                } else if (dao.downloadSelected(selectedIds)) {
                    request.setAttribute("msg", selectedIds.length + "件ダウンロードしました。");
                } else {
                    request.setAttribute("err", "CSV出力中にエラーが発生しました。");
                }
            }

            // POST後も検索条件・ページ番号・表示件数を維持し、全件表示に戻さない。
            doGet(request, response);

        } catch (Exception e) {
            e.printStackTrace();
            request.setAttribute("err", "処理中にエラーが発生しました。");
            doGet(request, response);
        }
    }

    // 一覧表示のforwardを共通化し、JSP指定が処理ごとに散らばらないようにする
    private void showList(HttpServletRequest request, HttpServletResponse response, List<Qrcodoscanlog> list)
            throws ServletException, IOException {

        request.setAttribute("list", list);

        RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/qrcodoscanloglist.jsp");
        rd.forward(request, response);
    }

    // 複数削除は選択IDごとに数値変換してからDAOへ渡す。不正IDはスキップし、他の選択行の処理を続行する。
    private void deleteSelectedLogs(String[] selectedIds) {
        if (selectedIds == null) {
            return;
        }

        for (String idStr : selectedIds) {
            try {
                dao.deleteOne(Integer.parseInt(idStr));
            } catch (NumberFormatException e) {
                System.err.println("ERROR : ID変換エラー = " + idStr);
            }
        }
    }

    // メッセージ表示用に、未選択時も0件として扱う
    private int getSelectedCount(String[] selectedIds) {
        return selectedIds == null ? 0 : selectedIds.length;
    }

    /*
     * 表示件数を25/50/100のみに制限する。
     * 想定外の値や未指定の場合は、初期表示仕様に合わせて25件へ戻す。
     */
    private int normalizePageSize(String value) {
        try {
            int pageSize = Integer.parseInt(FormValueNormalizer.normalize(value));
            if (pageSize == 25 || pageSize == 50 || pageSize == 100) {
                return pageSize;
            }
        } catch (NumberFormatException e) {
            System.out.println("DEBUG : Qrcodoscanloglist pageSize = default");
        }

        return DEFAULT_PAGE_SIZE;
    }

    /*
     * ページ番号を正の整数として取得する。
     * 未指定・不正値は初期ページの1へ戻す。
     */
    private int normalizePage(String value) {
        try {
            int page = Integer.parseInt(FormValueNormalizer.normalize(value));
            if (page > 0) {
                return page;
            }
        } catch (NumberFormatException e) {
            System.out.println("DEBUG : Qrcodoscanloglist page = default");
        }

        return DEFAULT_PAGE;
    }

    // 総件数と表示件数から総ページ数を計算する。0件時も画面表示上は1ページとして扱う。
    private int calculateTotalPages(int totalCount, int pageSize) {
        if (totalCount <= 0) {
            return 1;
        }

        return (int) Math.ceil((double) totalCount / pageSize);
    }

    // 削除後などに現在ページが最終ページを超えた場合、存在する最終ページへ補正する。
    private int normalizePageRange(int page, int totalCount, int pageSize) {
        int totalPages = calculateTotalPages(totalCount, pageSize);

        if (page > totalPages) {
            return totalPages;
        }

        return page;
    }

    // SQLのOFFSET値を計算する。pageは1始まり、offsetは0始まりで扱う。
    private int toOffset(int page, int pageSize) {
        return (page - 1) * pageSize;
    }
}
