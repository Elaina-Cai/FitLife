package com.fitlife.dao;

import com.fitlife.entity.BodyMetric;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class BodyMetricDAO {

    // 查询用户某段日期内的身体指标（按日期升序）
    public List<BodyMetric> findByUserIdAndDateRange(
            Long userId,
            LocalDate startDate,
            LocalDate endDate
    ) throws SQLException {

        String sql = "SELECT * FROM body_metric " +
                "WHERE user_id = ? AND record_date BETWEEN ? AND ? " +
                "ORDER BY record_date ASC";

        List<BodyMetric> metricList = new ArrayList<>();

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setDate(2, Date.valueOf(startDate));
            ps.setDate(3, Date.valueOf(endDate));

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    metricList.add(mapRow(rs));
                }
            }
        }

        return metricList;
    }

    // 查询用户的全部身体指标（按日期升序，用于备份导出）
    public List<BodyMetric> findAllByUserId(Long userId) throws SQLException {

        String sql = "SELECT * FROM body_metric WHERE user_id = ? ORDER BY record_date ASC";

        List<BodyMetric> metricList = new ArrayList<>();

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    metricList.add(mapRow(rs));
                }
            }
        }

        return metricList;
    }

    // 删除某个用户的全部身体指标（导入恢复备份前清空当前账号数据）
    public int deleteByUserId(Long userId) throws SQLException {

        String sql = "DELETE FROM body_metric WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            return ps.executeUpdate();
        }
    }

    // 查询用户最近一条身体指标
    public BodyMetric findLatestByUserId(Long userId) throws SQLException {

        String sql = "SELECT * FROM body_metric " +
                "WHERE user_id = ? ORDER BY record_date DESC LIMIT 1";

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

    // 新增或更新某天的身体指标（同一用户同一天只保留一条）
    public boolean upsert(BodyMetric metric) throws SQLException {

        String sql = "INSERT INTO body_metric (user_id, record_date, weight, body_fat) " +
                "VALUES (?, ?, ?, ?) AS new " +
                "ON DUPLICATE KEY UPDATE " +
                "weight = COALESCE(new.weight, body_metric.weight), " +
                "body_fat = COALESCE(new.body_fat, body_metric.body_fat)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, metric.getUserId());
            ps.setDate(2, Date.valueOf(metric.getRecordDate()));

            if (metric.getWeight() == null) {
                ps.setNull(3, Types.DECIMAL);
            } else {
                ps.setBigDecimal(3, metric.getWeight());
            }

            if (metric.getBodyFat() == null) {
                ps.setNull(4, Types.DECIMAL);
            } else {
                ps.setBigDecimal(4, metric.getBodyFat());
            }

            return ps.executeUpdate() > 0;
        }
    }

    // 将结果集当前行映射为 BodyMetric 对象
    private BodyMetric mapRow(ResultSet rs) throws SQLException {

        BodyMetric metric = new BodyMetric();

        metric.setId(rs.getLong("id"));
        metric.setUserId(rs.getLong("user_id"));

        Date recordDate = rs.getDate("record_date");
        if (recordDate != null) {
            metric.setRecordDate(recordDate.toLocalDate());
        }

        metric.setWeight(rs.getBigDecimal("weight"));
        metric.setBodyFat(rs.getBigDecimal("body_fat"));

        Timestamp createTime = rs.getTimestamp("create_time");
        if (createTime != null) {
            metric.setCreateTime(createTime.toLocalDateTime());
        }

        return metric;
    }
}
