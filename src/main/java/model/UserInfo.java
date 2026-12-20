package model;

/*
 * ユーザーマスタの1行分を表すModel。
 * user_master.users テーブルの各カラムと、ユーザー登録画面・一覧画面の表示項目に対応する。
 */
public class UserInfo {

    private int id;              // DBカラム：id
    private String userid;       // DBカラム：userid、画面項目：ユーザーID
    private String department;   // DBカラム：department、画面項目：部署
    private String name;         // DBカラム：name、画面項目：名前
    private String pin;          // DBカラム：pin、画面項目：PIN
    private String authority;    // DBカラム：authority、画面項目：権限
    private String condition;    // DBカラム：condition、画面項目：状態

    public UserInfo() {
    }

    public UserInfo(String userid, String department, String name, String pin, String authority, String condition) {
        this.userid = userid;
        this.department = department;
        this.name = name;
        this.pin = pin;
        this.authority = authority;
        this.condition = condition;
    }

    public UserInfo(int id, String userid, String department, String name, String pin, String authority, String condition) {
        this(userid, department, name, pin, authority, condition);
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getUserid() {
        return userid;
    }

    public void setUserid(String userid) {
        this.userid = userid;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPin() {
        return pin;
    }

    public void setPin(String pin) {
        this.pin = pin;
    }

    public String getAuthority() {
        return authority;
    }

    public void setAuthority(String authority) {
        this.authority = authority;
    }

    public String getCondition() {
        return condition;
    }

    public void setCondition(String condition) {
        this.condition = condition;
    }
}
