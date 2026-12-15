
package com.fitlife.dao;

import com.fitlife.entity.FitnessGoal;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;

public class FitnessGoalDAO {

    // 根据用户 ID 查询健身目标
    public FitnessGoal findByUserId(Long userId) throws SQLException {

        String sql = "SELECT * FROM fitness_goal WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }

        return null;
    }

    // 新增健身目标
    public boolean insert(FitnessGoal goal) throws SQLException {

        String sql = "INSERT INTO fitness_goal " +
                "(user_id, goal_name, start_date, end_date, goal_type, target_weight, " +
                "weekly_exercise_days, daily_exercise_minutes, " +
                "daily_calories_goal, daily_protein_goal, " +
                "daily_carbohydrate_goal, daily_fat_goal) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, goal.getUserId());
            ps.setString(2, goal.getGoalName());

            if (goal.getStartDate() == null) {
                ps.setNull(3, Types.DATE);
            } else {
                ps.setDate(3, Date.valueOf(goal.getStartDate()));
            }

            if (goal.getEndDate() == null) {
                ps.setNull(4, Types.DATE);
            } else {
                ps.setDate(4, Date.valueOf(goal.getEndDate()));
            }

            ps.setString(5, goal.getGoalType());
            if (goal.getTargetWeight() == null) {
                ps.setNull(6, Types.DECIMAL);
            } else {
                ps.setBigDecimal(6, goal.getTargetWeight());
            }

            ps.setInt(7, goal.getWeeklyExerciseDays());
            ps.setInt(8, goal.getDailyExerciseMinutes());
            ps.setBigDecimal(9, goal.getDailyCaloriesGoal());
            ps.setBigDecimal(10, goal.getDailyProteinGoal());
            ps.setBigDecimal(11, goal.getDailyCarbohydrateGoal());
            ps.setBigDecimal(12, goal.getDailyFatGoal());

            return ps.executeUpdate() > 0;
        }
    }

    // 修改健身目标（每个用户一条目标记录）
    public boolean update(FitnessGoal goal) throws SQLException {

        String sql = "UPDATE fitness_goal " +
                "SET goal_name = ?, start_date = ?, end_date = ?, " +
                "goal_type = ?, target_weight = ?, " +
                "weekly_exercise_days = ?, daily_exercise_minutes = ?, " +
                "daily_calories_goal = ?, daily_protein_goal = ?, " +
                "daily_carbohydrate_goal = ?, daily_fat_goal = ? " +
                "WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, goal.getGoalName());

            if (goal.getStartDate() == null) {
                ps.setNull(2, Types.DATE);
            } else {
                ps.setDate(2, Date.valueOf(goal.getStartDate()));
            }

            if (goal.getEndDate() == null) {
                ps.setNull(3, Types.DATE);
            } else {
                ps.setDate(3, Date.valueOf(goal.getEndDate()));
            }

            ps.setString(4, goal.getGoalType());
            if (goal.getTargetWeight() == null) {
                ps.setNull(5, Types.DECIMAL);
            } else {
                ps.setBigDecimal(5, goal.getTargetWeight());
            }

            ps.setInt(6, goal.getWeeklyExerciseDays());
            ps.setInt(7, goal.getDailyExerciseMinutes());
            ps.setBigDecimal(8, goal.getDailyCaloriesGoal());
            ps.setBigDecimal(9, goal.getDailyProteinGoal());
            ps.setBigDecimal(10, goal.getDailyCarbohydrateGoal());
            ps.setBigDecimal(11, goal.getDailyFatGoal());
            ps.setLong(12, goal.getUserId());

            return ps.executeUpdate() > 0;
        }
    }

    // 删除某个用户的健身目标（导入恢复备份前清空当前账号数据）
    public int deleteByUserId(Long userId) throws SQLException {

        String sql = "DELETE FROM fitness_goal WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            return ps.executeUpdate();
        }
    }

    // 将结果集当前行映射为 FitnessGoal 对象
    private FitnessGoal mapRow(ResultSet rs) throws SQLException {

        FitnessGoal goal = new FitnessGoal();

        goal.setId(rs.getLong("id"));
        goal.setUserId(rs.getLong("user_id"));
        goal.setGoalName(rs.getString("goal_name"));

        Date startDate = rs.getDate("start_date");
        if (startDate != null) {
            goal.setStartDate(startDate.toLocalDate());
        }

        Date endDate = rs.getDate("end_date");
        if (endDate != null) {
            goal.setEndDate(endDate.toLocalDate());
        }

        goal.setGoalType(rs.getString("goal_type"));
        goal.setTargetWeight(rs.getBigDecimal("target_weight"));
        goal.setWeeklyExerciseDays(rs.getInt("weekly_exercise_days"));
        goal.setDailyExerciseMinutes(rs.getInt("daily_exercise_minutes"));
        goal.setDailyCaloriesGoal(rs.getBigDecimal("daily_calories_goal"));
        goal.setDailyProteinGoal(rs.getBigDecimal("daily_protein_goal"));
        goal.setDailyCarbohydrateGoal(rs.getBigDecimal("daily_carbohydrate_goal"));
        goal.setDailyFatGoal(rs.getBigDecimal("daily_fat_goal"));

        Timestamp createTime = rs.getTimestamp("create_time");
        if (createTime != null) {
            goal.setCreateTime(createTime.toLocalDateTime());
        }

        Timestamp updateTime = rs.getTimestamp("update_time");
        if (updateTime != null) {
            goal.setUpdateTime(updateTime.toLocalDateTime());
        }

        return goal;
    }

}
