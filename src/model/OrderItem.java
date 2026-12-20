package model;

public class OrderItem {
    private int productId;
    private String productName;
    private String size;
    private String iceSugarNote;
    private String toppingNote;
    private int quantity;
    private double unitPrice;

    public OrderItem(int productId, String productName, String size, String iceSugarNote, String toppingNote, int quantity, double unitPrice) {
        this.productId = productId;
        this.productName = productName;
        this.size = size;
        this.iceSugarNote = iceSugarNote;
        this.toppingNote = toppingNote;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public int getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getSize() { return size; }
    public String getIceSugarNote() { return iceSugarNote; }
    public String getToppingNote() { return toppingNote; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public double getUnitPrice() { return unitPrice; }
    public double getSubtotal() { return quantity * unitPrice; }
}