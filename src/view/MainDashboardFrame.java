package view;

import config.DatabaseConnection;
import dao.PosDAO;
import model.CafeTable;
import model.OrderItem;
import model.Product;
import model.User;
import utils.SecurityUtils;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MainDashboardFrame extends JFrame {
    private User currentUser;
    private PosDAO posDAO = new PosDAO();
    private CafeTable selectedTable = null;
    private List<OrderItem> currentCart = new ArrayList<>();

    private JLabel lblSelectedTable;
    private JLabel lblTotalAmount;
    private DefaultTableModel cartModel;
    private JTable cartTable;
    private JPanel tableGridPanel;
    private JPanel productGridPanel;
    private JTextField txtVoucher;
    private double discountAmount = 0;

    private JComboBox<String> cbFilterCat;
    private JComboBox<String> cbMenuCat;

    private String selectedImagePath = "";

    public MainDashboardFrame(User user) {
        this.currentUser = user;
        setTitle("Hệ Thống Quản Lý Quán Cà Phê - Xin chào: " + user.getFullName() + " (" + user.getRoleName() + ")");
        setSize(1300, 780);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(62, 39, 35));
        header.setPreferredSize(new Dimension(0, 55));
        header.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 20));

        JLabel lblBrand = new JLabel("COFFEE HOUSE - QUẢN LÝ BÁN HÀNG & KHO");
        lblBrand.setFont(new Font("Segoe UI", Font.BOLD, 18));
        lblBrand.setForeground(new Color(255, 236, 179));
        header.add(lblBrand, BorderLayout.WEST);

        JButton btnLogout = new JButton("Đăng xuất");
        btnLogout.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnLogout.setBackground(new Color(198, 40, 40));
        btnLogout.setForeground(Color.WHITE);
        btnLogout.setFocusPainted(false);
        btnLogout.addActionListener(e -> {
            dispose();
            new LoginFrame().setVisible(true);
        });
        header.add(btnLogout, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Tabs chức năng
        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setFont(new Font("Segoe UI", Font.BOLD, 14));

        tabbedPane.addTab("1. Bán Hàng & Sơ Đồ Bàn", createPosPanel());
        if (user.getPermissions() != null && user.getPermissions().contains("MENU")) {
            tabbedPane.addTab("2. Quản Lý Thực Đơn & Hình Ảnh", createMenuManagementPanel());
        }
        if (user.getPermissions() != null && user.getPermissions().contains("INVENTORY")) {
            tabbedPane.addTab("3. Kho Nguyên Liệu & Nhập Hàng", createInventoryPanel());
        }
        if (user.getPermissions() != null && user.getPermissions().contains("REPORT")) {
            tabbedPane.addTab("4. Lịch Sử Hóa Đơn & Doanh Thu", createOrdersHistoryPanel());
        }
        if (user.getPermissions() != null && user.getPermissions().contains("USER")) {
            tabbedPane.addTab("5. Quản Lý Nhân Viên", createUserManagementPanel());
        }
        add(tabbedPane, BorderLayout.CENTER);
    }

    private ImageIcon loadScaledImage(String path, int width, int height) {
        try {
            if (path == null || path.trim().isEmpty()) return null;
            File imgFile = new File(path);
            if (!imgFile.exists()) return null;
            BufferedImage img = ImageIO.read(imgFile);
            if (img == null) return null;
            Image scaled = img.getScaledInstance(width, height, Image.SCALE_SMOOTH);
            return new ImageIcon(scaled);
        } catch (Exception e) {
            return null;
        }
    }

    private void reloadCategories() {
        if (cbFilterCat != null) {
            cbFilterCat.removeAllItems();
            cbFilterCat.addItem("Tất cả");
            for (String cat : posDAO.getAllCategories()) {
                cbFilterCat.addItem(cat);
            }
        }
        if (cbMenuCat != null) {
            cbMenuCat.removeAllItems();
            try (Connection conn = DatabaseConnection.getConnection();
                 ResultSet rs = conn.createStatement().executeQuery("SELECT id, name FROM categories ORDER BY id")) {
                while (rs.next()) {
                    cbMenuCat.addItem(rs.getInt("id") + " - " + rs.getString("name"));
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    // ==================== TAB 1: MÀN HÌNH BÁN HÀNG ====================
    private JPanel createPosPanel() {
        JPanel posPanel = new JPanel(new BorderLayout(10, 10));
        posPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // CỘT TRÁI: SƠ ĐỒ BÀN
        JPanel leftPanel = new JPanel(new BorderLayout(5, 5));
        leftPanel.setPreferredSize(new Dimension(260, 0));
        leftPanel.setBorder(BorderFactory.createTitledBorder("1. Chọn Bàn Phục Vụ"));

        tableGridPanel = new JPanel(new GridLayout(0, 2, 8, 8));
        loadTables();
        leftPanel.add(new JScrollPane(tableGridPanel), BorderLayout.CENTER);

        // Cụm 2 nút Thêm Bàn & Xóa Bàn
        JPanel tableActionPanel = new JPanel(new GridLayout(1, 2, 5, 0));

        JButton btnAddTable = new JButton("+ Thêm Bàn");
        btnAddTable.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btnAddTable.setBackground(new Color(2, 119, 189));
        btnAddTable.setForeground(Color.WHITE);
        btnAddTable.setFocusPainted(false);
        btnAddTable.addActionListener(e -> showAddTableDialog());

        JButton btnDeleteTable = new JButton("- Xóa Bàn");
        btnDeleteTable.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btnDeleteTable.setBackground(new Color(198, 40, 40));
        btnDeleteTable.setForeground(Color.WHITE);
        btnDeleteTable.setFocusPainted(false);
        btnDeleteTable.addActionListener(e -> handleDeleteTable());

        tableActionPanel.add(btnAddTable);
        tableActionPanel.add(btnDeleteTable);
        leftPanel.add(tableActionPanel, BorderLayout.SOUTH);

        posPanel.add(leftPanel, BorderLayout.WEST);

        // CỘT GIỮA: THỰC ĐƠN ĐỒ UỐNG & CÀ PHÊ ĐÓNG GÓI
        JPanel centerPanel = new JPanel(new BorderLayout(5, 5));
        centerPanel.setBorder(BorderFactory.createTitledBorder("2. Thực Đơn Đồ Uống & Cà Phê Đóng Gói"));

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JTextField txtSearch = new JTextField(14);
        cbFilterCat = new JComboBox<>();
        reloadCategories();
        JButton btnFilter = new JButton("Tìm / Lọc");
        btnFilter.addActionListener(e -> {
            Object selected = cbFilterCat.getSelectedItem();
            String cat = selected != null ? selected.toString() : "Tất cả";
            loadProducts(txtSearch.getText().trim(), cat);
        });

        filterBar.add(new JLabel("Tên món:"));
        filterBar.add(txtSearch);
        filterBar.add(cbFilterCat);
        filterBar.add(btnFilter);
        centerPanel.add(filterBar, BorderLayout.NORTH);

        productGridPanel = new JPanel(new GridLayout(0, 3, 10, 10));
        loadProducts("", "Tất cả");
        centerPanel.add(new JScrollPane(productGridPanel), BorderLayout.CENTER);
        posPanel.add(centerPanel, BorderLayout.CENTER);

        // CỘT PHẢI: HÓA ĐƠN & THANH TOÁN
        JPanel rightPanel = new JPanel(new BorderLayout(8, 8));
        rightPanel.setPreferredSize(new Dimension(400, 0));
        rightPanel.setBorder(BorderFactory.createTitledBorder("3. Chi Tiết Hóa Đơn"));

        lblSelectedTable = new JLabel("Chưa chọn bàn (Vui lòng bấm chọn bàn bên trái)");
        lblSelectedTable.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lblSelectedTable.setForeground(new Color(216, 67, 21));
        rightPanel.add(lblSelectedTable, BorderLayout.NORTH);

        cartModel = new DefaultTableModel(new String[]{"Món", "Loại/Size", "Ghi chú", "SL", "Thành tiền"}, 0);
        cartTable = new JTable(cartModel);
        rightPanel.add(new JScrollPane(cartTable), BorderLayout.CENTER);

        JPanel checkoutBox = new JPanel(new GridLayout(5, 1, 5, 5));
        JPanel voucherRow = new JPanel(new BorderLayout(5, 0));
        txtVoucher = new JTextField();
        JButton btnApplyVoucher = new JButton("Áp mã (GIAM20 / CHAOBAN)");
        btnApplyVoucher.addActionListener(e -> applyVoucher());
        voucherRow.add(txtVoucher, BorderLayout.CENTER);
        voucherRow.add(btnApplyVoucher, BorderLayout.EAST);

        JButton btnRemoveItem = new JButton("Xóa món đang chọn");
        btnRemoveItem.addActionListener(e -> {
            int row = cartTable.getSelectedRow();
            if (row >= 0) {
                currentCart.remove(row);
                refreshCartTable();
            }
        });

        lblTotalAmount = new JLabel("TỔNG THANH TOÁN: 0 VNĐ", SwingConstants.RIGHT);
        lblTotalAmount.setFont(new Font("Segoe UI", Font.BOLD, 16));
        lblTotalAmount.setForeground(new Color(46, 125, 50));

        JComboBox<String> cbPayMethod = new JComboBox<>(new String[]{"CASH", "BANK_QR", "MOMO"});

        JButton btnCheckout = new JButton("THANH TOÁN & TRỪ KHO NGUYÊN LIỆU");
        btnCheckout.setFont(new Font("Segoe UI", Font.BOLD, 14));
        btnCheckout.setBackground(new Color(46, 125, 50));
        btnCheckout.setForeground(Color.WHITE);
        btnCheckout.addActionListener(e -> handleCheckout(cbPayMethod.getSelectedItem().toString()));

        checkoutBox.add(btnRemoveItem);
        checkoutBox.add(voucherRow);
        checkoutBox.add(cbPayMethod);
        checkoutBox.add(lblTotalAmount);
        checkoutBox.add(btnCheckout);

        rightPanel.add(checkoutBox, BorderLayout.SOUTH);
        posPanel.add(rightPanel, BorderLayout.EAST);

        return posPanel;
    }

    private void showAddTableDialog() {
        JTextField txtTableName = new JTextField();
        JComboBox<String> cboArea = new JComboBox<>(new String[]{
            "Quầy chính", "Tầng trệt", "Máy lạnh", "Sân vườn"
        });
        Object[] message = {
            "Tên bàn mới (ví dụ: Bàn 06):", txtTableName,
            "Khu vực:", cboArea
        };
        int option = JOptionPane.showConfirmDialog(
            this, message, "Thêm Bàn Phục Vụ Mới", JOptionPane.OK_CANCEL_OPTION
        );
        if (option == JOptionPane.OK_OPTION) {
            String name = txtTableName.getText().trim();
            String area = cboArea.getSelectedItem().toString();
            if (name.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Vui lòng nhập tên bàn!", "Cảnh báo", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (posDAO.addTable(name, area)) {
                JOptionPane.showMessageDialog(this, "Đã thêm bàn \"" + name + "\" thành công!");
                loadTables();
            } else {
                JOptionPane.showMessageDialog(this, "Không thể thêm bàn (lỗi SQL hoặc trùng dữ liệu)!", "Lỗi", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void handleDeleteTable() {
        if (selectedTable == null) {
            JOptionPane.showMessageDialog(this, "Vui lòng bấm chọn bàn cần xóa ở sơ đồ bên trái trước!", "Cảnh báo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!currentCart.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Bàn đang có món chưa thanh toán, không thể xóa!", "Cảnh báo", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
            this,
            "Bạn có chắc chắn muốn xóa bàn \"" + selectedTable.getTableName() + "\" không?",
            "Xác nhận xóa bàn",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE
        );
        if (confirm == JOptionPane.YES_OPTION) {
            if (posDAO.deleteTable(selectedTable.getId())) {
                JOptionPane.showMessageDialog(this, "Đã xóa bàn \"" + selectedTable.getTableName() + "\" thành công!");
                selectedTable = null;
                lblSelectedTable.setText("Chưa chọn bàn (Vui lòng bấm chọn bàn bên trái)");
                loadTables();
            } else {
                JOptionPane.showMessageDialog(
                    this,
                    "Không thể xóa bàn này vì đã có lịch sử hóa đơn liên kết trong cơ sở dữ liệu!",
                    "Lỗi ràng buộc dữ liệu",
                    JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    private void loadTables() {
        tableGridPanel.removeAll();
        for (CafeTable t : posDAO.getAllTables()) {
            JButton btn = new JButton("<html><center><b>" + t.getTableName() + "</b><br><small>" + t.getAreaName() + "</small></center></html>");
            btn.setPreferredSize(new Dimension(110, 65));
            boolean isEmpty = "EMPTY".equalsIgnoreCase(t.getStatus()) || "Trống".equalsIgnoreCase(t.getStatus());
            btn.setBackground(isEmpty ? new Color(200, 230, 201) : new Color(255, 205, 210));
            btn.addActionListener(e -> {
                selectedTable = t;
                lblSelectedTable.setText("Đang phục vụ: " + t.getTableName() + " (" + t.getAreaName() + ")");
            });
            tableGridPanel.add(btn);
        }
        tableGridPanel.revalidate();
        tableGridPanel.repaint();
    }

    private void loadProducts(String keyword, String category) {
        productGridPanel.removeAll();
        for (Product p : posDAO.getProducts(keyword, category)) {
            if (!p.isAvailable()) continue;

            JPanel card = new JPanel(new BorderLayout(4, 4));
            card.setBorder(BorderFactory.createLineBorder(new Color(215, 204, 200), 1));
            card.setBackground(Color.WHITE);
            card.setPreferredSize(new Dimension(165, 195));

            JLabel lblImg = new JLabel();
            lblImg.setHorizontalAlignment(SwingConstants.CENTER);
            lblImg.setPreferredSize(new Dimension(150, 95));
            ImageIcon icon = loadScaledImage(p.getImagePath(), 145, 90);
            if (icon != null) {
                lblImg.setIcon(icon);
            } else {
                lblImg.setText("<html><font color='#9E9E9E'>[Chưa có ảnh]</font></html>");
            }
            card.add(lblImg, BorderLayout.NORTH);

            JLabel lblName = new JLabel("<html><center><b>" + p.getName() + "</b><br><font color='#D84315'>" +
                    SecurityUtils.formatCurrency(p.getBasePrice()) + "</font></center></html>", SwingConstants.CENTER);
            card.add(lblName, BorderLayout.CENTER);

            JButton btnAdd = new JButton("+ Chọn món");
            btnAdd.setBackground(new Color(93, 64, 55));
            btnAdd.setForeground(Color.WHITE);
            btnAdd.setFont(new Font("Segoe UI", Font.BOLD, 12));
            btnAdd.addActionListener(e -> openCustomizeDialog(p));
            card.add(btnAdd, BorderLayout.SOUTH);

            productGridPanel.add(card);
        }
        productGridPanel.revalidate();
        productGridPanel.repaint();
    }

    private void openCustomizeDialog(Product p) {
        if (selectedTable == null) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn bàn hoặc 'Mang về (Take-away)' ở cột bên trái trước!");
            return;
        }

        if ("Cà phê đóng gói".equalsIgnoreCase(p.getCategoryName())) {
            String qtyStr = JOptionPane.showInputDialog(this, "Nhập số lượng (túi/hộp/chai) cho " + p.getName() + ":", "1");
            if (qtyStr == null || qtyStr.trim().isEmpty()) return;
            try {
                int qty = Integer.parseInt(qtyStr.trim());
                if (qty <= 0) {
                    JOptionPane.showMessageDialog(this, "Số lượng phải lớn hơn 0!");
                    return;
                }
                String[] grindOptions = {"Nguyên hạt", "Xay pha Phin", "Xay pha Máy (Espresso)"};
                String grindNote = (String) JOptionPane.showInputDialog(this, "Yêu cầu đóng gói:",
                        "Tùy chọn cà phê đóng gói", JOptionPane.QUESTION_MESSAGE, null, grindOptions, grindOptions[1]);
                if (grindNote == null) grindNote = "Nguyên bản";

                currentCart.add(new OrderItem(p.getId(), p.getName(), "Gói", grindNote, "", qty, p.getBasePrice()));
                refreshCartTable();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Vui lòng nhập số lượng hợp lệ!");
            }
            return;
        }

        String[] sizes = {"S (+0đ)", "M (+5,000đ)", "L (+10,000đ)"};
        String chosenSize = (String) JOptionPane.showInputDialog(this, "Chọn kích cỡ cho " + p.getName() + ":",
                "Tùy chọn đồ uống", JOptionPane.QUESTION_MESSAGE, null, sizes, sizes[0]);
        if (chosenSize == null) return;

        double extra = chosenSize.startsWith("M") ? 5000 : (chosenSize.startsWith("L") ? 10000 : 0);
        String sizeCode = chosenSize.substring(0, 1);
        String note = JOptionPane.showInputDialog(this, "Ghi chú đường/đá/topping:", "100% đường, đá vừa");
        if (note == null) note = "";

        currentCart.add(new OrderItem(p.getId(), p.getName(), sizeCode, note, "", 1, p.getBasePrice() + extra));
        refreshCartTable();
    }

    private void refreshCartTable() {
        cartModel.setRowCount(0);
        double subtotal = 0;
        for (OrderItem item : currentCart) {
            subtotal += item.getSubtotal();
            cartModel.addRow(new Object[]{
                item.getProductName(), item.getSize(), item.getIceSugarNote(),
                item.getQuantity(), SecurityUtils.formatCurrency(item.getSubtotal())
            });
        }
        double total = Math.max(0, subtotal - discountAmount);
        lblTotalAmount.setText("TỔNG THANH TOÁN: " + SecurityUtils.formatCurrency(total));
    }

    private void applyVoucher() {
        String code = txtVoucher.getText().trim().toUpperCase();
        double subtotal = currentCart.stream().mapToDouble(OrderItem::getSubtotal).sum();
        if (subtotal == 0) return;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT discount_type, discount_value, min_order_value FROM vouchers WHERE code = ? AND expiry_date >= CAST(GETDATE() AS DATE)")) {
            ps.setString(1, code);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                double minOrder = rs.getDouble("min_order_value");
                if (subtotal < minOrder) {
                    JOptionPane.showMessageDialog(this, "Đơn tối thiểu phải từ " + SecurityUtils.formatCurrency(minOrder));
                    return;
                }
                String type = rs.getString("discount_type");
                double val = rs.getDouble("discount_value");
                discountAmount = type.equals("PERCENT") ? (subtotal * val / 100.0) : val;
                refreshCartTable();
                JOptionPane.showMessageDialog(this, "Áp dụng mã thành công! Giảm " + SecurityUtils.formatCurrency(discountAmount));
            } else {
                JOptionPane.showMessageDialog(this, "Mã giảm giá không hợp lệ hoặc đã hết hạn!");
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void handleCheckout(String payMethod) {
        if (selectedTable == null || currentCart.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn bàn và thêm ít nhất 1 món!");
            return;
        }
        double subtotal = currentCart.stream().mapToDouble(OrderItem::getSubtotal).sum();
        double total = Math.max(0, subtotal - discountAmount);

        int orderId = posDAO.createAndPayOrder(selectedTable.getId(), currentUser.getId(),
                txtVoucher.getText().trim(), subtotal, discountAmount, total, payMethod, currentCart);

        if (orderId > 0) {
            JOptionPane.showMessageDialog(this, "Thanh toán thành công Hóa đơn #" + orderId + "!\nHệ thống đã tự động trừ tồn kho.");
            currentCart.clear();
            discountAmount = 0;
            txtVoucher.setText("");
            refreshCartTable();
        } else {
            JOptionPane.showMessageDialog(this, "Lỗi khi lưu hóa đơn!", "Lỗi", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ==================== TAB 2: QUẢN LÝ THỰC ĐƠN & HÌNH ẢNH MÓN ====================
    private JPanel createMenuManagementPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        DefaultTableModel model = new DefaultTableModel(new String[]{"ID", "Hình Ảnh", "Danh Mục", "Tên Sản Phẩm", "Giá Bán", "Trạng Thái"}, 0) {
            @Override
            public Class<?> getColumnClass(int column) {
                return (column == 1) ? ImageIcon.class : Object.class;
            }
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setRowHeight(60);

        JTextField txtSearchMenu = new JTextField(20);

        Runnable loadMenu = () -> {
            model.setRowCount(0);
            String keyword = txtSearchMenu.getText().trim();
            String sql = "SELECT p.id, p.image_path, c.name AS cat, p.name, p.base_price, p.is_available " +
                         "FROM products p JOIN categories c ON p.category_id = c.id " +
                         (keyword.isEmpty() ? "" : "WHERE p.name LIKE ? ") +
                         "ORDER BY p.id DESC";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                if (!keyword.isEmpty()) {
                    ps.setString(1, "%" + keyword + "%");
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ImageIcon thumb = loadScaledImage(rs.getString("image_path"), 55, 55);
                        model.addRow(new Object[]{
                            rs.getInt("id"),
                            thumb,
                            rs.getString("cat"),
                            rs.getString("name"),
                            SecurityUtils.formatCurrency(rs.getDouble("base_price")),
                            rs.getBoolean("is_available") ? "Đang bán" : "Tạm hết"
                        });
                    }
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        };
        loadMenu.run();

        JPanel topPanel = new JPanel(new BorderLayout(15, 5));
        topPanel.setBorder(BorderFactory.createTitledBorder("Thêm Món Mới / Danh Mục / Cập Nhật Hình Ảnh"));

        JPanel formFields = new JPanel(new GridLayout(3, 4, 10, 8));
        cbMenuCat = new JComboBox<>();
        reloadCategories();

        JPanel catRowPanel = new JPanel(new BorderLayout(4, 0));
        catRowPanel.add(cbMenuCat, BorderLayout.CENTER);
        JButton btnAddCategory = new JButton("+ DM");
        btnAddCategory.setToolTipText("Thêm danh mục sản phẩm mới");
        btnAddCategory.setBackground(new Color(0, 121, 107));
        btnAddCategory.setForeground(Color.WHITE);
        btnAddCategory.addActionListener(e -> {
            String catName = JOptionPane.showInputDialog(this, "Nhập tên danh mục mới (ví dụ: Bánh Ngọt, Topping):", "Thêm Danh Mục Mới", JOptionPane.PLAIN_MESSAGE);
            if (catName != null && !catName.trim().isEmpty()) {
                if (posDAO.addCategory(catName.trim())) {
                    reloadCategories();
                    JOptionPane.showMessageDialog(this, "Đã thêm danh mục \"" + catName.trim() + "\" thành công!");
                } else {
                    JOptionPane.showMessageDialog(this, "Danh mục đã tồn tại hoặc có lỗi SQL!", "Cảnh báo", JOptionPane.WARNING_MESSAGE);
                }
            }
        });
        catRowPanel.add(btnAddCategory, BorderLayout.EAST);

        JTextField txtName = new JTextField();
        JTextField txtPrice = new JTextField();
        JLabel lblFileChosen = new JLabel("Chưa chọn file ảnh");
        lblFileChosen.setForeground(Color.GRAY);

        JLabel lblPreview = new JLabel("Xem trước ảnh", SwingConstants.CENTER);
        lblPreview.setPreferredSize(new Dimension(120, 110));
        lblPreview.setBorder(BorderFactory.createLineBorder(Color.GRAY));

        JButton btnChooseImg = new JButton("Chọn Ảnh (JPG/PNG)...");
        btnChooseImg.setBackground(new Color(2, 119, 189));
        btnChooseImg.setForeground(Color.WHITE);
        btnChooseImg.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("Hình ảnh (JPG, PNG, JPEG)", "jpg", "png", "jpeg"));
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                File srcFile = chooser.getSelectedFile();
                try {
                    File imgDir = new File("images");
                    if (!imgDir.exists()) imgDir.mkdirs();
                    String destPath = "images/" + System.currentTimeMillis() + "_" + srcFile.getName();
                    Files.copy(srcFile.toPath(), new File(destPath).toPath(), StandardCopyOption.REPLACE_EXISTING);

                    selectedImagePath = destPath;
                    lblFileChosen.setText(srcFile.getName());
                    lblPreview.setText("");
                    lblPreview.setIcon(loadScaledImage(destPath, 115, 105));
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, "Lỗi khi sao chép ảnh: " + ex.getMessage());
                }
            }
        });

        JButton btnAdd = new JButton("+ LƯU MÓN MỚI");
        btnAdd.setBackground(new Color(46, 125, 50));
        btnAdd.setForeground(Color.WHITE);
        btnAdd.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnAdd.addActionListener(e -> {
            String name = txtName.getText().trim();
            String priceStr = txtPrice.getText().trim();
            if (name.isEmpty() || priceStr.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Vui lòng nhập tên món và giá bán!");
                return;
            }
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("INSERT INTO products (category_id, name, base_price, image_path, is_available) VALUES (?, ?, ?, ?, 1)")) {
                int catId = Integer.parseInt(cbMenuCat.getSelectedItem().toString().split(" - ")[0]);
                ps.setInt(1, catId);
                ps.setString(2, name);
                ps.setDouble(3, Double.parseDouble(priceStr));
                ps.setString(4, selectedImagePath);
                ps.executeUpdate();

                txtName.setText("");
                txtPrice.setText("");
                selectedImagePath = "";
                lblFileChosen.setText("Chưa chọn file ảnh");
                lblPreview.setIcon(null);
                lblPreview.setText("Xem trước ảnh");

                loadMenu.run();
                loadProducts("", "Tất cả");
                JOptionPane.showMessageDialog(this, "Đã thêm món \"" + name + "\" thành công!");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Giá bán phải là số hợp lệ (Ví dụ: 35000)!");
            }
        });

        JButton btnUpdateImg = new JButton("Đổi Ảnh Cho Món Đang Chọn");
        btnUpdateImg.setBackground(new Color(239, 108, 0));
        btnUpdateImg.setForeground(Color.WHITE);
        btnUpdateImg.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(this, "Vui lòng chọn 1 món trong bảng bên dưới để đổi ảnh!");
                return;
            }
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("Hình ảnh (JPG, PNG, JPEG)", "jpg", "png", "jpeg"));
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                File srcFile = chooser.getSelectedFile();
                try {
                    File imgDir = new File("images");
                    if (!imgDir.exists()) imgDir.mkdirs();
                    String destPath = "images/" + System.currentTimeMillis() + "_" + srcFile.getName();
                    Files.copy(srcFile.toPath(), new File(destPath).toPath(), StandardCopyOption.REPLACE_EXISTING);

                    int prodId = (int) model.getValueAt(row, 0);
                    try (Connection conn = DatabaseConnection.getConnection();
                         PreparedStatement ps = conn.prepareStatement("UPDATE products SET image_path = ? WHERE id = ?")) {
                        ps.setString(1, destPath);
                        ps.setInt(2, prodId);
                        ps.executeUpdate();
                    }
                    loadMenu.run();
                    loadProducts("", "Tất cả");
                    JOptionPane.showMessageDialog(this, "Đã cập nhật hình ảnh thành công!");
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        });

        JButton btnToggle = new JButton("Đổi Trạng Thái (Bán / Hết)");
        btnToggle.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(this, "Vui lòng chọn 1 món trong bảng!");
                return;
            }
            int prodId = (int) model.getValueAt(row, 0);
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("UPDATE products SET is_available = CASE WHEN is_available = 1 THEN 0 ELSE 1 END WHERE id = ?")) {
                ps.setInt(1, prodId);
                ps.executeUpdate();
                loadMenu.run();
                loadProducts("", "Tất cả");
            } catch (SQLException ex) { ex.printStackTrace(); }
        });

        formFields.add(new JLabel("Danh mục sản phẩm:")); formFields.add(catRowPanel);
        formFields.add(new JLabel("Tên sản phẩm:")); formFields.add(txtName);

        formFields.add(new JLabel("Giá bán (VNĐ):")); formFields.add(txtPrice);
        formFields.add(btnChooseImg); formFields.add(lblFileChosen);

        formFields.add(btnAdd); formFields.add(btnUpdateImg);
        formFields.add(btnToggle); formFields.add(new JLabel(""));

        topPanel.add(formFields, BorderLayout.CENTER);
        topPanel.add(lblPreview, BorderLayout.EAST);

        // Thanh tìm kiếm tên sản phẩm
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        JButton btnSearchMenu = new JButton("Tìm kiếm");
        btnSearchMenu.setBackground(new Color(93, 64, 55));
        btnSearchMenu.setForeground(Color.WHITE);
        btnSearchMenu.addActionListener(e -> loadMenu.run());

        JButton btnShowAll = new JButton("Hiện tất cả");
        btnShowAll.addActionListener(e -> {
            txtSearchMenu.setText("");
            loadMenu.run();
        });

        txtSearchMenu.addActionListener(e -> loadMenu.run());

        searchPanel.add(new JLabel("Tìm tên sản phẩm:"));
        searchPanel.add(txtSearchMenu);
        searchPanel.add(btnSearchMenu);
        searchPanel.add(btnShowAll);

        JPanel centerPanel = new JPanel(new BorderLayout(5, 5));
        centerPanel.add(searchPanel, BorderLayout.NORTH);
        centerPanel.add(new JScrollPane(table), BorderLayout.CENTER);

        panel.add(topPanel, BorderLayout.NORTH);
        panel.add(centerPanel, BorderLayout.CENTER);
        return panel;
    }

    // ==================== TAB 3: KHO NGUYÊN LIỆU & NHẬP KHO ====================
    private JPanel createInventoryPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        DefaultTableModel model = new DefaultTableModel(new String[]{"ID", "Tên Nguyên Liệu / Thành Phẩm", "Đơn Vị", "Tồn Kho Hiện Tại", "Ngưỡng Cảnh Báo", "Tình Trạng"}, 0);
        JTable table = new JTable(model);

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean isSel, boolean hasFocus, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, val, isSel, hasFocus, row, col);
                String status = t.getValueAt(row, 5).toString();
                if (!isSel) {
                    c.setBackground(status.contains("SẮP HẾT") ? new Color(255, 205, 210) : Color.WHITE);
                }
                return c;
            }
        });

        Runnable loadStock = () -> {
            model.setRowCount(0);
            try (Connection conn = DatabaseConnection.getConnection();
                 ResultSet rs = conn.createStatement().executeQuery("SELECT * FROM ingredients")) {
                while (rs.next()) {
                    double stock = rs.getDouble("stock_quantity");
                    double min = rs.getDouble("min_threshold");
                    String status = (stock <= min) ? "CẢNH BÁO: SẮP HẾT!" : "Ổn định";
                    model.addRow(new Object[]{
                        rs.getInt("id"), rs.getString("name"), rs.getString("unit"),
                        stock, min, status
                    });
                }
            } catch (SQLException e) { e.printStackTrace(); }
        };
        loadStock.run();

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        JButton btnReload = new JButton("Làm mới dữ liệu kho");
        JButton btnImportStock = new JButton("+ Nhập Thêm Hàng Đang Chọn");
        btnImportStock.setBackground(new Color(21, 101, 192));
        btnImportStock.setForeground(Color.WHITE);

        btnReload.addActionListener(e -> loadStock.run());
        btnImportStock.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(this, "Vui lòng chọn 1 dòng cần nhập thêm trong bảng!");
                return;
            }
            int ingId = (int) model.getValueAt(row, 0);
            String ingName = model.getValueAt(row, 1).toString();
            String unit = model.getValueAt(row, 2).toString();
            String input = JOptionPane.showInputDialog(this, "Nhập số lượng (" + unit + ") muốn nhập thêm cho " + ingName + ":", "10");
            if (input != null && !input.trim().isEmpty()) {
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement ps = conn.prepareStatement("UPDATE ingredients SET stock_quantity = stock_quantity + ? WHERE id = ?")) {
                    ps.setDouble(1, Double.parseDouble(input.trim()));
                    ps.setInt(2, ingId);
                    ps.executeUpdate();
                    loadStock.run();
                    JOptionPane.showMessageDialog(this, "Đã nhập kho thành công!");
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, "Số lượng nhập không hợp lệ!");
                }
            }
        });

        topBar.add(btnReload);
        topBar.add(btnImportStock);

        panel.add(topBar, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    // ==================== TAB 4: LỊCH SỬ HÓA ĐƠN & DOANH THU ====================
    private JPanel createOrdersHistoryPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel lblSummary = new JLabel("Tổng doanh thu: 0 VNĐ | Số hóa đơn: 0");
        lblSummary.setFont(new Font("Segoe UI", Font.BOLD, 16));
        lblSummary.setForeground(new Color(46, 125, 50));

        DefaultTableModel model = new DefaultTableModel(new String[]{"Mã ĐH", "Bàn", "Thu Ngân", "Tạm Tính", "Giảm Giá", "Tổng Tiền", "Thanh Toán", "Thời Gian"}, 0);
        JTable table = new JTable(model);

        JButton btnReload = new JButton("Tải lại báo cáo doanh thu");
        Runnable loadOrders = () -> {
            model.setRowCount(0);
            double totalRevenue = 0;
            int count = 0;
            String sql = "SELECT o.id, t.table_name, u.full_name, o.subtotal, o.discount_amount, o.total_amount, o.payment_method, o.created_at " +
                         "FROM orders o JOIN cafe_tables t ON o.table_id = t.id JOIN users u ON o.user_id = u.id ORDER BY o.id DESC";
            try (Connection conn = DatabaseConnection.getConnection();
                 ResultSet rs = conn.createStatement().executeQuery(sql)) {
                while (rs.next()) {
                    double amt = rs.getDouble("total_amount");
                    totalRevenue += amt;
                    count++;
                    model.addRow(new Object[]{
                        "#" + rs.getInt("id"), rs.getString("table_name"), rs.getString("full_name"),
                        SecurityUtils.formatCurrency(rs.getDouble("subtotal")),
                        SecurityUtils.formatCurrency(rs.getDouble("discount_amount")),
                        SecurityUtils.formatCurrency(amt),
                        rs.getString("payment_method"), rs.getTimestamp("created_at")
                    });
                }
                lblSummary.setText("TỔNG DOANH THU TÍCH LŨY: " + SecurityUtils.formatCurrency(totalRevenue) + "   |   TỔNG SỐ HÓA ĐƠN: " + count);
            } catch (SQLException e) { e.printStackTrace(); }
        };
        loadOrders.run();
        btnReload.addActionListener(e -> loadOrders.run());

        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(lblSummary, BorderLayout.WEST);
        topPanel.add(btnReload, BorderLayout.EAST);

        panel.add(topPanel, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    // ==================== TAB 5: QUẢN LÝ NHÂN VIÊN ====================
    private JPanel createUserManagementPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        DefaultTableModel model = new DefaultTableModel(
            new String[]{"ID", "Tên Đăng Nhập", "Họ Và Tên", "Vai Trò", "Trạng Thái"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);

        Runnable loadUsers = () -> {
            model.setRowCount(0);
            String sql = "SELECT u.id, u.username, u.full_name, r.role_name, u.status " +
                         "FROM users u JOIN roles r ON u.role_id = r.id ORDER BY u.id";
            try (Connection conn = DatabaseConnection.getConnection();
                 ResultSet rs = conn.createStatement().executeQuery(sql)) {
                while (rs.next()) {
                    model.addRow(new Object[]{
                        rs.getInt("id"),
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getString("role_name"),
                        rs.getString("status")
                    });
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        };
        loadUsers.run();

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        JButton btnReload = new JButton("Làm mới danh sách");
        btnReload.addActionListener(e -> loadUsers.run());

        JButton btnToggleStatus = new JButton("Khóa / Mở Khóa Tài Khoản");
        btnToggleStatus.setBackground(new Color(239, 108, 0));
        btnToggleStatus.setForeground(Color.WHITE);
        btnToggleStatus.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(this, "Vui lòng chọn 1 nhân viên trong bảng!");
                return;
            }
            int userId = (int) model.getValueAt(row, 0);
            String currentStatus = model.getValueAt(row, 4).toString();
            String newStatus = "ACTIVE".equalsIgnoreCase(currentStatus) ? "LOCKED" : "ACTIVE";
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement("UPDATE users SET status = ? WHERE id = ?")) {
                ps.setString(1, newStatus);
                ps.setInt(2, userId);
                ps.executeUpdate();
                loadUsers.run();
                JOptionPane.showMessageDialog(this, "Đã cập nhật trạng thái thành " + newStatus);
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        });

        topBar.add(btnReload);
        topBar.add(btnToggleStatus);

        panel.add(topBar, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }
}