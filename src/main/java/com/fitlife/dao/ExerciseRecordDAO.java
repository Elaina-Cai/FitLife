
package com.fitlife.dao;

import com.fitlife.entity.ExerciseRecord;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ExerciseRecordDAO {

    // 新增一条运动记录
    public boolean insert(ExerciseRecord record) throws SQLException {

        String sql = "INSERT INTO exercise_record " +
                "(user_id, exercise_name, exercise_type, duration, met, calories, " +
                "exercise_date, remark) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, record.getUserId());
            ps.setString(2, record.getExerciseName());
            ps.setString(3, record.getExerciseType());
            ps.setInt(4, record.getDuration());
            ps.setBigDecimal(5, record.getMet());
            ps.setBigDecimal(6, record.getCalories());
            ps.setDate(7, java.sql.Date.valueOf(record.getExerciseDate()));
            ps.setString(8, record.getRemark());

            return ps.executeUpdate() > 0;
        }
    }

    // 根据用户 ID 和日期查询运动记录
    public List<ExerciseRecord> findByUserIdAndDate(
            Long userId, java.time.LocalDate exerciseDate
    ) throws SQLException {

        List<ExerciseRecord> recordList = new ArrayList<>();

        String sql = "SELECT * FROM exercise_record " +
                "WHERE user_id = ? AND exercise_date = ? " +
                "ORDER BY id";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(exerciseDate));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    recordList.add(mapRow(rs));
                }
            }
        }

        return recordList;
    }

    // 根据用户 ID 和日期范围查询运动记录
    public List<ExerciseRecord> findByUserIdAndDateRange(
            Long userId, java.time.LocalDate startDate, java.time.LocalDate endDate
    ) throws SQLException {

        List<ExerciseRecord> recordList = new ArrayList<>();

        String sql = "SELECT * FROM exercise_record " +
                "WHERE user_id = ? AND exercise_date BETWEEN ? AND ? " +
                "ORDER BY exercise_date, id";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(startDate));
            ps.setDate(3, java.sql.Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    recordList.add(mapRow(rs));
                }
            }
        }

        return recordList;
    }

    // 根据用户 ID 查询该用户的全部运动记录
    public List<ExerciseRecord> findByUserId(Long userId) throws SQLException {

        List<ExerciseRecord> recordList = new ArrayList<>();

        String sql = "SELECT * FROM exercise_record " +
                "WHERE user_id = ? " +
                "ORDER BY exercise_date DESC, id DESC";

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

    // 修改一条运动记录（只能修改自己的记录）
    public boolean update(ExerciseRecord record) throws SQLException {

        String sql = "UPDATE exercise_record " +
                "SET exercise_name = ?, exercise_type = ?, duration = ?, " +
                "met = ?, calories = ?, exercise_date = ?, remark = ? " +
                "WHERE id = ? AND user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, record.getExerciseName());
            ps.setString(2, record.getExerciseType());
            ps.setInt(3, record.getDuration());
            ps.setBigDecimal(4, record.getMet());
            ps.setBigDecimal(5, record.getCalories());
            ps.setDate(6, java.sql.Date.valueOf(record.getExerciseDate()));
            ps.setString(7, record.getRemark());
            ps.setLong(8, record.getId());
            ps.setLong(9, record.getUserId());

            return ps.executeUpdate() > 0;
        }
    }

    // 根据记录 ID 和用户 ID 删除运动记录（防止删除别人的记录）
    public boolean deleteByIdAndUserId(Long id, Long userId) throws SQLException {

        String sql = "DELETE FROM exercise_record WHERE id = ? AND user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);
            ps.setLong(2, userId);

            return ps.executeUpdate() > 0;
        }
    }

    // 删除某个用户的全部运动记录（导入恢复备份前清空当前账号数据）
    public int deleteByUserId(Long userId) throws SQLException {

        String sql = "DELETE FROM exercise_record WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            return ps.executeUpdate();
        }
    }

    // 统计用户某一天的运动总时长（分钟）
    public int sumDurationByUserIdAndDate(
            Long userId, java.time.LocalDate exerciseDate
    ) throws SQLException {

        String sql = "SELECT COALESCE(SUM(duration), 0) AS total_duration " +
                "FROM exercise_record " +
                "WHERE user_id = ? AND exercise_date = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(exerciseDate));

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("total_duration");
                }

                return 0;
            }
        }
    }

    // 统计用户某个日期范围内的运动总时长（分钟）
    public int sumDurationByUserIdAndDateRange(
            Long userId, java.time.LocalDate startDate, java.time.LocalDate endDate
    ) throws SQLException {

        String sql = "SELECT COALESCE(SUM(duration), 0) AS total_duration " +
                "FROM exercise_record " +
                "WHERE user_id = ? AND exercise_date BETWEEN ? AND ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(startDate));
            ps.setDate(3, java.sql.Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("total_duration");
                }

                return 0;
            }
        }
    }

    // 统计用户某个日期范围内的运动次数
    public int countByUserIdAndDateRange(
            Long userId, java.time.LocalDate startDate, java.time.LocalDate endDate
    ) throws SQLException {

        String sql = "SELECT COUNT(*) AS record_count " +
                "FROM exercise_record " +
                "WHERE user_id = ? AND exercise_date BETWEEN ? AND ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(startDate));
            ps.setDate(3, java.sql.Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("record_count");
                }

                return 0;
            }
        }
    }

    // 查询用户有运动记录的日期（去重，按日期倒序，用于连续打卡统计）
    public List<java.time.LocalDate> findExerciseDatesByUserId(Long userId) throws SQLException {

        List<java.time.LocalDate> dateList = new ArrayList<>();

        String sql = "SELECT DISTINCT exercise_date FROM exercise_record " +
                "WHERE user_id = ? " +
                "ORDER BY exercise_date DESC";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    dateList.add(rs.getDate("exercise_date").toLocalDate());
                }
            }
        }

        return dateList;
    }

    // 按天汇总日期范围内的运动时长（分钟），返回 日期 -> 总时长
    public java.util.Map<java.time.LocalDate, Integer> findDailyDurationByUserIdAndDateRange(
            Long userId, java.time.LocalDate startDate, java.time.LocalDate endDate
    ) throws SQLException {

        java.util.Map<java.time.LocalDate, Integer> durationMap = new java.util.LinkedHashMap<>();

        String sql = "SELECT exercise_date, SUM(duration) AS total_duration " +
                "FROM exercise_record " +
                "WHERE user_id = ? AND exercise_date BETWEEN ? AND ? " +
                "GROUP BY exercise_date ORDER BY exercise_date";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(startDate));
            ps.setDate(3, java.sql.Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    durationMap.put(
                            rs.getDate("exercise_date").toLocalDate(),
                            rs.getInt("total_duration"));
                }
            }
        }

        return durationMap;
    }

    // 统计用户某一天的运动消耗（千卡），没有可计算的记录时返回 null
    public java.math.BigDecimal sumCaloriesByUserIdAndDate(
            Long userId, java.time.LocalDate exerciseDate
    ) throws SQLException {

        String sql = "SELECT SUM(calories) AS total_calories " +
                "FROM exercise_record " +
                "WHERE user_id = ? AND exercise_date = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(exerciseDate));

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getBigDecimal("total_calories");
                }

                return null;
            }
        }
    }

    // 统计用户某个日期范围内的运动消耗（千卡），没有可计算的记录时返回 null
    public java.math.BigDecimal sumCaloriesByUserIdAndDateRange(
            Long userId, java.time.LocalDate startDate, java.time.LocalDate endDate
    ) throws SQLException {

        String sql = "SELECT SUM(calories) AS total_calories " +
                "FROM exercise_record " +
                "WHERE user_id = ? AND exercise_date BETWEEN ? AND ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(startDate));
            ps.setDate(3, java.sql.Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getBigDecimal("total_calories");
                }

                return null;
            }
        }
    }

    // 将结果集当前行映射为 ExerciseRecord 对象
    private ExerciseRecord mapRow(ResultSet rs) throws SQLException {

        ExerciseRecord record = new ExerciseRecord();

        record.setId(rs.getLong("id"));
        record.setUserId(rs.getLong("user_id"));
        record.setExerciseName(rs.getString("exercise_name"));
        record.setExerciseType(rs.getString("exercise_type"));
        record.setDuration(rs.getInt("duration"));
        record.setMet(rs.getBigDecimal("met"));
        record.setCalories(rs.getBigDecimal("calories"));
        record.setExerciseDate(rs.getDate("exercise_date").toLocalDate());
        record.setRemark(rs.getString("remark"));

        return record;
    }

}
