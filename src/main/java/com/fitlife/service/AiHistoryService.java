package com.fitlife.service;

import com.fitlife.entity.AiHistory;
import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * AI 分析历史服务（客户端）：通过 HTTP 查询与删除当前账号的分析历史。
 */
public class AiHistoryService {

    // 查询某个用户最近的分析历史
    public List<AiHistory> getRecent(Long userId, int limit) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/ai/history",
                ApiClient.query("limit", String.valueOf(limit)));
        List<AiHistory> histories = new ArrayList<>();
        for (Map<String, Object> item : ApiJson.asMapList(result.get("history"))) {
            histories.add(ApiJson.aiHistoryFromMap(item));
        }
        return histories;
    }

    // 删除某条历史记录（只能删除自己的记录）
    public boolean delete(Long id, Long userId) throws SQLException {
        return Boolean.TRUE.equals(ApiClient.delete("/api/ai/history/" + id).get("success"));
    }
}
