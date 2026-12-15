
package com.fitlife.dao;

import com.fitlife.entity.FitnessGoal;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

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
                "(user_id, weekly_exercise_days, daily_exercise_minutes, " +
                "daily_calories_goal, daily_protein_goal, " +
                "daily_carbohydrate_goal, daily_fat_goal) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, goal.getUserId());
            ps.setInt(2, goal.getWeeklyExerciseDays());
            ps.setInt(3, goal.getDailyExerciseMinutes());
            ps.setBigDecimal(4, goal.getDailyCaloriesGoal());
            ps.setBigDecimal(5, goal.getDailyProteinGoal());
            ps.setBigDecimal(6, goal.getDailyCarbohydrateGoal());
            ps.setBigDecimal(7, goal.getDailyFatGoal());

            return ps.executeUpdate() > 0;
        }
    }

    // 修改健身目标（每个用户一条目标记录）
    public boolean update(FitnessGoal goal) throws SQLException {

        String sql = "UPDATE fitness_goal " +
                "SET weekly_exercise_days = ?, daily_exercise_minutes = ?, " +
                "daily_calories_goal = ?, daily_protein_goal = ?, " +
                "daily_carbohydrate_goal = ?, daily_fat_goal = ? " +
                "WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, goal.getWeeklyExerciseDays());
            ps.setInt(2, goal.getDailyExerciseMinutes());
            ps.setBigDecimal(3, goal.getDailyCaloriesGoal());
            ps.setBigDecimal(4, goal.getDailyProteinGoal());
            ps.setBigDecimal(5, goal.getDailyCarbohydrateGoal());
            ps.setBigDecimal(6, goal.getDailyFatGoal());
            ps.setLong(7, goal.getUserId());

            return ps.executeUpdate() > 0;
        }
    }

    // 将结果集当前行映射为 FitnessGoal 对象
    private FitnessGoal mapRow(ResultSet rs) throws SQLException {

        FitnessGoal goal = new FitnessGoal();

        goal.setId(rs.getLong("id"));
        goal.setUserId(rs.getLong("user_id"));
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
