package dao;

import config.DatabaseConnection;
import model.CafeTable;
import model.OrderItem;
import model.Product;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PosDAO {

    public List<CafeTable> getAllTables() {
        List<CafeTable> list = new ArrayList<>();
        String sql = "SELECT * FROM cafe_tables ORDER BY id";
        try (Connection conn = DatabaseConnection.getConnection();
             ResultSet rs = conn.createStatement().executeQuery(sql)) {

            ResultSetMetaData meta = rs.getMetaData();
            String areaCol = null;
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                String col = meta.getColumnName(i).toLowerCase();
                if (col.equals("area_name") || col.equals("area") || col.equals("location") || col.equals("zone")) {
                    areaCol = meta.getColumnName(i);
                    break;
                }
            }

            while (rs.next()) {
                CafeTable t = new CafeTable();
                t.setId(rs.getInt("id"));
                t.setTableName(rs.getString("table_name"));
                t.setAreaName(areaCol != null ? rs.getString(areaCol) : "Khu vực chung");
                t.setStatus(rs.getString("status"));
                list.add(t);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // Thêm bàn phục vụ
    public boolean addTable(String tableName, String areaName) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            Set<String> cols = getTableColumns(conn, "cafe_tables");
            String areaCol = null;
            if (cols.contains("area_name")) areaCol = "area_name";
            else if (cols.contains("area")) areaCol = "area";
            else if (cols.contains("location")) areaCol = "location";
            else if (cols.contains("zone")) areaCol = "zone";

            String sql;
            if (areaCol != null) {
                sql = "INSERT INTO cafe_tables (table_name, " + areaCol + ", status) VALUES (?, ?, N'Trống')";
            } else {
                sql = "INSERT INTO cafe_tables (table_name, status) VALUES (?, N'Trống')";
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, tableName.trim());
                if (areaCol != null) {
                    ps.setString(2, areaName.trim());
                }
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // Xóa bàn phục vụ
    public boolean deleteTable(int tableId) {
        String sql = "DELETE FROM cafe_tables WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, tableId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // Lấy tất cả danh mục
    public List<String> getAllCategories() {
        List<String> list = new ArrayList<>();
        String sql = "SELECT name FROM categories ORDER BY id";
        try (Connection conn = DatabaseConnection.getConnection();
             ResultSet rs = conn.createStatement().executeQuery(sql)) {
            while (rs.next()) {
                list.add(rs.getString("name"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // Thêm danh mục sản phẩm
    public boolean addCategory(String categoryName) {
        String checkSql = "SELECT COUNT(*) FROM categories WHERE name = ?";
        String insertSql = "INSERT INTO categories (name) VALUES (?)";
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement psCheck = conn.prepareStatement(checkSql)) {
                psCheck.setString(1, categoryName.trim());
                try (ResultSet rs = psCheck.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return false;
                    }
                }
            }
            try (PreparedStatement psInsert = conn.prepareStatement(insertSql)) {
                psInsert.setString(1, categoryName.trim());
                return psInsert.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<Product> getProducts(String keyword, String category) {
        List<Product> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
            "SELECT p.id, p.category_id, c.name AS category_name, p.name, p.base_price, p.image_path, p.is_available " +
            "FROM products p JOIN categories c ON p.category_id = c.id WHERE 1=1 "
        );
        if (keyword != null && !keyword.isEmpty()) {
            sql.append("AND p.name LIKE ? ");
        }
        if (category != null && !category.equals("Tất cả")) {
            sql.append("AND c.name = ? ");
        }
        sql.append("ORDER BY p.id");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            if (keyword != null && !keyword.isEmpty()) {
                ps.setString(idx++, "%" + keyword + "%");
            }
            if (category != null && !category.equals("Tất cả")) {
                ps.setString(idx++, category);
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Product p = new Product();
                p.setId(rs.getInt("id"));
                p.setCategoryId(rs.getInt("category_id"));
                p.setCategoryName(rs.getString("category_name"));
                p.setName(rs.getString("name"));
                p.setBasePrice(rs.getDouble("base_price"));
                p.setImagePath(rs.getString("image_path"));
                p.setAvailable(rs.getBoolean("is_available"));
                list.add(p);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    private Set<String> getTableColumns(Connection conn, String tableName) throws SQLException {
        Set<String> cols = new HashSet<>();
        try (ResultSet rs = conn.createStatement().executeQuery("SELECT TOP 0 * FROM " + tableName)) {
            ResultSetMetaData meta = rs.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                cols.add(meta.getColumnName(i).toLowerCase());
            }
        }
        return cols;
    }

    public int createAndPayOrder(int tableId, int userId, String voucherCode,
                                 double subtotal, double discountAmount, double totalAmount,
                                 String paymentMethod, List<OrderItem> items) {
        Connection conn = null;
        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false);

            // 1. Kiểm tra tồn kho theo định mức BOM
            Map<Integer, Double> requiredIngredients = new HashMap<>();
            String sqlGetBom = "SELECT ingredient_id, amount_needed FROM product_recipes WHERE product_id = ?";
            try (PreparedStatement psBom = conn.prepareStatement(sqlGetBom)) {
                for (OrderItem item : items) {
                    psBom.setInt(1, item.getProductId());
                    try (ResultSet rsBom = psBom.executeQuery()) {
                        while (rsBom.next()) {
                            int ingId = rsBom.getInt("ingredient_id");
                            double needed = rsBom.getDouble("amount_needed") * item.getQuantity();
                            requiredIngredients.put(ingId, requiredIngredients.getOrDefault(ingId, 0.0) + needed);
                        }
                    }
                }
            }

            if (!requiredIngredients.isEmpty()) {
                String sqlCheckStock = "SELECT name, stock_quantity FROM ingredients WHERE id = ?";
                try (PreparedStatement psCheck = conn.prepareStatement(sqlCheckStock)) {
                    for (Map.Entry<Integer, Double> entry : requiredIngredients.entrySet()) {
                        psCheck.setInt(1, entry.getKey());
                        try (ResultSet rsStock = psCheck.executeQuery()) {
                            if (rsStock.next()) {
                                double currentStock = rsStock.getDouble("stock_quantity");
                                if (currentStock < entry.getValue()) {
                                    throw new SQLException("Nguyên liệu \"" + rsStock.getString("name") +
                                            "\" không đủ tồn kho (Còn: " + currentStock + ", Cần: " + entry.getValue() + ")");
                                }
                            }
                        }
                    }
                }
            }

            // 2. Lưu bảng orders
            Set<String> orderCols = getTableColumns(conn, "orders");
            StringBuilder colBuilder = new StringBuilder("table_id, user_id, subtotal, discount_amount, total_amount, payment_method");
            StringBuilder valBuilder = new StringBuilder("?, ?, ?, ?, ?, ?");

            if (orderCols.contains("payment_status")) {
                colBuilder.append(", payment_status");
                valBuilder.append(", 'PAID'");
            }
            if (orderCols.contains("order_status")) {
                colBuilder.append(", order_status");
                valBuilder.append(", 'COMPLETED'");
            } else if (orderCols.contains("status")) {
                colBuilder.append(", status");
                valBuilder.append(", 'COMPLETED'");
            }

            String sqlOrder = "INSERT INTO orders (" + colBuilder + ") VALUES (" + valBuilder + ")";
            int orderId = -1;
            try (PreparedStatement psOrder = conn.prepareStatement(sqlOrder, Statement.RETURN_GENERATED_KEYS)) {
                if (tableId > 0) {
                    psOrder.setInt(1, tableId);
                } else {
                    psOrder.setNull(1, Types.INTEGER);
                }
                psOrder.setInt(2, userId);
                psOrder.setDouble(3, subtotal);
                psOrder.setDouble(4, discountAmount);
                psOrder.setDouble(5, totalAmount);
                psOrder.setString(6, paymentMethod);
                psOrder.executeUpdate();

                try (ResultSet rsKey = psOrder.getGeneratedKeys()) {
                    if (rsKey.next()) {
                        orderId = rsKey.getInt(1);
                    }
                }
            }

            // 3. Lưu bảng order_details
            Set<String> detailCols = getTableColumns(conn, "order_details");
            List<String> insertCols = new ArrayList<>();
            insertCols.add("order_id");
            insertCols.add("product_id");
            if (detailCols.contains("size")) insertCols.add("size");
            if (detailCols.contains("ice_sugar_note")) insertCols.add("ice_sugar_note");
            if (detailCols.contains("topping_note")) insertCols.add("topping_note");
            if (detailCols.contains("note")) insertCols.add("note");
            insertCols.add("quantity");
            if (detailCols.contains("unit_price")) insertCols.add("unit_price");
            else if (detailCols.contains("price")) insertCols.add("price");
            if (detailCols.contains("subtotal")) insertCols.add("subtotal");
            else if (detailCols.contains("total_price")) insertCols.add("total_price");

            StringBuilder dColStr = new StringBuilder();
            StringBuilder dValStr = new StringBuilder();
            for (int i = 0; i < insertCols.size(); i++) {
                if (i > 0) {
                    dColStr.append(", ");
                    dValStr.append(", ");
                }
                dColStr.append(insertCols.get(i));
                dValStr.append("?");
            }

            String sqlDetail = "INSERT INTO order_details (" + dColStr + ") VALUES (" + dValStr + ")";
            String sqlDeductStock = "UPDATE ingredients SET stock_quantity = stock_quantity - ? WHERE id = ?";

            try (PreparedStatement psDetail = conn.prepareStatement(sqlDetail);
                 PreparedStatement psStock = conn.prepareStatement(sqlDeductStock)) {

                for (OrderItem item : items) {
                    int pIdx = 1;
                    for (String col : insertCols) {
                        switch (col) {
                            case "order_id": psDetail.setInt(pIdx++, orderId); break;
                            case "product_id": psDetail.setInt(pIdx++, item.getProductId()); break;
                            case "size": psDetail.setString(pIdx++, item.getSize()); break;
                            case "ice_sugar_note": psDetail.setString(pIdx++, item.getIceSugarNote()); break;
                            case "topping_note": psDetail.setString(pIdx++, item.getToppingNote()); break;
                            case "note": psDetail.setString(pIdx++, item.getIceSugarNote() + " | " + item.getToppingNote()); break;
                            case "quantity": psDetail.setInt(pIdx++, item.getQuantity()); break;
                            case "unit_price":
                            case "price": psDetail.setDouble(pIdx++, item.getUnitPrice()); break;
                            case "subtotal":
                            case "total_price": psDetail.setDouble(pIdx++, item.getSubtotal()); break;
                        }
                    }
                    psDetail.executeUpdate();
                }

                // 4. Trừ tồn kho nguyên liệu
                for (Map.Entry<Integer, Double> entry : requiredIngredients.entrySet()) {
                    psStock.setDouble(1, entry.getValue());
                    psStock.setInt(2, entry.getKey());
                    psStock.executeUpdate();
                }
            }

            conn.commit();
            return orderId;
        } catch (SQLException e) {
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
            e.printStackTrace();
            return -1;
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException e) { e.printStackTrace(); }
            }
        }
    }
}