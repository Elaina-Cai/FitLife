package com.fitlife.dao;

import com.fitlife.entity.AiConfig;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

/**
 * AI 模型配置数据访问对象，对应 ai_config 表。
 */
public class AiConfigDAO {

    // 按用户查询 AI 配置，没有配置返回 null
    public AiConfig findByUserId(Long userId) throws SQLException {

        String sql = "SELECT id, user_id, base_url, api_key, model, create_time, update_time "
                + "FROM ai_config WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
                return null;
            }
        }
    }

    // 新增或更新 AI 配置（每个用户只保留一条）
    public boolean upsert(AiConfig config) throws SQLException {

        String sql = "INSERT INTO ai_config (user_id, base_url, api_key, model) "
                + "VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE base_url = VALUES(base_url), "
                + "api_key = VALUES(api_key), model = VALUES(model)";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, config.getUserId());
            ps.setString(2, config.getBaseUrl());
            ps.setString(3, config.getApiKey());
            ps.setString(4, config.getModel());

            return ps.executeUpdate() > 0;
        }
    }

    // 仅更新 API Key（用于把旧版明文 Key 自动升级为加密存储）
    public boolean updateApiKey(Long userId, String encryptedApiKey) throws SQLException {

        String sql = "UPDATE ai_config SET api_key = ? WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, encryptedApiKey);
            ps.setLong(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    // 清除用户的 AI 配置
    public boolean deleteByUserId(Long userId) throws SQLException {

        String sql = "DELETE FROM ai_config WHERE user_id = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, userId);
            return ps.executeUpdate() > 0;
        }
    }

    // 结果集映射为 AiConfig 对象
    private AiConfig mapRow(ResultSet rs) throws SQLException {

        AiConfig config = new AiConfig();
        config.setId(rs.getLong("id"));
        config.setUserId(rs.getLong("user_id"));
        config.setBaseUrl(rs.getString("base_url"));
        config.setApiKey(rs.getString("api_key"));
        config.setModel(rs.getString("model"));

        Timestamp createTime = rs.getTimestamp("create_time");
        if (createTime != null) {
            config.setCreateTime(createTime.toLocalDateTime());
        }
        Timestamp updateTime = rs.getTimestamp("update_time");
        if (updateTime != null) {
            config.setUpdateTime(updateTime.toLocalDateTime());
        }
        return config;
    }
}
