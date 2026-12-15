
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

                Food food = new Food();

                food.setId(rs.getLong("id"));
                food.setFoodName(rs.getString("food_name"));
                food.setCategory(rs.getString("category"));
                food.setCalories(rs.getBigDecimal("calories"));
                food.setProtein(rs.getBigDecimal("protein"));
                food.setCarbohydrate(rs.getBigDecimal("carbohydrate"));
                food.setFat(rs.getBigDecimal("fat"));

                foodList.add(food);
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
                    Food food = new Food();

                    food.setId(rs.getLong("id"));
                    food.setFoodName(rs.getString("food_name"));
                    food.setCategory(rs.getString("category"));
                    food.setCalories(rs.getBigDecimal("calories"));
                    food.setProtein(rs.getBigDecimal("protein"));
                    food.setCarbohydrate(rs.getBigDecimal("carbohydrate"));
                    food.setFat(rs.getBigDecimal("fat"));

                    return food;
                }
            }
        }

        return null;
    }

    // 新增食物
    public boolean insert(Food food) throws SQLException {

        String sql = "INSERT INTO food " +
                "(food_name, category, calories, protein, carbohydrate, fat) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, food.getFoodName());
            ps.setString(2, food.getCategory());
            ps.setBigDecimal(3, food.getCalories());
            ps.setBigDecimal(4, food.getProtein());
            ps.setBigDecimal(5, food.getCarbohydrate());
            ps.setBigDecimal(6, food.getFat());

            return ps.executeUpdate() > 0;
        }
    }

    // 修改食物信息
    public boolean update(Food food) throws SQLException {

        String sql = "UPDATE food SET food_name = ?, category = ?, " +
                "calories = ?, protein = ?, carbohydrate = ?, fat = ? " +
                "WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, food.getFoodName());
            ps.setString(2, food.getCategory());
            ps.setBigDecimal(3, food.getCalories());
            ps.setBigDecimal(4, food.getProtein());
            ps.setBigDecimal(5, food.getCarbohydrate());
            ps.setBigDecimal(6, food.getFat());
            ps.setLong(7, food.getId());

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

}
