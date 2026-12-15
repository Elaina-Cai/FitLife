package com.fitlife.service;

import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;
import com.fitlife.util.JsonUtil;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * AI 分析服务（客户端）：数据快照、提示词组装与模型调用全部在服务端完成，
 * 客户端负责发起请求并把服务端流式返回的增量片段实时回调给界面。
 */
public class AiAnalysisService {

    public static final String TYPE_ALL = "综合评估";
    public static final String TYPE_DIET = "饮食优化";
    public static final String TYPE_EXERCISE = "运动计划";
    public static final List<String> ANALYSIS_TYPES =
            Arrays.asList(TYPE_ALL, TYPE_DIET, TYPE_EXERCISE);

    // 获取服务端整理好的用户数据快照（用于页面左侧预览）
    public String buildDataSummary(Long userId) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/ai/summary");
        String summary = ApiJson.str(result.get("summary"));
        return summary == null ? "" : summary;
    }

    // 一次性分析（非流式）
    public String analyze(Long userId, String analysisType) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("analysisType", analysisType);
        Map<String, Object> result = ApiClient.post("/api/ai/analyze", body, ApiClient.AI_TIMEOUT);
        String content = ApiJson.str(result.get("content"));
        return content == null ? "" : content;
    }

    /**
     * 流式分析：服务端把模型增量以 NDJSON 逐行推送（{"delta":"..."}），
     * 每收到一段就通过 onDelta 回调，最后返回完整内容。
     */
    public String analyzeStream(Long userId, String analysisType, Consumer<String> onDelta) throws Exception {

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("analysisType", analysisType);

        HttpResponse<InputStream> response = ApiClient.postForStream(
                "/api/ai/analyze/stream", body, ApiClient.AI_TIMEOUT);

        StringBuilder full = new StringBuilder();
        String content = null;
        try (InputStream input = response.body();
             BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                Map<String, Object> message;
                try {
                    message = JsonUtil.parseObject(trimmed);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                String error = ApiJson.str(message.get("error"));
                if (error != null && !error.isEmpty()) {
                    throw new IOException(error);
                }
                String delta = ApiJson.str(message.get("delta"));
                if (delta != null && !delta.isEmpty()) {
                    full.append(delta);
                    if (onDelta != null) {
                        onDelta.accept(delta);
                    }
                }
                if (Boolean.TRUE.equals(message.get("done"))) {
                    content = ApiJson.str(message.get("content"));
                    break;
                }
            }
        }
        if (content == null) {
            content = full.toString();
        }
        return content;
    }
}
