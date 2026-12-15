package com.fitlife.server.service;

import com.fitlife.dao.AiConfigDAO;
import com.fitlife.entity.AiConfig;
import com.fitlife.util.CryptoUtil;

import java.sql.SQLException;

/**
 * AI 模型配置服务：校验、规范化接口地址并保存到 ai_config 表。
 * API Key 使用 AES-GCM 加密后存储，读取时自动解密并兼容升级旧版明文数据。
 */
public class AiConfigService {

    private AiConfigDAO aiConfigDAO = new AiConfigDAO();

    // 查询用户的 AI 配置，没有配置返回 null；API Key 返回解密后的明文
    public AiConfig getConfig(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        AiConfig config = aiConfigDAO.findByUserId(userId);
        if (config == null) {
            return null;
        }

        String storedKey = config.getApiKey();
        if (storedKey == null || storedKey.trim().isEmpty()) {
            return config;
        }

        if (CryptoUtil.isEncrypted(storedKey)) {
            config.setApiKey(CryptoUtil.decrypt(storedKey));
        } else {
            // 旧版明文 Key：读取时自动升级为密文存储，返回给调用方的仍是明文
            try {
                aiConfigDAO.updateApiKey(userId, CryptoUtil.encrypt(storedKey));
            } catch (SQLException e) {
                // 升级失败不影响本次读取
                e.printStackTrace();
            }
        }
        return config;
    }

    // 保存 AI 配置（每个用户一条，重复保存会覆盖）
    public boolean saveConfig(
            Long userId,
            String baseUrl,
            String apiKey,
            String model
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        String normalizedUrl = normalizeBaseUrl(baseUrl);
        if (normalizedUrl.length() > 255) {
            throw new IllegalArgumentException("接口地址不能超过 255 个字符！");
        }

        String normalizedKey = apiKey == null ? "" : apiKey.trim();
        if (normalizedKey.length() > 255) {
            throw new IllegalArgumentException("API Key 不能超过 255 个字符！");
        }

        String normalizedModel = model == null ? "" : model.trim();
        if (normalizedModel.length() > 100) {
            throw new IllegalArgumentException("模型名称不能超过 100 个字符！");
        }

        AiConfig config = new AiConfig();
        config.setUserId(userId);
        config.setBaseUrl(normalizedUrl);
        // API Key 加密后入库，避免数据库中被直接看到明文
        config.setApiKey(normalizedKey.isEmpty() ? null : CryptoUtil.encrypt(normalizedKey));
        config.setModel(normalizedModel.isEmpty() ? null : normalizedModel);

        return aiConfigDAO.upsert(config);
    }

    // 清除用户的 AI 配置
    public boolean clearConfig(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return aiConfigDAO.deleteByUserId(userId);
    }

    /**
     * 规范化接口地址：去掉首尾空格与末尾的 /，去掉误填的 /chat/completions、/models 后缀，
     * 并校验必须以 http:// 或 https:// 开头。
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
