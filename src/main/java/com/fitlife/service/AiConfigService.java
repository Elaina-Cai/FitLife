package com.fitlife.service;

import com.fitlife.entity.AiConfig;
import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AI 模型配置服务（客户端）：配置的校验、加密存储与读取解密都在服务端完成，
 * 客户端通过 HTTP 读写当前账号的配置。
 */
public class AiConfigService {

    // 查询用户的 AI 配置，没有配置返回 null
    public AiConfig getConfig(Long userId) throws SQLException {
        return ApiJson.aiConfigFromMap(ApiJson.asMap(ApiClient.get("/api/ai/config").get("config")));
    }

    // 保存 AI 配置（每个用户一条，重复保存会覆盖）
    public boolean saveConfig(Long userId, String baseUrl, String apiKey, String model) throws SQLException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("baseUrl", baseUrl);
        body.put("apiKey", apiKey);
        body.put("model", model);
        return Boolean.TRUE.equals(ApiClient.post("/api/ai/config", body).get("success"));
    }

    // 清除用户的 AI 配置
    public boolean clearConfig(Long userId) throws SQLException {
        return Boolean.TRUE.equals(ApiClient.delete("/api/ai/config").get("success"));
    }

    /**
     * 规范化接口地址：去掉首尾空格与末尾的 /，去掉误填的 /chat/completions、/models 后缀，
     * 并校验必须以 http:// 或 https:// 开头（与服务端规则一致，便于界面即时提示）。
     */
    public static String normalizeBaseUrl(String baseUrl) {

        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("请填写 API 请求地址！");
        }

        String url = baseUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        if (url.endsWith("/chat/completions")) {
            url = url.substring(0, url.length() - "/chat/completions".length());
        } else if (url.endsWith("/models")) {
            url = url.substring(0, url.length() - "/models".length());
        }
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }

        if (url.equals("http:") || url.equals("https:") || url.equals("http:/") || url.equals("https:/")) {
            throw new IllegalArgumentException("接口地址不完整！");
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new IllegalArgumentException("接口地址需以 http:// 或 https:// 开头！");
        }
        if (url.contains(" ")) {
            throw new IllegalArgumentException("接口地址不能包含空格！");
        }
        return url;
    }
}
