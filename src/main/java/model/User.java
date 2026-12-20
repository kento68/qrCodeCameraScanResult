package model;

import java.io.Serializable;

/**
 * ﾛｸﾞｲﾝ済みﾕｰｻﾞｰ情報をsessionへ保持するためのModel。
 */
public class User implements Serializable {
    private static final long serialVersionUID = 1L;

    // 画面表示用の名前。通常ﾛｸﾞｲﾝではuser_master.users.nameを設定する。
    private String name;

    // 認証時に使用したPIN。共通ﾕｰｻﾞｰの場合は空文字を設定する。
    private String pass;

    // 権限。管理者、承認者、作業者などを想定する。
    private String authority;

    public User() {
    }

    public User(String name, String pass) {
        this(name, pass, "");
    }

    public User(String name, String pass, String authority) {
        this.name = name;
        this.pass = pass;
        this.authority = authority;
    }

    public String getName() {
        return name;
    }

    public String getPass() {
        return pass;
    }

    public String getAuthority() {
        return authority;
    }

    public void setAuthority(String authority) {
        this.authority = authority;
    }

    // 以前のrole呼び出しと互換性を残すため、authorityを返す。
    public String getRole() {
        return authority;
    }

    // 以前のrole呼び出しと互換性を残すため、authorityへ設定する。
    public void setRole(String role) {
        this.authority = role;
    }

    /**
     * 管理者権限かどうかを判定する。
     */
    public boolean isAdmin() {
        return "\u7ba1\u7406\u8005".equals(authority);
    }
}
