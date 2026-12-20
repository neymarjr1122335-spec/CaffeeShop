package model;

public class CafeTable {
    private int id;
    private int areaId;
    private String areaName;
    private String tableName;
    private int seatCount;
    private String status;

    public CafeTable() {}

    public CafeTable(int id, int areaId, String areaName, String tableName, int seatCount, String status) {
        this.id = id;
        this.areaId = areaId;
        this.areaName = areaName;
        this.tableName = tableName;
        this.seatCount = seatCount;
        this.status = status;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getAreaId() { return areaId; }
    public void setAreaId(int areaId) { this.areaId = areaId; }

    public String getAreaName() { return areaName; }
    public void setAreaName(String areaName) { this.areaName = areaName; }

    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }

    public int getSeatCount() { return seatCount; }
    public void setSeatCount(int seatCount) { this.seatCount = seatCount; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}