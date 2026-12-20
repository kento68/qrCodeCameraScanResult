package model;

import java.io.Serializable;

/**
 * 読取り履歴1件分のModel。
 * qrlogsテーブルの各カラムと、一覧・検索・更新・CSV出力で使用する画面項目を保持する。
 */
public class Qrcodoscanlog implements Serializable {
	private int id;
	private java.sql.Date recorddate; // 記録日
	private java.sql.Time recordtime; // 記録時間
	private String department; // 部署
	private String name; // 名前(担当者)
	private String qrcodo; // QRCode情報
	private String partnumber; // 品番
	private int quantity; // 個数
	private String inventorymanagementclassification; // 在庫管理区分
	private String identificationnumber; // 登録No.
	private String workitem; // 作業項目
	private String workstatus; // 作業状態。qrCodeCameraScan側で追加された開始/作業中/停止などの状態を保持する

	public Qrcodoscanlog() {}

	// 既存呼び出し互換用。workstatus未指定時は空文字として扱い、既存仕様を崩さない。
	public Qrcodoscanlog(java.sql.Date recorddate, java.sql.Time recordtime, String department, String name,
			String qrcodo, String partnumber, int quantity, String inventorymanagementclassification,
			String identificationnumber, String workitem) {
		this(recorddate, recordtime, department, name, qrcodo, partnumber, quantity,
				inventorymanagementclassification, identificationnumber, workitem, "");
	}

	public Qrcodoscanlog(java.sql.Date recorddate, java.sql.Time recordtime, String department, String name,
			String qrcodo, String partnumber, int quantity, String inventorymanagementclassification,
			String identificationnumber, String workitem, String workstatus) {
		this.recorddate = recorddate;
		this.recordtime = recordtime;
		this.department = department;
		this.name = name;
		this.qrcodo = qrcodo;
		this.partnumber = partnumber;
		this.quantity = quantity;
		this.inventorymanagementclassification = inventorymanagementclassification;
		this.identificationnumber = identificationnumber;
		this.workitem = workitem;
		this.workstatus = workstatus;
	}

	// 既存呼び出し互換用。ID付き更新でもworkstatus未指定時は空文字として扱う。
	public Qrcodoscanlog(int id, java.sql.Date recorddate, java.sql.Time recordtime, String department, String name,
			String qrcodo, String partnumber, int quantity, String inventorymanagementclassification,
			String identificationnumber, String workitem) {
		this(recorddate, recordtime, department, name, qrcodo, partnumber, quantity,
				inventorymanagementclassification, identificationnumber, workitem);
		this.id = id;
	}

	public Qrcodoscanlog(int id, java.sql.Date recorddate, java.sql.Time recordtime, String department, String name,
			String qrcodo, String partnumber, int quantity, String inventorymanagementclassification,
			String identificationnumber, String workitem, String workstatus) {
		this(recorddate, recordtime, department, name, qrcodo, partnumber, quantity,
				inventorymanagementclassification, identificationnumber, workitem, workstatus);
		this.id = id;
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public java.sql.Date getRecorddate() {
		return recorddate;
	}

	public void setRecorddate(java.sql.Date recorddate) {
		this.recorddate = recorddate;
	}

	public java.sql.Time getRecordtime() {
		return recordtime;
	}

	public void setRecordtime(java.sql.Time recordtime) {
		this.recordtime = recordtime;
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

	public String getQrcodo() {
		return qrcodo;
	}

	public void setQrcodo(String qrcodo) {
		this.qrcodo = qrcodo;
	}

	public String getPartnumber() {
		return partnumber;
	}

	public void setPartnumber(String partnumber) {
		this.partnumber = partnumber;
	}

	public int getQuantity() {
		return quantity;
	}

	public void setQuantity(int quantity) {
		this.quantity = quantity;
	}

	public String getInventorymanagementclassification() {
		return inventorymanagementclassification;
	}

	public void setInventorymanagementclassification(String inventorymanagementclassification) {
		this.inventorymanagementclassification = inventorymanagementclassification;
	}

	public String getIdentificationnumber() {
		return identificationnumber;
	}

	public void setIdentificationnumber(String identificationnumber) {
		this.identificationnumber = identificationnumber;
	}

	public String getWorkitem() {
		return workitem;
	}

	public void setWorkitem(String workitem) {
		this.workitem = workitem;
	}

	public String getWorkstatus() {
		return workstatus;
	}

	public void setWorkstatus(String workstatus) {
		this.workstatus = workstatus;
	}
}
