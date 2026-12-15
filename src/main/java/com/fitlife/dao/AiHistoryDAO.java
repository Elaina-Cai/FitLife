package com.fitlife.dao;

import com.fitlife.entity.AiHistory;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 分析历史数据访问对象，对应 ai_history 表。
 */
public class AiHistoryDAO {

    // 新增一条 AI 分析历史记录
    public boolean insert(AiHistory history) throws SQLException {

        String sql = "INSERT INTO ai_history (user_id, analysis_type, model, content) "
                + "VALUES (?, ?, ?, ?)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, history.getUserId());
            ps.setString(2, history.getAnalysisType());
            ps.setString(3, history.getModel());
            ps.setString(4, history.getContent());

            return ps.executeUpdate() > 0;
        }
    }

    // 查询某个用户最近的分析历史（按时间倒序）
    public List<AiHistory> findRecentByUserId(Long userId, int limit) throws SQLException {

        List<AiHistory> historyList = new ArrayList<>();
        int safeLimit = Math.max(1, Math.min(limit, 100));

        String sql = "SELECT id, user_id, analysis_type, model, content, create_time "
                + "FROM ai_history WHERE user_id = ? "
                + "ORDER BY create_time DESC, id DESC LIMIT ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setInt(2, safeLimit);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    historyList.add(mapRow(rs));
                }
            }
        }

        return historyList;
    }

    // 删除某条历史记录（只能删除自己的记录）
    public boolean deleteByIdAndUserId(Long id, Long userId) throws SQLException {

        String sql = "DELETE FROM ai_history WHERE id = ? AND user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);
            ps.setLong(2, userId);

            return ps.executeUpdate() > 0;
        }
    }

    // 将结果集当前行映射为 AiHistory 对象
    private AiHistory mapRow(ResultSet rs) throws SQLException {

        AiHistory history = new AiHistory();
        history.setId(rs.getLong("id"));
        history.setUserId(rs.getLong("user_id"));
        history.setAnalysisType(rs.getString("analysis_type"));
        history.setModel(rs.getString("model"));
        history.setContent(rs.getString("content"));

        Timestamp createTime = rs.getTimestamp("create_time");
        if (createTime != null) {
            history.setCreateTime(createTime.toLocalDateTime());
        }
        return history;
    }
}
