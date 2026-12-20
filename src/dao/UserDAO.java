package dao;

import config.DatabaseConnection;
import model.User;
import utils.SecurityUtils;
import javax.swing.JOptionPane;
import java.sql.*;

public class UserDAO {
    public User login(String username, String password) {
        String sql = "SELECT u.id, u.role_id, r.role_name, r.permissions, u.username, u.full_name, u.phone, u.hourly_rate " +
                     "FROM users u JOIN roles r ON u.role_id = r.id " +
                     "WHERE u.username = ? AND u.password_hash = ? AND u.is_active = 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, SecurityUtils.hashSHA256(password));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                User user = new User();
                user.setId(rs.getInt("id"));
                user.setRoleId(rs.getInt("role_id"));
                user.setRoleName(rs.getString("role_name"));
                user.setPermissions(rs.getString("permissions"));
                user.setUsername(rs.getString("username"));
                user.setFullName(rs.getString("full_name"));
                user.setPhone(rs.getString("phone"));
                user.setHourlyRate(rs.getDouble("hourly_rate"));
                return user;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Lỗi kết nối SQL Server:\n" + e.getMessage(), "Lỗi CSDL", JOptionPane.ERROR_MESSAGE);
        }
        return null;
    }
}