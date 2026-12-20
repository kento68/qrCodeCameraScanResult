package model;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 作業者比較画面で選択する作業者1名分の情報を保持するModel。
 *
 * qrlogsの元の部署＋名前を別名として保持し、表示・集計上の同名作業者へ束ねる。
 * user_master.usersのIDが一意ならIDを優先し、同名の異なるIDは誤統合しない。
 */
public class WorkerCandidate implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String workerKey;
    private final String workerToken;
    private final String userid;
    private final String department;
    private final String name;
    private final List<SourceIdentity> sourceIdentities;

    public WorkerCandidate(String userid, String department, String name) {
        this.department = department == null ? "" : department;
        this.name = name == null ? "" : name;
        this.userid = userid == null ? "" : userid;
        this.workerKey = createWorkerKey(this.department, this.name);
        this.workerToken = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(this.workerKey.getBytes(StandardCharsets.UTF_8));
        this.sourceIdentities = Collections.singletonList(new SourceIdentity(this.department, this.name));
    }

    public WorkerCandidate(String workerKey, String workerToken, String userid,
            String department, String name) {
        this.workerKey = workerKey;
        this.workerToken = workerToken;
        this.userid = userid;
        this.department = department;
        this.name = name;
        this.sourceIdentities = Collections.singletonList(new SourceIdentity(department, name));
    }

    private WorkerCandidate(String workerKey, String userid, String department,
            String name, List<SourceIdentity> sourceIdentities) {
        this.workerKey = workerKey;
        this.workerToken = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(workerKey.getBytes(StandardCharsets.UTF_8));
        this.userid = userid;
        this.department = department;
        this.name = name;
        this.sourceIdentities = Collections.unmodifiableList(new ArrayList<>(sourceIdentities));
    }

    /** 元の検索条件を残したまま、複数の表記・部署を画面上の1名へまとめる。 */
    public static WorkerCandidate grouped(String workerKey, String userid,
            String displayName, List<WorkerCandidate> sources) {
        if (sources == null || sources.isEmpty()) {
            throw new IllegalArgumentException("作業者の元記録がありません。");
        }
        List<SourceIdentity> identities = new ArrayList<>();
        Set<String> departments = new LinkedHashSet<>();
        for (WorkerCandidate source : sources) {
            identities.addAll(source.getSourceIdentities());
            departments.add(source.getDepartment());
        }
        String department = departments.size() == 1 ? departments.iterator().next() : "複数部署";
        return new WorkerCandidate(workerKey, userid, department, displayName, identities);
    }

    /**
     * qrlogs上の作業者を部署と名前の組合せで識別する内部キーを作成する。
     */
    public static String createWorkerKey(String department, String name) {
        String safeDepartment = department == null ? "" : department;
        String safeName = name == null ? "" : name;
        return safeDepartment + "\u001f" + safeName;
    }

    public String getWorkerKey() {
        return workerKey;
    }

    public String getWorkerToken() {
        return workerToken;
    }

    public String getUserid() {
        return userid;
    }

    public String getDepartment() {
        return department;
    }

    public String getName() {
        return name;
    }

    public List<SourceIdentity> getSourceIdentities() {
        return sourceIdentities;
    }

    /** DB検索に使用する、変更前の部署・名前の組合せ。 */
    public static class SourceIdentity implements Serializable {
        private static final long serialVersionUID = 1L;
        private final String department;
        private final String name;

        private SourceIdentity(String department, String name) {
            this.department = department;
            this.name = name;
        }

        public String getDepartment() {
            return department;
        }

        public String getName() {
            return name;
        }

        public String getWorkerKey() {
            return createWorkerKey(department, name);
        }
    }

    /**
     * 比較表の見出しへ表示する作業者名を返す。
     * useridを特定できた場合は、同名作業者を確認しやすいよう併記する。
     */
    public String getDisplayName() {
        if (userid == null || userid.isEmpty()) {
            return name;
        }
        return name + " (" + userid + ")";
    }
}
