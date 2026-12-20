package filter;

import java.io.IOException;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.annotation.WebFilter;

/**
 * ------------------------------------------------------------
 * 処理概要：Webアプリ全体の文字コードをUTF-8に統一するFilter
 * 目的　　：JSP / Servlet / form入力値 / 検索条件で文字化けが発生することを防止する
 * 注意点　：Tomcat9環境のため、Servlet APIはjavax.servlet.*を使用する
 * ------------------------------------------------------------
 */
@WebFilter("/*")
public class CharacterEncodingFilter implements Filter {

    /** 画面表示、form送信、検索条件で共通使用する文字コード */
    private static final String UTF_8 = "UTF-8";

    /**
     * ------------------------------------------------------------
     * 処理概要：Servlet / JSPへ処理が渡る前に文字コードを設定する
     * 目的　　：request.getParameter() 実行前にUTF-8を確定し、日本語入力の文字化けを防止する
     * 注意点　：contentTypeはJSPやServlet既存処理に任せ、既存のCSS/JS配信仕様を変更しない
     * ------------------------------------------------------------
     */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        // 既に文字コードが設定されている場合は既存指定を優先し、未設定時のみUTF-8を適用する
        if (request.getCharacterEncoding() == null) {
            request.setCharacterEncoding(UTF_8);
        }

        // JSP / Servletのレスポンス文字コードをUTF-8に統一し、画面表示の文字化けを防止する
        response.setCharacterEncoding(UTF_8);

        chain.doFilter(request, response);
    }
}
