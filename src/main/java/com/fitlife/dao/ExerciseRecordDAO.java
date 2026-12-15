
package com.fitlife.dao;

import com.fitlife.entity.ExerciseRecord;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class ExerciseRecordDAO {

    /**
     * 添加一条运动记录
     */
    public boolean add(ExerciseRecord record) {

        String sql = "INSERT INTO exercise_record " +
                "(user_id, exercise_name, exercise_type, duration, " +
                "exercise_date, remark) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt =
                     conn.prepareStatement(sql)) {

            pstmt.setLong(1, record.getUserId());
            pstmt.setString(2, record.getExerciseName());
            pstmt.setString(3, record.getExerciseType());
            pstmt.setInt(4, record.getDuration());
            pstmt.setDate(5,
                    Date.valueOf(record.getExerciseDate()));
            pstmt.setString(6, record.getRemark());

            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 根据用户 ID 查询运动记录
     */
    public List<ExerciseRecord> findByUserId(Long userId) {

        List<ExerciseRecord> records = new ArrayList<>();

        String sql = "SELECT * FROM exercise_record " +
                "WHERE user_id = ? " +
                "ORDER BY exercise_date DESC, id DESC";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt =
                     conn.prepareStatement(sql)) {

            pstmt.setLong(1, userId);

            try (ResultSet rs = pstmt.executeQuery()) {

                while (rs.next()) {

                    ExerciseRecord record =
                            new ExerciseRecord();

                    record.setId(rs.getLong("id"));
                    record.setUserId(rs.getLong("user_id"));
                    record.setExerciseName(
                            rs.getString("exercise_name"));
                    record.setExerciseType(
                            rs.getString("exercise_type"));
                    record.setDuration(
                            rs.getInt("duration"));

                    Date exerciseDate =
                            rs.getDate("exercise_date");

                    if (exerciseDate != null) {
                        record.setExerciseDate(
                                exerciseDate.toLocalDate());
                    }

                    record.setRemark(rs.getString("remark"));

                    Timestamp createTime =
                            rs.getTimestamp("create_time");

                    if (createTime != null) {
                        record.setCreateTime(
                                createTime.toLocalDateTime());
                    }

                    records.add(record);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return records;
    }

    /**
     * 根据记录 ID 删除运动记录
     */
    public boolean deleteById(Long id) {

        String sql = "DELETE FROM exercise_record WHERE id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement pstmt =
                     conn.prepareStatement(sql)) {

            pstmt.setLong(1, id);

            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}
