package com.fitlife.service;

import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.Map;

/**
 * 数据备份与恢复服务（客户端）：导出内容与导入恢复都由服务端生成/校验，
 * 客户端只负责选择本地文件并保存或上传 JSON 内容。
 */
public class BackupService {

    // 导出当前账号的数据到 JSON 文件，返回导出内容摘要
    public String exportBackup(Long userId, File targetFile) throws Exception {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }
        if (targetFile == null) {
            throw new IllegalArgumentException("请选择备份文件的保存位置！");
        }
        Map<String, Object> result = ApiClient.get("/api/backup/export");
        String content = ApiJson.str(result.get("content"));
        Files.writeString(targetFile.toPath(), content == null ? "" : content, StandardCharsets.UTF_8);
        String summary = ApiJson.str(result.get("summary"));
        return summary == null ? "" : summary;
    }

    // 从 JSON 备份文件恢复当前账号的数据（会覆盖当前账号已有数据），返回导入结果摘要
    public String importBackup(Long userId, File sourceFile) throws Exception {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }
        if (sourceFile == null || !sourceFile.isFile()) {
            throw new IllegalArgumentException("请选择要导入的备份文件！");
        }
        String json = Files.readString(sourceFile.toPath(), StandardCharsets.UTF_8);
        Map<String, Object> result;
        try {
            result = ApiClient.postRawJson("/api/backup/import", json);
        } catch (SQLException e) {
            throw e;
        }
        String summary = ApiJson.str(result.get("summary"));
        return summary == null ? "" : summary;
    }
}
