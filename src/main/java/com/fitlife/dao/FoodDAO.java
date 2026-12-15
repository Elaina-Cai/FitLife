
package com.fitlife.dao;

import com.fitlife.entity.Food;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class FoodDAO {

    // 查询所有食物（含所有用户的自定义食物，仅用于管理/测试，页面展示请用 findVisible）
    public List<Food> findAll() throws SQLException {

        List<Food> foodList = new ArrayList<>();

        String sql = "SELECT * FROM food ORDER BY id";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                foodList.add(mapRow(rs));
            }
        }

        return foodList;

    }

    // 查询某个用户可见的食物：系统内置（user_id 为 NULL）+ 该用户自己添加的自定义食物
    public List<Food> findVisible(Long userId) throws SQLException {

        List<Food> foodList = new ArrayList<>();

        String sql = "SELECT * FROM food WHERE user_id IS NULL OR user_id = ? ORDER BY id";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId == null ? -1L : userId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    foodList.add(mapRow(rs));
                }
            }
        }

        return foodList;
    }

    // 根据食物 ID 查询单个食物
    public Food findById(Long id) throws SQLException {

        String sql = "SELECT * FROM food WHERE id = ?";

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

    // 根据食物名称查询单个食物（全局范围，用于后台/测试）
    public Food findByName(String foodName) throws SQLException {

        String sql = "SELECT * FROM food WHERE food_name = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, foodName);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }

        return null;
    }

    // 在某个用户可见范围内按名称查询（系统内置 + 本人自定义），用于重名校验，避免不同账号互相影响
    public Food findByName(String foodName, Long userId) throws SQLException {

        String sql = "SELECT * FROM food WHERE food_name = ? AND (user_id IS NULL OR user_id = ?) " +
                "ORDER BY user_id IS NULL DESC, id LIMIT 1";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, foodName);
            ps.setLong(2, userId == null ? -1L : userId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }

        return null;
    }

    // 新增食物（user_id 为空时作为系统内置食物）
    public boolean insert(Food food) throws SQLException {

        String sql = "INSERT INTO food " +
                "(food_name, category, calories, protein, carbohydrate, fat, image_name, unit, user_id) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, food.getFoodName());
            ps.setString(2, food.getCategory());
            ps.setBigDecimal(3, food.getCalories());
            ps.setBigDecimal(4, food.getProtein());
            ps.setBigDecimal(5, food.getCarbohydrate());
            ps.setBigDecimal(6, food.getFat());
            ps.setString(7, food.getImageName());
            ps.setString(8, food.getUnit() == null || food.getUnit().trim().isEmpty()
                    ? "100g" : food.getUnit());
            if (food.getUserId() == null) {
                ps.setNull(9, java.sql.Types.BIGINT);
            } else {
                ps.setLong(9, food.getUserId());
            }

            return ps.executeUpdate() > 0;
        }
    }

    // 修改食物信息
    public boolean update(Food food) throws SQLException {

        String sql = "UPDATE food SET food_name = ?, category = ?, " +
                "calories = ?, protein = ?, carbohydrate = ?, fat = ?, " +
                "image_name = ?, unit = ? " +
                "WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, food.getFoodName());
            ps.setString(2, food.getCategory());
            ps.setBigDecimal(3, food.getCalories());
            ps.setBigDecimal(4, food.getProtein());
            ps.setBigDecimal(5, food.getCarbohydrate());
            ps.setBigDecimal(6, food.getFat());
            ps.setString(7, food.getImageName());
            ps.setString(8, food.getUnit() == null || food.getUnit().trim().isEmpty()
                    ? "100g" : food.getUnit());
            ps.setLong(9, food.getId());

            return ps.executeUpdate() > 0;
        }
    }

    // 删除食物
    public boolean deleteById(Long id) throws SQLException {

        String sql = "DELETE FROM food WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);

            return ps.executeUpdate() > 0;
        }
    }

    // 统计某个食物被多少条饮食记录引用
    public int countDietReferences(Long foodId) throws SQLException {

        String sql = "SELECT COUNT(*) AS ref_count FROM diet_record WHERE food_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, foodId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("ref_count");
                }
                return 0;
            }
        }
    }

    // 在同一事务中删除引用该食物的饮食记录并删除食物本身，避免外键约束导致删除失败
    public boolean deleteWithDietRecords(Long foodId) throws SQLException {

        try (Connection conn = DBUtil.getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (PreparedStatement deleteDiet = conn.prepareStatement(
                    "DELETE FROM diet_record WHERE food_id = ?");
                 PreparedStatement deleteFood = conn.prepareStatement(
                         "DELETE FROM food WHERE id = ?")) {

                deleteDiet.setLong(1, foodId);
                deleteDiet.executeUpdate();

                deleteFood.setLong(1, foodId);
                boolean deleted = deleteFood.executeUpdate() > 0;

                conn.commit();
                return deleted;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(oldAutoCommit);
            }
        }
    }

    // 删除某个用户的全部自定义食物（导入恢复备份前清空，调用前需先清理引用它们的饮食记录）
    public int deleteCustomByUserId(Long userId) throws SQLException {

        String sql = "DELETE FROM food WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            return ps.executeUpdate();
        }
    }

    // 将结果集当前行映射为 Food 对象
    private Food mapRow(ResultSet rs) throws SQLException {

        Food food = new Food();

        food.setId(rs.getLong("id"));
        food.setFoodName(rs.getString("food_name"));
        food.setCategory(rs.getString("category"));
        food.setCalories(rs.getBigDecimal("calories"));
        food.setProtein(rs.getBigDecimal("protein"));
        food.setCarbohydrate(rs.getBigDecimal("carbohydrate"));
        food.setFat(rs.getBigDecimal("fat"));
        food.setImageName(rs.getString("image_name"));
        food.setUnit(rs.getString("unit"));

        long userId = rs.getLong("user_id");
        if (!rs.wasNull()) {
            food.setUserId(userId);
        }

        return food;
    }

}
