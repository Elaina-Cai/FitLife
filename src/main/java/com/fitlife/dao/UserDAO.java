
package com.fitlife.dao;

import com.fitlife.entity.User;
import com.fitlife.util.DBUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;

public class UserDAO {

    // 根据用户名查询用户
    public User findByUsername(String username) throws SQLException {

        String sql = "SELECT * FROM user WHERE username = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }

        return null;
    }

    // 根据用户 ID 查询用户
    public User findById(Long id) throws SQLException {

        String sql = "SELECT * FROM user WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }

        return null;
    }

    // 新增用户（注册）
    public boolean insert(User user) throws SQLException {

        String sql = "INSERT INTO user (username, password_hash, nickname) " +
                "VALUES (?, ?, ?)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPasswordHash());
            ps.setString(3, user.getNickname());

            return ps.executeUpdate() > 0;
        }
    }

    // 修改用户昵称
    public boolean updateNickname(Long id, String nickname) throws SQLException {

        String sql = "UPDATE user SET nickname = ? WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, nickname);
            ps.setLong(2, id);

            return ps.executeUpdate() > 0;
        }
    }

    // 修改用户密码
    public boolean updatePassword(Long id, String passwordHash) throws SQLException {

        String sql = "UPDATE user SET password_hash = ? WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, passwordHash);
            ps.setLong(2, id);

            return ps.executeUpdate() > 0;
        }
    }

    // 只更新用户体重（统计页记录体重时同步 user.weight，保持单一数据来源一致）
    public boolean updateWeight(Long id, BigDecimal weight) throws SQLException {

        String sql = "UPDATE user SET weight = ? WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setBigDecimal(1, weight);
            ps.setLong(2, id);

            return ps.executeUpdate() > 0;
        }
    }

    // 修改用户头像（null 表示恢复默认头像）
    public boolean updateAvatar(Long id, String avatar) throws SQLException {

        String sql = "UPDATE user SET avatar = ? WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (avatar == null) {
                ps.setNull(1, Types.VARCHAR);
            } else {
                ps.setString(1, avatar);
            }
            ps.setLong(2, id);

            return ps.executeUpdate() > 0;
        }
    }

    // 修改用户基础资料（身高、体重、年龄、性别）
    public boolean updateProfile(
            Long id,
            BigDecimal height,
            BigDecimal weight,
            Integer age,
            String gender
    ) throws SQLException {

        String sql = "UPDATE user SET height = ?, weight = ?, age = ?, gender = ? WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (height == null) {
                ps.setNull(1, Types.DECIMAL);
            } else {
                ps.setBigDecimal(1, height);
            }

            if (weight == null) {
                ps.setNull(2, Types.DECIMAL);
            } else {
                ps.setBigDecimal(2, weight);
            }

            if (age == null) {
                ps.setNull(3, Types.INTEGER);
            } else {
                ps.setInt(3, age);
            }

            ps.setString(4, gender);
            ps.setLong(5, id);

            return ps.executeUpdate() > 0;
        }
    }

    // 将结果集当前行映射为 User 对象
    private User mapRow(ResultSet rs) throws SQLException {

        User user = new User();

        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setNickname(rs.getString("nickname"));
        user.setHeight(rs.getBigDecimal("height"));
        user.setWeight(rs.getBigDecimal("weight"));

        int age = rs.getInt("age");
        if (!rs.wasNull()) {
            user.setAge(age);
        }

        user.setGender(rs.getString("gender"));
        user.setAvatar(rs.getString("avatar"));

        Timestamp createTime = rs.getTimestamp("create_time");
        if (createTime != null) {
            user.setCreateTime(createTime.toLocalDateTime());
        }

        return user;
    }

}
