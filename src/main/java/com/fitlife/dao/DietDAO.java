
package com.fitlife.dao;

import com.fitlife.entity.DailyNutritionSummary;
import com.fitlife.entity.DietRecord;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class DietDAO {

    // 查询全部饮食记录
    public List<DietRecord> findAll() throws SQLException {
        List<DietRecord> recordList = new ArrayList<>();

        String sql = "SELECT * FROM diet_record ORDER BY record_date, record_time, id";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                recordList.add(mapRow(rs));
            }
        }

        return recordList;
    }

    // 新增一条饮食记录
    public boolean insert(DietRecord record) throws SQLException {

        String sql = "INSERT INTO diet_record " +
                "(user_id, food_id, meal_type, food_weight, " +
                "calories, protein, carbohydrate, fat, record_date, record_time) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, record.getUserId());
            ps.setLong(2, record.getFoodId());
            ps.setString(3, record.getMealType());
            ps.setBigDecimal(4, record.getFoodWeight());
            ps.setBigDecimal(5, record.getCalories());
            ps.setBigDecimal(6, record.getProtein());
            ps.setBigDecimal(7, record.getCarbohydrate());
            ps.setBigDecimal(8, record.getFat());
            ps.setDate(9, java.sql.Date.valueOf(record.getRecordDate()));
            if (record.getRecordTime() == null) {
                ps.setNull(10, java.sql.Types.TIME);
            } else {
                ps.setObject(10, record.getRecordTime());
            }

            return ps.executeUpdate() > 0;
        }
    }

    // 根据用户 ID 和日期查询饮食记录
    public List<DietRecord> findByUserIdAndDate(
            Long userId, java.time.LocalDate recordDate
    ) throws SQLException {

        List<DietRecord> recordList = new ArrayList<>();

        String sql = "SELECT * FROM diet_record " +
                "WHERE user_id = ? AND record_date = ? " +
                "ORDER BY record_time, id";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(recordDate));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    recordList.add(mapRow(rs));
                }
            }
        }

        return recordList;
    }

    // 根据用户 ID 查询该用户的全部饮食记录
    public List<DietRecord> findByUserId(Long userId) throws SQLException {

        List<DietRecord> recordList = new ArrayList<>();

        String sql = "SELECT * FROM diet_record " +
                "WHERE user_id = ? " +
                "ORDER BY record_date DESC, id DESC";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    recordList.add(mapRow(rs));
                }
            }
        }

        return recordList;
    }

    // 修改一条饮食记录（只能修改自己的记录）
    public boolean update(DietRecord record) throws SQLException {

        String sql = "UPDATE diet_record " +
                "SET food_id = ?, meal_type = ?, food_weight = ?, " +
                "calories = ?, protein = ?, carbohydrate = ?, fat = ?, " +
                "record_date = ?, record_time = ? " +
                "WHERE id = ? AND user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, record.getFoodId());
            ps.setString(2, record.getMealType());
            ps.setBigDecimal(3, record.getFoodWeight());
            ps.setBigDecimal(4, record.getCalories());
            ps.setBigDecimal(5, record.getProtein());
            ps.setBigDecimal(6, record.getCarbohydrate());
            ps.setBigDecimal(7, record.getFat());
            ps.setDate(8, java.sql.Date.valueOf(record.getRecordDate()));
            if (record.getRecordTime() == null) {
                ps.setNull(9, java.sql.Types.TIME);
            } else {
                ps.setObject(9, record.getRecordTime());
            }
            ps.setLong(10, record.getId());
            ps.setLong(11, record.getUserId());

            return ps.executeUpdate() > 0;
        }
    }

    // 根据记录 ID 和用户 ID 删除饮食记录（防止删除别人的记录）
    public boolean deleteByIdAndUserId(Long id, Long userId) throws SQLException {

        String sql = "DELETE FROM diet_record WHERE id = ? AND user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);
            ps.setLong(2, userId);

            return ps.executeUpdate() > 0;
        }
    }

    // 删除某个用户的全部饮食记录（用于导入恢复备份前清空当前账号数据）
    public int deleteByUserId(Long userId) throws SQLException {

        String sql = "DELETE FROM diet_record WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            return ps.executeUpdate();
        }
    }

    // 查询用户最近吃过的食物 ID（按最近食用日期、时间排序，去重，用于添加饮食时优先展示）
    public List<Long> findRecentFoodIds(Long userId, int limit) throws SQLException {

        List<Long> foodIds = new ArrayList<>();
        int safeLimit = Math.max(1, Math.min(limit, 50));

        String sql = "SELECT food_id FROM diet_record WHERE user_id = ? " +
                "GROUP BY food_id " +
                "ORDER BY MAX(record_date) DESC, MAX(record_time) DESC, MAX(id) DESC " +
                "LIMIT ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setInt(2, safeLimit);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    foodIds.add(rs.getLong("food_id"));
                }
            }
        }

        return foodIds;
    }

    // 统计用户某一天摄入的总热量、蛋白质、碳水化合物和脂肪
    public DailyNutritionSummary sumByUserIdAndDate(
            Long userId, java.time.LocalDate recordDate
    ) throws SQLException {

        String sql = "SELECT COUNT(*) AS record_count, " +
                "COALESCE(SUM(calories), 0) AS total_calories, " +
                "COALESCE(SUM(protein), 0) AS total_protein, " +
                "COALESCE(SUM(carbohydrate), 0) AS total_carbohydrate, " +
                "COALESCE(SUM(fat), 0) AS total_fat " +
                "FROM diet_record " +
                "WHERE user_id = ? AND record_date = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(recordDate));

            try (ResultSet rs = ps.executeQuery()) {

                DailyNutritionSummary summary = new DailyNutritionSummary();
                summary.setUserId(userId);
                summary.setRecordDate(recordDate);

                if (rs.next()) {
                    summary.setRecordCount(rs.getInt("record_count"));
                    summary.setTotalCalories(rs.getBigDecimal("total_calories"));
                    summary.setTotalProtein(rs.getBigDecimal("total_protein"));
                    summary.setTotalCarbohydrate(rs.getBigDecimal("total_carbohydrate"));
                    summary.setTotalFat(rs.getBigDecimal("total_fat"));
                }

                return summary;
            }
        }
    }

    // 统计用户某个日期范围内有饮食记录的天数
    public int countDaysByUserIdAndDateRange(
            Long userId, java.time.LocalDate startDate, java.time.LocalDate endDate
    ) throws SQLException {

        String sql = "SELECT COUNT(DISTINCT record_date) AS day_count " +
                "FROM diet_record " +
                "WHERE user_id = ? AND record_date BETWEEN ? AND ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(startDate));
            ps.setDate(3, java.sql.Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("day_count");
                }

                return 0;
            }
        }
    }

    // 统计用户某个日期范围内的总热量（千卡）
    public java.math.BigDecimal sumCaloriesByUserIdAndDateRange(
            Long userId, java.time.LocalDate startDate, java.time.LocalDate endDate
    ) throws SQLException {

        String sql = "SELECT COALESCE(SUM(calories), 0) AS total_calories " +
                "FROM diet_record " +
                "WHERE user_id = ? AND record_date BETWEEN ? AND ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(startDate));
            ps.setDate(3, java.sql.Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getBigDecimal("total_calories");
                }

                return java.math.BigDecimal.ZERO;
            }
        }
    }

    // 按天汇总日期范围内的摄入热量（千卡），返回 日期 -> 总热量
    public java.util.Map<java.time.LocalDate, java.math.BigDecimal> findDailyCaloriesByUserIdAndDateRange(
            Long userId, java.time.LocalDate startDate, java.time.LocalDate endDate
    ) throws SQLException {

        java.util.Map<java.time.LocalDate, java.math.BigDecimal> calorieMap = new java.util.LinkedHashMap<>();

        String sql = "SELECT record_date, SUM(calories) AS total_calories " +
                "FROM diet_record " +
                "WHERE user_id = ? AND record_date BETWEEN ? AND ? " +
                "GROUP BY record_date ORDER BY record_date";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(startDate));
            ps.setDate(3, java.sql.Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    calorieMap.put(
                            rs.getDate("record_date").toLocalDate(),
                            rs.getBigDecimal("total_calories"));
                }
            }
        }

        return calorieMap;
    }

    // 将结果集当前行映射为 DietRecord 对象
    private DietRecord mapRow(ResultSet rs) throws SQLException {

        DietRecord record = new DietRecord();

        record.setId(rs.getLong("id"));
        record.setUserId(rs.getLong("user_id"));
        record.setFoodId(rs.getLong("food_id"));
        record.setMealType(rs.getString("meal_type"));
        record.setFoodWeight(rs.getBigDecimal("food_weight"));
        record.setCalories(rs.getBigDecimal("calories"));
        record.setProtein(rs.getBigDecimal("protein"));
        record.setCarbohydrate(rs.getBigDecimal("carbohydrate"));
        record.setFat(rs.getBigDecimal("fat"));
        record.setRecordDate(rs.getDate("record_date").toLocalDate());

        java.sql.Time recordTime = rs.getTime("record_time");
        if (recordTime != null) {
            record.setRecordTime(recordTime.toLocalTime());
        }

        return record;
    }

}
