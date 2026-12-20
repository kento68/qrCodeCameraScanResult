package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

import model.Qrcodoscanlog;
import model.WorkerCandidate;

/**
 * 作業者比較画面専用DAO。
 *
 * qrlogsを参照するSELECTだけを担当し、既存の登録・更新・削除・CSV処理から独立させる。
 * 作業時間や統計値はSQLで固定せず、WorkerComparisonServiceで計算する。
 */
public class WorkerComparisonDAO {

    /**
     * Tomcat9のJNDI DataSourceからqrcodecamerascan接続を取得する。
     */
    private Connection getConnection() throws NamingException, SQLException {
        Context context = new InitialContext();
        DataSource dataSource = (DataSource) context.lookup("java:comp/env/jdbc/jsp");
        return dataSource.getConnection();
    }

    /**
     * 部署検索用に、実績が存在する部署を重複なしで取得する。
     */
    public List<String> findDepartmentOptions() throws NamingException, SQLException {
        String sql = "SELECT DISTINCT department FROM qrlogs "
                + "WHERE department IS NOT NULL AND TRIM(department) <> '' "
                + "ORDER BY department ASC";
        return findStringOptions(sql, null);
    }

    /**
     * 選択部署に実績が存在する品番を取得する。部署未選択時は全部署を対象にする。
     */
    public List<String> findPartnumberOptions(String department)
            throws NamingException, SQLException {

        boolean hasDepartment = hasText(department);
        String sql = "SELECT DISTINCT partnumber FROM qrlogs "
                + "WHERE partnumber IS NOT NULL AND TRIM(partnumber) <> ''"
                + (hasDepartment ? " AND department = ?" : "")
                + " ORDER BY partnumber ASC";
        return findStringOptions(sql, hasDepartment ? department : null);
    }

    /**
     * 選択部署・品番に実績が存在する作業項目を取得する。
     * 旧データでworkitemへ保存されていた開始・停止等は作業名ではないため候補から除外する。
     */
    public List<String> findWorkitemOptions(String department, String partnumber)
            throws NamingException, SQLException {

        boolean hasDepartment = hasText(department);
        boolean hasPartnumber = hasText(partnumber);
        StringBuilder sql = new StringBuilder(
                "SELECT DISTINCT workitem FROM qrlogs "
                        + "WHERE workitem IS NOT NULL AND TRIM(workitem) <> '' "
                        + "AND workitem NOT IN ('開始', '停止', '再開', '作業中')");

        if (hasDepartment) {
            sql.append(" AND department = ?");
        }
        if (hasPartnumber) {
            sql.append(" AND partnumber = ?");
        }
        sql.append(" ORDER BY workitem ASC");

        List<String> options = new ArrayList<>();
        try (Connection connection = getConnection();
                PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int index = 1;
            if (hasDepartment) {
                statement.setString(index++, department);
            }
            if (hasPartnumber) {
                statement.setString(index, partnumber);
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    options.add(resultSet.getString("workitem"));
                }
            }
        }
        return options;
    }

    /**
     * 同一品番・同一作業項目・対象期間に実績がある作業者を取得する。
     * qrlogsにuseridがないため、この段階では部署と名前だけを保持する。
     */
    public List<WorkerCandidate> findWorkerCandidates(
            String department,
            String partnumber,
            String workitem,
            LocalDate startDate,
            LocalDate endDate) throws NamingException, SQLException {

        List<WorkerCandidate> workers = new ArrayList<>();
        if (!hasText(partnumber) || !hasText(workitem) || startDate == null || endDate == null) {
            return workers;
        }

        boolean hasDepartment = hasText(department);
        String sql = "SELECT department, name FROM qrlogs "
                + "WHERE recorddate BETWEEN ? AND ? "
                + "AND partnumber = ? AND workitem = ? "
                + "AND name IS NOT NULL AND TRIM(name) <> '' "
                + (hasDepartment ? "AND department = ? " : "")
                + "GROUP BY department, name ORDER BY name ASC, department ASC";

        try (Connection connection = getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            statement.setDate(index++, java.sql.Date.valueOf(startDate));
            statement.setDate(index++, java.sql.Date.valueOf(endDate));
            statement.setString(index++, partnumber);
            statement.setString(index++, workitem);
            if (hasDepartment) {
                statement.setString(index, department);
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    workers.add(new WorkerCandidate(
                            "",
                            resultSet.getString("department"),
                            resultSet.getString("name")));
                }
            }
        }
        return workers;
    }

    /**
     * 比較対象作業者の履歴を時系列で取得する。
     *
     * 集計開始日前の直前記録も開始点になり得るため、終了日以前の履歴を取得する。
     * 停止や別品番への切替を正しく検出するため、SQLでは品番・作業項目を絞らない。
     * 同名統合された作業者は、元の部署＋名前を全件指定して表記差の履歴も取得する。
     */
    public List<Qrcodoscanlog> findComparisonRecords(
            List<WorkerCandidate> workers, LocalDate endDate)
            throws NamingException, SQLException {

        List<Qrcodoscanlog> records = new ArrayList<>();
        if (workers == null || workers.isEmpty() || endDate == null) {
            return records;
        }

        List<WorkerCandidate.SourceIdentity> sources = new ArrayList<>();
        for (WorkerCandidate worker : workers) {
            sources.addAll(worker.getSourceIdentities());
        }
        if (sources.isEmpty()) {
            return records;
        }

        StringBuilder sql = new StringBuilder(
                "SELECT id, recorddate, recordtime, department, name, qrcodo, partnumber, quantity, "
                        + "inventorymanagementclassification, identificationnumber, workitem, workstatus "
                        + "FROM qrlogs WHERE recorddate IS NOT NULL AND recordtime IS NOT NULL "
                        + "AND recorddate <= ? AND (");

        for (int i = 0; i < sources.size(); i++) {
            if (i > 0) {
                sql.append(" OR ");
            }
            sql.append("(department = ? AND name = ?)");
        }
        sql.append(") ORDER BY department ASC, name ASC, recorddate ASC, recordtime ASC, id ASC");

        try (Connection connection = getConnection();
                PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int index = 1;
            statement.setDate(index++, java.sql.Date.valueOf(endDate));
            for (WorkerCandidate.SourceIdentity source : sources) {
                statement.setString(index++, source.getDepartment());
                statement.setString(index++, source.getName());
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    records.add(toQrcodoscanlog(resultSet));
                }
            }
        }
        return records;
    }

    private List<String> findStringOptions(String sql, String parameter)
            throws NamingException, SQLException {

        List<String> options = new ArrayList<>();
        try (Connection connection = getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            if (parameter != null) {
                statement.setString(1, parameter);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    options.add(resultSet.getString(1));
                }
            }
        }
        return options;
    }

    /**
     * ResultSetの1行を既存Qrcodoscanlog Modelへ詰め替える。
     */
    private Qrcodoscanlog toQrcodoscanlog(ResultSet resultSet) throws SQLException {
        return new Qrcodoscanlog(
                resultSet.getInt("id"),
                resultSet.getDate("recorddate"),
                resultSet.getTime("recordtime"),
                resultSet.getString("department"),
                resultSet.getString("name"),
                resultSet.getString("qrcodo"),
                resultSet.getString("partnumber"),
                resultSet.getInt("quantity"),
                resultSet.getString("inventorymanagementclassification"),
                resultSet.getString("identificationnumber"),
                resultSet.getString("workitem"),
                resultSet.getString("workstatus"));
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
