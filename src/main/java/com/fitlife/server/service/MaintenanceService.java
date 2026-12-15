package com.fitlife.server.service;

import com.fitlife.util.DBUtil;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;

/**
 * 启动维护服务：清理本机 ~/.fitlife/avatars 与 ~/.fitlife/foods 中
 * 未被数据库引用的自定义图片文件（例如程序异常退出、数据库回滚留下的孤儿文件）。
 */
public class MaintenanceService {

    // 清理未被引用的图片文件，返回删除的文件数量；数据库不可用时跳过清理
    public int cleanupOrphanImages() {

        Set<String> usedAvatars = new HashSet<>();
        Set<String> usedFoods = new HashSet<>();

        try (Connection conn = DBUtil.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT avatar FROM user WHERE avatar LIKE 'custom:%'");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String name = fileNameOf(rs.getString(1));
                    if (name != null) {
                        usedAvatars.add(name);
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT image_name FROM food WHERE image_name LIKE 'custom:%'");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String name = fileNameOf(rs.getString(1));
                    if (name != null) {
                        usedFoods.add(name);
                    }
                }
            }
        } catch (SQLException e) {
            // 数据库不可用时不影响启动，跳过清理
            return 0;
        }

        int deleted = cleanupDir(AvatarService.avatarDir(), usedAvatars);
        deleted += cleanupDir(FoodImageService.imageDir(), usedFoods);
        return deleted;
    }

    // 删除目录中未被引用的普通文件
    private int cleanupDir(Path dir, Set<String> usedFileNames) {

        if (dir == null || !Files.isDirectory(dir)) {
            return 0;
        }
        int deleted = 0;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path file : stream) {
                if (!Files.isRegularFile(file)) {
                    continue;
                }
                String name = file.getFileName().toString();
                if (!usedFileNames.contains(name)) {
                    try {
                        Files.deleteIfExists(file);
                        deleted++;
                    } catch (IOException ignored) {
                        // 单个文件删除失败不影响其余清理
                    }
                }
            }
        } catch (IOException ignored) {
            // 目录读取失败时跳过
        }
        return deleted;
    }

    // 从 "custom:文件名" 中取出文件名，非法值返回 null
    private String fileNameOf(String value) {

        if (value == null || !value.startsWith("custom:")) {
            return null;
        }
        String name = value.substring("custom:".length()).trim();
        if (name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains("..")) {
            return null;
        }
        return name;
    }
}
