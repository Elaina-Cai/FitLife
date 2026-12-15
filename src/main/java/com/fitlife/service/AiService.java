package com.fitlife.service;

import com.fitlife.remote.ApiClient;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 模型接口服务（客户端）：检索可用模型由服务端代为请求模型接口，
 * 避免在客户端直接暴露 API Key，也便于服务端统一处理超时与错误提示。
 */
public class AiService {

    // 一键检索接口下可用的模型列表
    public List<String> fetchModels(String baseUrl, String apiKey) throws Exception {
        String normalized = AiConfigService.normalizeBaseUrl(baseUrl);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("baseUrl", normalized);
        body.put("apiKey", apiKey);
        Map<String, Object> result = ApiClient.post("/api/ai/models", body, ApiClient.MODELS_TIMEOUT);
        List<String> models = new ArrayList<>();
        Object raw = result.get("models");
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                if (item != null) {
                    models.add(String.valueOf(item));
                }
            }
        }
        if (models.isEmpty()) {
            throw new IOException("未找到可用模型，请确认接口地址与 API Key 是否正确！");
        }
        return models;
    }
}
