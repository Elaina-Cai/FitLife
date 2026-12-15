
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

    // 查询所有食物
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

    // 根据食物名称查询单个食物（用于重名校验）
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

    // 新增食物
    public boolean insert(Food food) throws SQLException {

        String sql = "INSERT INTO food " +
                "(food_name, category, calories, protein, carbohydrate, fat, image_name, unit) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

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

        return food;
    }

}
