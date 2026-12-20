package dao;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

import model.Qrcodoscanlog;

/*
 * 読取り記録のDAO。
 * qrlogsテーブルに対する一覧取得、検索、更新、削除、CSV出力を担当する。
 */
public class QrcodoscanlogDAO {
    private Connection db;
    private PreparedStatement ps;
    private ResultSet rs;

    // Tomcat9のJNDI DataSourceを取得する。接続名はcontext.xmlの jdbc/jsp と対応する。
    private void getConnection() throws NamingException, SQLException {
        Context context = new InitialContext();
        DataSource ds = (DataSource) context.lookup("java:comp/env/jdbc/jsp");
        this.db = ds.getConnection();
    }

    // DB関連リソースを必ず閉じ、接続リークを防止する。
    private void disconnect() {
        try {
            if (rs != null) { rs.close(); }
            if (ps != null) { ps.close(); }
            if (db != null) { db.close(); }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // 読取り記録を全件取得する。一覧画面は新しい記録から表示する。
    public List<Qrcodoscanlog> findAll() {
        List<Qrcodoscanlog> qrcodoscanlogList = new ArrayList<>();

        try {
            this.getConnection();
            ps = db.prepareStatement("SELECT * FROM qrlogs ORDER BY id DESC");
            rs = ps.executeQuery();

            while (rs.next()) {
                qrcodoscanlogList.add(toQrcodoscanlog(rs));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return qrcodoscanlogList;
    }

    // ID指定で読取り記録を1件取得する。更新画面表示で使用する。
    public Qrcodoscanlog findOne(int id) {
        Qrcodoscanlog qrcodoscanlog = null;

        try {
            this.getConnection();
            ps = db.prepareStatement("SELECT * FROM qrlogs WHERE id=?");
            ps.setInt(1, id);
            rs = ps.executeQuery();

            if (rs.next()) {
                qrcodoscanlog = toQrcodoscanlog(rs);
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return qrcodoscanlog;
    }

    // 複数カラムに対して部分一致LIKE検索を行う。
    public List<Qrcodoscanlog> searchOne(String search) {
        List<Qrcodoscanlog> qrcodoscanlogList = new ArrayList<>();

        try {
            this.getConnection();
            ps = db.prepareStatement(
                    "SELECT * FROM qrlogs "
                            + "WHERE recorddate LIKE ? OR recordtime LIKE ? OR department LIKE ? OR name LIKE ? "
                            + "OR qrcodo LIKE ? OR partnumber LIKE ? OR quantity LIKE ? "
                            + "OR inventorymanagementclassification LIKE ? OR identificationnumber LIKE ? OR workitem LIKE ? "
                            + "OR workstatus LIKE ? "
                            + "ORDER BY id DESC"
            );

            String searchPattern = "%" + search + "%";
            for (int i = 1; i <= 11; i++) {
                ps.setString(i, searchPattern);
            }

            rs = ps.executeQuery();
            while (rs.next()) {
                qrcodoscanlogList.add(toQrcodoscanlog(rs));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return qrcodoscanlogList;
    }

    /*
     * 読取り記録を指定件数だけ取得する。
     *
     * qrcodoscanresultlistの初期表示・ページ移動で使用する。
     * 全件をJSPへ渡すと画面描画が重くなるため、DB側でLIMIT/OFFSETを指定して必要な行だけ取得する。
     */
    public List<Qrcodoscanlog> findPage(int offset, int limit) {
        List<Qrcodoscanlog> qrcodoscanlogList = new ArrayList<>();

        try {
            this.getConnection();
            ps = db.prepareStatement("SELECT * FROM qrlogs ORDER BY id DESC LIMIT ? OFFSET ?");
            ps.setInt(1, limit);
            ps.setInt(2, offset);
            rs = ps.executeQuery();

            while (rs.next()) {
                qrcodoscanlogList.add(toQrcodoscanlog(rs));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return qrcodoscanlogList;
    }

    /*
     * 読取り記録の全件数を取得する。
     *
     * ページ数表示「1 / nページ（全n件）」の計算に使用する。
     */
    public int countAll() {
        try {
            this.getConnection();
            ps = db.prepareStatement("SELECT COUNT(*) FROM qrlogs");
            rs = ps.executeQuery();

            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return 0;
    }

    /*
     * 複数カラムLIKE検索の総件数を取得する。
     *
     * Qrcodoscanloglistの検索中ページングで「全n件」「nページ」を正しく表示するために使用する。
     */
    public int countSearch(String search) {
        try {
            this.getConnection();
            ps = db.prepareStatement(
                    "SELECT COUNT(*) FROM qrlogs "
                            + "WHERE recorddate LIKE ? OR recordtime LIKE ? OR department LIKE ? OR name LIKE ? "
                            + "OR qrcodo LIKE ? OR partnumber LIKE ? OR quantity LIKE ? "
                            + "OR inventorymanagementclassification LIKE ? OR identificationnumber LIKE ? OR workitem LIKE ? "
                            + "OR workstatus LIKE ?"
            );

            String searchPattern = "%" + search + "%";
            for (int i = 1; i <= 11; i++) {
                ps.setString(i, searchPattern);
            }

            rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return 0;
    }

    /*
     * 複数カラムLIKE検索の結果を指定ページ分だけ取得する。
     *
     * 検索時も表示件数・ページ番号を維持し、全件をJSPへ渡して画面が重くなることを防止する。
     */
    public List<Qrcodoscanlog> searchPage(String search, int offset, int limit) {
        List<Qrcodoscanlog> qrcodoscanlogList = new ArrayList<>();

        try {
            this.getConnection();
            ps = db.prepareStatement(
                    "SELECT * FROM qrlogs "
                            + "WHERE recorddate LIKE ? OR recordtime LIKE ? OR department LIKE ? OR name LIKE ? "
                            + "OR qrcodo LIKE ? OR partnumber LIKE ? OR quantity LIKE ? "
                            + "OR inventorymanagementclassification LIKE ? OR identificationnumber LIKE ? OR workitem LIKE ? "
                            + "OR workstatus LIKE ? "
                            + "ORDER BY id DESC LIMIT ? OFFSET ?"
            );

            String searchPattern = "%" + search + "%";
            for (int i = 1; i <= 11; i++) {
                ps.setString(i, searchPattern);
            }
            ps.setInt(12, limit);
            ps.setInt(13, offset);

            rs = ps.executeQuery();
            while (rs.next()) {
                qrcodoscanlogList.add(toQrcodoscanlog(rs));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return qrcodoscanlogList;
    }

    /*
     * 品番・作業項目を指定して読取り記録を検索する。
     *
     * qrcodoscanresultlist.jspの検索フォームはプルダウン選択のため、LIKEではなく完全一致で検索する。
     * 品番または作業項目のどちらか一方だけが選択された場合も検索できるよう、入力ありの条件だけWHEREへ追加する。
     */
    public List<Qrcodoscanlog> searchByPartnumberAndWorkitem(String partnumber, String workitem) {
        List<Qrcodoscanlog> qrcodoscanlogList = new ArrayList<>();

        boolean hasPartnumber = partnumber != null && !partnumber.isEmpty();
        boolean hasWorkitem = workitem != null && !workitem.isEmpty();

        if (!hasPartnumber && !hasWorkitem) {
            return findAll();
        }

        try {
            this.getConnection();

            StringBuilder sql = new StringBuilder("SELECT * FROM qrlogs WHERE 1 = 1");
            if (hasPartnumber) {
                // 品番プルダウンで選択された値とDBのpartnumberを完全一致させる。
                sql.append(" AND partnumber = ?");
            }
            if (hasWorkitem) {
                // 作業項目プルダウンで選択された値とDBのworkitemを完全一致させる。
                sql.append(" AND workitem = ?");
            }
            sql.append(" ORDER BY id DESC");

            ps = db.prepareStatement(sql.toString());

            int index = 1;
            if (hasPartnumber) {
                ps.setString(index++, partnumber);
            }
            if (hasWorkitem) {
                ps.setString(index, workitem);
            }

            rs = ps.executeQuery();
            while (rs.next()) {
                qrcodoscanlogList.add(toQrcodoscanlog(rs));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return qrcodoscanlogList;
    }

    /*
     * 品番・作業項目を指定して、指定ページ分だけ読取り記録を検索する。
     *
     * 検索中でもページ移動できるよう、検索条件とLIMIT/OFFSETを同時にSQLへ渡す。
     */
    public List<Qrcodoscanlog> searchByPartnumberAndWorkitemPage(String partnumber, String workitem, int offset, int limit) {
        List<Qrcodoscanlog> qrcodoscanlogList = new ArrayList<>();

        boolean hasPartnumber = partnumber != null && !partnumber.isEmpty();
        boolean hasWorkitem = workitem != null && !workitem.isEmpty();

        if (!hasPartnumber && !hasWorkitem) {
            return findPage(offset, limit);
        }

        try {
            this.getConnection();

            StringBuilder sql = new StringBuilder("SELECT * FROM qrlogs WHERE 1 = 1");
            appendSearchCondition(sql, hasPartnumber, hasWorkitem);
            sql.append(" ORDER BY id DESC LIMIT ? OFFSET ?");

            ps = db.prepareStatement(sql.toString());
            int index = setSearchConditionParams(ps, partnumber, workitem, hasPartnumber, hasWorkitem);
            ps.setInt(index++, limit);
            ps.setInt(index, offset);

            rs = ps.executeQuery();
            while (rs.next()) {
                qrcodoscanlogList.add(toQrcodoscanlog(rs));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return qrcodoscanlogList;
    }

    /*
     * 品番・作業項目検索の総件数を取得する。
     *
     * 検索中のページ数表示と、検索条件を維持したページ移動に使用する。
     */
    public int countByPartnumberAndWorkitem(String partnumber, String workitem) {
        boolean hasPartnumber = partnumber != null && !partnumber.isEmpty();
        boolean hasWorkitem = workitem != null && !workitem.isEmpty();

        if (!hasPartnumber && !hasWorkitem) {
            return countAll();
        }

        try {
            this.getConnection();

            StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM qrlogs WHERE 1 = 1");
            appendSearchCondition(sql, hasPartnumber, hasWorkitem);

            ps = db.prepareStatement(sql.toString());
            setSearchConditionParams(ps, partnumber, workitem, hasPartnumber, hasWorkitem);
            rs = ps.executeQuery();

            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return 0;
    }

    /*
     * 品番プルダウン用に、空欄を除いた品番だけを重複なしで取得する。
     *
     * 一覧表示はページングするため、検索候補を現在ページの25件だけから作ると候補漏れが発生する。
     */
    public List<String> findPartnumberOptions() {
        List<String> partnumberList = new ArrayList<>();

        try {
            this.getConnection();
            ps = db.prepareStatement(
                    "SELECT DISTINCT partnumber FROM qrlogs "
                            + "WHERE partnumber IS NOT NULL AND TRIM(partnumber) <> '' "
                            + "ORDER BY partnumber ASC"
            );
            rs = ps.executeQuery();

            while (rs.next()) {
                partnumberList.add(rs.getString("partnumber"));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return partnumberList;
    }

    /**
     * 選択された品番に実績がある担当者だけを、グラフ検索の候補として取得する。
     *
     * @param partnumber 候補抽出の起点となる品番（完全一致）
     * @return 対象品番に存在する担当者の一覧
     */
    public List<String> findNameOptionsByPartnumber(String partnumber) {
        List<String> nameList = new ArrayList<>();

        if (partnumber == null || partnumber.isEmpty()) {
            return nameList;
        }

        try {
            this.getConnection();
            ps = db.prepareStatement(
                    "SELECT DISTINCT name FROM qrlogs "
                            + "WHERE partnumber = ? "
                            + "AND name IS NOT NULL AND TRIM(name) <> '' "
                            + "ORDER BY name ASC"
            );
            ps.setString(1, partnumber);
            rs = ps.executeQuery();

            while (rs.next()) {
                nameList.add(rs.getString("name"));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return nameList;
    }

    /**
     * 選択された品番・担当者に実績がある記録日だけを、グラフ検索の候補として取得する。
     * HTMLのselectへそのまま設定できるよう、日付はyyyy-MM-dd形式で返す。
     *
     * @param partnumber 候補抽出の起点となる品番（完全一致）
     * @param name 担当者名（空欄時は対象品番の全担当者）
     * @return 対象条件に存在する記録日の一覧
     */
    public List<String> findRecorddateOptionsByPartnumberAndName(String partnumber, String name) {
        List<String> recorddateList = new ArrayList<>();
        boolean hasName = name != null && !name.isEmpty();

        if (partnumber == null || partnumber.isEmpty()) {
            return recorddateList;
        }

        try {
            this.getConnection();
            StringBuilder sql = new StringBuilder(
                    "SELECT DISTINCT recorddate FROM qrlogs "
                            + "WHERE partnumber = ? AND recorddate IS NOT NULL");

            // 担当者が選択されている場合だけ、品番と担当者の組合せで候補を絞り込む。
            if (hasName) {
                sql.append(" AND name = ?");
            }
            sql.append(" ORDER BY recorddate DESC");

            ps = db.prepareStatement(sql.toString());
            ps.setString(1, partnumber);
            if (hasName) {
                ps.setString(2, name);
            }
            rs = ps.executeQuery();

            while (rs.next()) {
                java.sql.Date recorddate = rs.getDate("recorddate");
                if (recorddate != null) {
                    recorddateList.add(recorddate.toString());
                }
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return recorddateList;
    }

    /**
     * 選択された品番・担当者に実績がある作業項目だけを、グラフ検索の候補として取得する。
     *
     * @param partnumber 候補抽出の起点となる品番（完全一致）
     * @param name 担当者名（空欄時は対象品番の全担当者）
     * @return 対象条件に存在する作業項目の一覧
     */
    public List<String> findWorkitemOptionsByPartnumberAndName(String partnumber, String name) {
        List<String> workitemList = new ArrayList<>();
        boolean hasName = name != null && !name.isEmpty();

        if (partnumber == null || partnumber.isEmpty()) {
            return workitemList;
        }

        try {
            this.getConnection();
            StringBuilder sql = new StringBuilder(
                    "SELECT DISTINCT workitem FROM qrlogs "
                            + "WHERE partnumber = ? "
                            + "AND workitem IS NOT NULL AND TRIM(workitem) <> ''");

            // 担当者が選択されている場合だけ、品番と担当者の組合せで候補を絞り込む。
            if (hasName) {
                sql.append(" AND name = ?");
            }
            sql.append(" ORDER BY workitem ASC");

            ps = db.prepareStatement(sql.toString());
            ps.setString(1, partnumber);
            if (hasName) {
                ps.setString(2, name);
            }
            rs = ps.executeQuery();

            while (rs.next()) {
                workitemList.add(rs.getString("workitem"));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return workitemList;
    }

    /**
     * 間隔管理図の対象記録を、間隔計算に必要な時系列順で取得する。
     *
     * @param partnumber 品番（必須・完全一致）
     * @param name 担当者名（空欄時は条件なし・完全一致）
     * @param recorddate 記録日（null時は条件なし・完全一致）
     * @param workitem 作業項目（空欄時は条件なし・完全一致）
     * @return 記録日、記録時間、IDの昇順に並んだ読取履歴
     */
    public List<Qrcodoscanlog> findChartRecords(
            String partnumber, String name, java.sql.Date recorddate, String workitem) {

        List<Qrcodoscanlog> records = new ArrayList<>();
        boolean hasName = name != null && !name.isEmpty();
        boolean hasRecorddate = recorddate != null;
        boolean hasWorkitem = workitem != null && !workitem.isEmpty();

        if (partnumber == null || partnumber.isEmpty()) {
            return records;
        }

        try {
            this.getConnection();

            StringBuilder sql = new StringBuilder(
                    "SELECT * FROM qrlogs "
                            + "WHERE recorddate IS NOT NULL AND recordtime IS NOT NULL "
                            + "AND partnumber = ?");

            if (hasName) {
                sql.append(" AND name = ?");
            }
            if (hasRecorddate) {
                sql.append(" AND recorddate = ?");
            }
            if (hasWorkitem) {
                sql.append(" AND workitem = ?");
            }

            // 一覧画面のid降順は変更せず、グラフ専用SQLだけを時系列昇順にする。
            sql.append(" ORDER BY recorddate ASC, recordtime ASC, id ASC");

            ps = db.prepareStatement(sql.toString());
            int index = 1;
            ps.setString(index++, partnumber);

            if (hasName) {
                ps.setString(index++, name);
            }
            if (hasRecorddate) {
                ps.setDate(index++, recorddate);
            }
            if (hasWorkitem) {
                ps.setString(index, workitem);
            }

            rs = ps.executeQuery();
            while (rs.next()) {
                records.add(toQrcodoscanlog(rs));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return records;
    }

    // 品番・作業項目検索で共通使用するWHERE条件を追加する。
    private void appendSearchCondition(StringBuilder sql, boolean hasPartnumber, boolean hasWorkitem) {
        if (hasPartnumber) {
            sql.append(" AND partnumber = ?");
        }
        if (hasWorkitem) {
            sql.append(" AND workitem = ?");
        }
    }

    // 品番・作業項目検索で共通使用するPreparedStatementパラメータを設定する。
    private int setSearchConditionParams(PreparedStatement ps, String partnumber, String workitem,
            boolean hasPartnumber, boolean hasWorkitem) throws SQLException {

        int index = 1;
        if (hasPartnumber) {
            ps.setString(index++, partnumber);
        }
        if (hasWorkitem) {
            ps.setString(index++, workitem);
        }

        return index;
    }

    // ID指定で読取り記録を更新する。更新画面の各項目とDBカラムを対応させる。
    public boolean updateOne(Qrcodoscanlog qrcodoscanlog) {
        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "UPDATE qrlogs SET recorddate = ?, recordtime = ?, department = ?, "
                            + "name = ?, qrcodo = ?, partnumber = ?, quantity = ?, "
                            + "inventorymanagementclassification = ?, identificationnumber = ?, workitem = ?, "
                            + "workstatus = ? "
                            + "WHERE id = ?"
            );

            ps.setDate(1, qrcodoscanlog.getRecorddate());
            ps.setTime(2, qrcodoscanlog.getRecordtime());
            ps.setString(3, qrcodoscanlog.getDepartment());
            ps.setString(4, qrcodoscanlog.getName());
            ps.setString(5, qrcodoscanlog.getQrcodo());
            ps.setString(6, qrcodoscanlog.getPartnumber());
            ps.setInt(7, qrcodoscanlog.getQuantity());
            ps.setString(8, qrcodoscanlog.getInventorymanagementclassification());
            ps.setString(9, qrcodoscanlog.getIdentificationnumber());
            ps.setString(10, qrcodoscanlog.getWorkitem());
            ps.setString(11, qrcodoscanlog.getWorkstatus());
            ps.setInt(12, qrcodoscanlog.getId());

            return ps.executeUpdate() == 1;

        } catch (SQLException | NamingException e) {
            e.printStackTrace();
            return false;
        } finally {
            this.disconnect();
        }
    }

    // ID指定で読取り記録を1件削除する。一覧の単体削除と選択削除で使用する。
    public boolean deleteOne(int id) {
        try {
            this.getConnection();
            ps = db.prepareStatement("DELETE FROM qrlogs WHERE id=?");
            ps.setInt(1, id);

            return ps.executeUpdate() == 1;

        } catch (SQLException | NamingException e) {
            e.printStackTrace();
            return false;
        } finally {
            this.disconnect();
        }
    }

    // ID指定の1件だけをCSV出力する。列順は読取り記録一覧と合わせる。
    public Qrcodoscanlog downloadOne(int id) {
        Qrcodoscanlog qrcodoscanlog = null;

        try {
            this.getConnection();
            ps = db.prepareStatement("SELECT * FROM qrlogs WHERE id=?");
            ps.setInt(1, id);
            rs = ps.executeQuery();

            if (rs.next()) {
                qrcodoscanlog = toQrcodoscanlog(rs);

                String rawPartNumber = rs.getString("partnumber");
                String partNumber = extractPartNumber(rawPartNumber);
                String fileName = generateFileName(partNumber);
                String filePath = "." + fileName;

                //<!-- UM425QA-KIR915W -->
                //<!-- DESKTOP-KBUH9GC -->
                //<!-- String filePath = "." + fileName; -->

                //<!-- Raspberry Pi(127.0.0.1 ) -->
                //<!-- Raspberry Pi(127.0.0.1 ) -->
                //<!-- Raspberry Pi(127.0.0.1 ) -->
                //<!-- String filePath = "/var/samba/Data_Transfer/QrCodeCameraScanResult_tomcat/Download_Files/" + fileName; -->

                try (PrintWriter csvWriter = new PrintWriter(filePath, "Shift-JIS")) {
                    writeCsvHeader(csvWriter);
                    writeCsvRow(csvWriter, qrcodoscanlog);
                }
            }

        } catch (SQLException | NamingException | IOException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return qrcodoscanlog;
    }

    // 選択された複数の読取り記録をまとめてCSV出力する。
    public boolean downloadSelected(String[] selectedIds) {
        if (selectedIds == null || selectedIds.length == 0) {
            return false;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss");
        String currentDateAndTime = sdf.format(new Date());
        String fileName = "QR_" + currentDateAndTime + "_selectALL.csv";
        String filePath = "." + fileName;

        //<!-- UM425QA-KIR915W -->
        //<!-- DESKTOP-KBUH9GC -->
        //<!-- String filePath = "." + fileName; -->

        //<!-- Raspberry Pi(127.0.0.1 ) -->
        //<!-- Raspberry Pi(127.0.0.1 ) -->
        //<!-- Raspberry Pi(127.0.0.1 ) -->
        //<!-- String filePath = "/var/samba/Data_Transfer/QrCodeCameraScan_tomcat/Download_Files/" + fileName; -->

        try (PrintWriter csvWriter = new PrintWriter(filePath, "Shift-JIS")) {
            writeCsvHeader(csvWriter);

            for (String id : selectedIds) {
                try {
                    writeOneCsvRow(Integer.parseInt(id), csvWriter);
                } catch (NumberFormatException e) {
                    System.err.println("ERROR : ID変換エラー = " + id);
                }
            }

            return true;

        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    // 既存互換用。指定IDの1件分を受け取ったPrintWriterへ追記する。
    public void downloadOne_All(int id, PrintWriter csvWriter) {
        writeOneCsvRow(id, csvWriter);
    }

    // 指定IDの読取り記録を1行分CSVへ追記する。
    private void writeOneCsvRow(int id, PrintWriter csvWriter) {
        try {
            this.getConnection();
            ps = db.prepareStatement("SELECT * FROM qrlogs WHERE id=?");
            ps.setInt(1, id);
            rs = ps.executeQuery();

            if (rs.next()) {
                writeCsvRow(csvWriter, toQrcodoscanlog(rs));
            }
        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }
    }

    // 品番に区切り文字が含まれる場合、ファイル名に使う先頭部分だけ取り出す。
    private String extractPartNumber(String partnumber) {
        if (partnumber == null) {
            return "";
        }

        int idx = partnumber.indexOf("/");
        if (idx >= 0) {
            return partnumber.substring(0, idx);
        }

        return partnumber;
    }

    // CSVファイル名を現在日時と品番から生成する。
    private String generateFileName(String partnumber) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss");
        String currentDateAndTime = sdf.format(new Date());

        return "QR_" + currentDateAndTime + "_" + partnumber + ".csv";
    }

    // ResultSetの1行をQrcodoscanlogへ詰め替える。DBカラムとModel項目の対応をここに集約する。
    private Qrcodoscanlog toQrcodoscanlog(ResultSet rs) throws SQLException {
        return new Qrcodoscanlog(
                rs.getInt("id"),
                rs.getDate("recorddate"),
                rs.getTime("recordtime"),
                rs.getString("department"),
                rs.getString("name"),
                rs.getString("qrcodo"),
                rs.getString("partnumber"),
                rs.getInt("quantity"),
                rs.getString("inventorymanagementclassification"),
                rs.getString("identificationnumber"),
                rs.getString("workitem"),
                rs.getString("workstatus")
        );
    }

    // 一覧画面と同じ列順でCSVヘッダーを出力する。
    private void writeCsvHeader(PrintWriter csvWriter) {
        csvWriter.println("記録日,記録時間,部署,名前(担当者),QRCode情報,品番,個数,在庫管理区分,登録No.,作業項目,作業状態");
    }

    // 読取り記録1行分をCSVへ出力する。
    private void writeCsvRow(PrintWriter csvWriter, Qrcodoscanlog log) {
        csvWriter.println(
                toCsvValue(String.valueOf(log.getRecorddate())) + ","
                        + toCsvValue(String.valueOf(log.getRecordtime())) + ","
                        + toCsvValue(log.getDepartment()) + ","
                        + toCsvValue(log.getName()) + ","
                        + toCsvValue(log.getQrcodo()) + ","
                        + toCsvValue(log.getPartnumber()) + ","
                        + log.getQuantity() + ","
                        + toCsvValue(log.getInventorymanagementclassification()) + ","
                        + toCsvValue(log.getIdentificationnumber()) + ","
                        + toCsvValue(log.getWorkitem()) + ","
                        + toCsvValue(log.getWorkstatus())
        );
    }

    // CSVで崩れやすいカンマ、ダブルクォート、改行を安全にエスケープする。
    private String toCsvValue(String value) {
        if (value == null || "null".equals(value)) {
            return "";
        }

        String escaped = value.replace("\"", "\"\"");

        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\r") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }

        return escaped;
    }
}
