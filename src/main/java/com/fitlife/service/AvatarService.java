package com.fitlife.service;

import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 自定义头像服务（客户端）：选择本地图片后校验并上传到服务端，由服务端裁剪保存，
 * 再下载到本机缓存目录（~/.fitlife/avatars）用于界面展示；user.avatar 记录 "custom:文件名"。
 */
public class AvatarService {

    public static final String CUSTOM_PREFIX = "custom:";
    public static final int AVATAR_SIZE = 256;
    public static final long MAX_FILE_BYTES = 5L * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS =
            new HashSet<>(Arrays.asList("png", "jpg", "jpeg", "gif", "bmp"));

    // 自定义头像的本机缓存目录
    public static Path avatarDir() {
        return Paths.get(System.getProperty("user.home"), ".fitlife", "avatars");
    }

    // 根据 user.avatar 的值解析出自定义头像缓存文件路径，非自定义头像返回 null
    public static Path resolveCustomFile(String avatar) {
        if (avatar == null || !avatar.trim().startsWith(CUSTOM_PREFIX)) {
            return null;
        }
        String fileName = avatar.trim().substring(CUSTOM_PREFIX.length());
        if (fileName.isEmpty() || fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) {
            return null;
        }
        return avatarDir().resolve(fileName);
    }

    /**
     * 保存用户自定义头像：本地校验格式与大小后上传到服务端保存并更新 user.avatar，
     * 同时下载到本机缓存，返回新的 avatar 值。
     */
    public String saveCustomAvatar(Long userId, File source) throws IOException, SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }
        if (source == null || !source.isFile()) {
            throw new IllegalArgumentException("请选择要上传的图片文件！");
        }

        String extension = extensionOf(source.getName());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("仅支持 PNG、JPG、JPEG、GIF、BMP 格式的图片！");
        }
        if (source.length() > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("图片大小不能超过 5 MB！");
        }

        BufferedImage sourceImage;
        try {
            sourceImage = ImageIO.read(source);
        } catch (IOException e) {
            throw new IllegalArgumentException("图片读取失败，请更换一张图片！");
        }
        if (sourceImage == null || sourceImage.getWidth() <= 0 || sourceImage.getHeight() <= 0) {
            throw new IllegalArgumentException("无法识别该图片文件，请更换一张 PNG/JPG 等常见格式图片！");
        }

        Map<String, Object> result = ApiClient.uploadImage(
                "/api/avatar?name=" + URLEncoder.encode(source.getName(), StandardCharsets.UTF_8), source);
        String avatar = ApiJson.str(result.get("avatar"));
        if (avatar == null || !avatar.startsWith(CUSTOM_PREFIX)) {
            throw new SQLException("头像保存失败！");
        }
        // 下载到本机缓存，供界面直接读取；下载失败不影响头像已保存的结果
        ensureCached(avatar);
        return avatar;
    }

    // 恢复默认头像：服务端清空 user.avatar 并删除之前上传的自定义头像文件
    public boolean resetAvatar(Long userId) throws SQLException {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }
        boolean success = Boolean.TRUE.equals(ApiClient.delete("/api/avatar").get("success"));
        if (success) {
            clearLocalCache(userId);
        }
        return success;
    }

    // 确保自定义头像已下载到本机缓存（缺失时尝试从服务端下载，失败静默忽略）
    public static void ensureCached(String avatar) {
        Path file = resolveCustomFile(avatar);
        if (file == null || Files.isRegularFile(file)) {
            return;
        }
        String fileName = file.getFileName().toString();
        try {
            byte[] bytes = ApiClient.getBytes("/api/avatar/" + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
            Files.createDirectories(avatarDir());
            Files.write(file, bytes);
        } catch (Exception ignored) {
            // 下载失败时界面回退到默认头像
        }
    }

    // 清理本机缓存中该用户的头像文件
    private void clearLocalCache(Long userId) {
        Path dir = avatarDir();
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
            stream.filter(path -> path.getFileName().toString().startsWith("u" + userId + "_"))
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                            // 单个缓存文件清理失败不影响主流程
                        }
                    });
        } catch (IOException ignored) {
            // 目录读取失败时忽略
        }
    }

    // 取文件扩展名（小写）
    private String extensionOf(String fileName) {
        int index = fileName == null ? -1 : fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(index + 1).toLowerCase();
    }
}
