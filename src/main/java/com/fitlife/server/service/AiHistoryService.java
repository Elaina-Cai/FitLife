package com.fitlife.server.service;

import com.fitlife.dao.AiHistoryDAO;
import com.fitlife.entity.AiHistory;

import java.sql.SQLException;
import java.util.List;

/**
 * AI 分析历史服务：保存分析结果、查询最近历史与删除历史记录。
 */
public class AiHistoryService {

    private final AiHistoryDAO aiHistoryDAO = new AiHistoryDAO();

    // 保存一次成功的分析结果（失败不抛异常，避免影响主流程展示）
    public void save(Long userId, String analysisType, String model, String content) {

        if (userId == null || userId <= 0 || content == null || content.trim().isEmpty()) {
            return;
        }
        AiHistory history = new AiHistory();
        history.setUserId(userId);
        history.setAnalysisType(analysisType == null || analysisType.trim().isEmpty()
                ? AiAnalysisService.TYPE_ALL : analysisType.trim());
        history.setModel(model);
        history.setContent(content);
        try {
            aiHistoryDAO.insert(history);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // 查询某个用户最近的分析历史
    public List<AiHistory> getRecent(Long userId, int limit) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }
        return aiHistoryDAO.findRecentByUserId(userId, limit);
    }

    // 删除某条历史记录（只能删除自己的记录）
    public boolean delete(Long id, Long userId) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("历史记录 ID 不合法！");
        }
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }
        return aiHistoryDAO.deleteByIdAndUserId(id, userId);
    }
}
