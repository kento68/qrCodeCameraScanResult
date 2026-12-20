package servlet;

import java.io.IOException;
import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.QrcodoscanlogDAO;
import model.IntervalChartData;
import model.Qrcodoscanlog;
import service.IntervalChartAnalyzer;
import util.FormValueNormalizer;

/**
 * 間隔管理図専用画面を表示するServlet。
 *
 * 品番、担当者、記録日、作業項目、標準時間を受け取り、
 * qrlogsテーブルの検索結果をExcelと同じMAD方式で分析してJSPへ渡す。
 */
@WebServlet("/Qrcodoscanchart")
public class Qrcodoscanchart extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String DEFAULT_STANDARD_MINUTES = "30";
    private static final String REQUIRED_PARTNUMBER_MESSAGE = "品番を選択してください。";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html; charset=UTF-8");

        // DAOはConnection等をフィールド保持するため、リクエスト単位で生成して同時アクセスの競合を防止する。
        QrcodoscanlogDAO dao = new QrcodoscanlogDAO();
        String action = FormValueNormalizer.normalize(request.getParameter("action"));
        List<String> partnumberOptions = dao.findPartnumberOptions();
        String partnumber = resolveSelectedOption(
                request.getParameter("partnumber"), partnumberOptions, false);

        // 1段階目：品番を起点に、その品番に実績がある担当者候補だけを取得する。
        List<String> nameOptions = dao.findNameOptionsByPartnumber(partnumber);
        String name = resolveSelectedOption(
                request.getParameter("name"), nameOptions, true);

        // 2段階目：品番と担当者を起点に、実績がある記録日・作業項目だけを取得する。
        // 担当者が「すべて」の場合は、選択品番全体から候補を取得する。
        List<String> recorddateOptions =
                dao.findRecorddateOptionsByPartnumberAndName(partnumber, name);
        List<String> workitemOptions =
                dao.findWorkitemOptionsByPartnumberAndName(partnumber, name);

        String workitem = resolveSelectedOption(
                request.getParameter("workitem"), workitemOptions, true);
        String recorddateText = resolveSelectedOption(
                request.getParameter("recorddate"), recorddateOptions, false);
        String standardMinutesText = FormValueNormalizer.normalize(request.getParameter("standardMinutes"));

        request.setAttribute("partnumberOptions", partnumberOptions);
        request.setAttribute("nameOptions", nameOptions);
        request.setAttribute("recorddateOptions", recorddateOptions);
        request.setAttribute("workitemOptions", workitemOptions);

        if (standardMinutesText.isEmpty()) {
            standardMinutesText = DEFAULT_STANDARD_MINUTES;
        }

        // 再表示時に検索条件を保持し、現場作業者が現在の分析条件を確認できるようにする。
        request.setAttribute("action", action);
        request.setAttribute("partnumber", partnumber);
        request.setAttribute("name", name);
        request.setAttribute("workitem", workitem);
        request.setAttribute("recorddate", recorddateText);
        request.setAttribute("standardMinutes", standardMinutesText);

        if (!"search".equals(action)) {
            forwardChartPage(request, response);
            return;
        }

        if (partnumber.isEmpty()) {
            request.setAttribute("err", REQUIRED_PARTNUMBER_MESSAGE);
            forwardChartPage(request, response);
            return;
        }

        Date recorddate;
        try {
            recorddate = parseRecorddate(recorddateText);
        } catch (DateTimeParseException e) {
            request.setAttribute("err", "記録日を正しい日付形式で指定してください。");
            forwardChartPage(request, response);
            return;
        }

        Double standardMinutes = parseStandardMinutes(standardMinutesText);
        if (standardMinutes == null) {
            request.setAttribute("err", "標準時間は0より大きく1440以下の数値で入力してください。");
            forwardChartPage(request, response);
            return;
        }

        List<Qrcodoscanlog> records = dao.findChartRecords(partnumber, name, recorddate, workitem);
        IntervalChartData chartData = new IntervalChartAnalyzer().analyze(records, standardMinutes);
        request.setAttribute("chartData", chartData);

        if (!chartData.isAnalyzable()) {
            request.setAttribute("err", chartData.getAnalysisMessage());
        }

        forwardChartPage(request, response);
    }

    /**
     * HTML date入力をjava.sql.Dateへ変換する。空欄は検索条件なしとしてnullを返す。
     */
    private Date parseRecorddate(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        return Date.valueOf(LocalDate.parse(value));
    }

    /**
     * 標準時間を分単位で検証する。指数表記や過度な小数桁は画面入力として受け付けない。
     */
    private Double parseStandardMinutes(String value) {
        if (value == null || !value.matches("^[0-9]{1,4}(\\.[0-9]{1,2})?$")) {
            return null;
        }

        try {
            double minutes = Double.parseDouble(value);
            if (!Double.isFinite(minutes) || minutes <= 0.0d || minutes > 1440.0d) {
                return null;
            }
            return minutes;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * selectから送信された値をDBの実在候補へ戻し、全角空白等の表記差を吸収する。
     */
    private String resolveSelectedOption(String submittedValue, List<String> options, boolean allowJapaneseText) {
        String normalized = allowJapaneseText
                ? FormValueNormalizer.normalizeJapaneseText(submittedValue)
                : FormValueNormalizer.normalize(submittedValue);

        if (normalized.isEmpty()) {
            return "";
        }

        for (String option : options) {
            String normalizedOption = allowJapaneseText
                    ? FormValueNormalizer.normalizeJapaneseText(option)
                    : FormValueNormalizer.normalize(option);
            if (normalized.equals(normalizedOption)) {
                // DB検索では候補の実値を使用し、カタカナ表記などを勝手に変更しない。
                return option;
            }
        }

        // 候補外の改ざん値は検索条件へ使用せず、画面上も未選択へ戻す。
        return "";
    }

    /**
     * グラフ画面へのforwardを共通化する。
     */
    private void forwardChartPage(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        RequestDispatcher dispatcher = request.getRequestDispatcher("/WEB-INF/view/qrcodoscanchart.jsp");
        dispatcher.forward(request, response);
    }
}
