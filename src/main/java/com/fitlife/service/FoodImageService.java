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
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 自定义食物图片服务（客户端）：本地校验图片后上传到服务端裁剪保存，
 * 再下载到本机缓存目录（~/.fitlife/foods）用于界面展示；image_name 记录 "custom:文件名"。
 */
public class FoodImageService {

    public static final String CUSTOM_PREFIX = "custom:";
    public static final int IMAGE_WIDTH = 768;
    public static final int IMAGE_HEIGHT = 480;
    public static final long MAX_FILE_BYTES = 5L * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS =
            new HashSet<>(Arrays.asList("png", "jpg", "jpeg", "gif", "bmp"));

    // 自定义食物图片的本机缓存目录
    public static Path imageDir() {
        return Paths.get(System.getProperty("user.home"), ".fitlife", "foods");
    }

    // 根据 food.image_name 的值解析出自定义图片缓存路径，非自定义图片返回 null
    public static Path resolveCustomFile(String imageName) {
        if (imageName == null || !imageName.trim().startsWith(CUSTOM_PREFIX)) {
            return null;
        }
        String fileName = imageName.trim().substring(CUSTOM_PREFIX.length());
        if (fileName.isEmpty() || fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) {
            return null;
        }
        return imageDir().resolve(fileName);
    }

    // 判断图片名是否为自定义图片
    public static boolean isCustom(String imageName) {
        return imageName != null && imageName.trim().startsWith(CUSTOM_PREFIX);
    }

    // 删除自定义图片：通知服务端删除原图并清理本机缓存（失败时忽略）
    public static void deleteCustomImage(String imageName) {
        Path file = resolveCustomFile(imageName);
        if (file == null) {
            return;
        }
        String fileName = file.getFileName().toString();
        try {
            ApiClient.delete("/api/food-images/" + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // 服务端删除失败不影响本机缓存清理
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // 清理失败不影响主流程
        }
    }

    /**
     * 校验待上传图片：文件存在、扩展名在允许范围内、大小不超过 5 MB。
     * 不合法时抛出带中文提示的 IllegalArgumentException。
     */
    public static void validateImageFile(File source) {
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
    }

    /**
     * 保存自定义食物图片：校验后上传到服务端裁剪保存为 16:10 PNG，
     * 下载到本机缓存并返回 "custom:文件名" 供写入 food.image_name。
     */
    public String saveCustomImage(Long userId, File source) throws IOException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }
        validateImageFile(source);

        BufferedImage sourceImage;
        try {
            sourceImage = ImageIO.read(source);
        } catch (IOException e) {
            throw new IllegalArgumentException("图片读取失败，请更换一张图片！");
        }
        if (sourceImage == null || sourceImage.getWidth() <= 0 || sourceImage.getHeight() <= 0) {
            throw new IllegalArgumentException("无法识别该图片文件，请更换一张 PNG/JPG 等常见格式图片！");
        }

        Map<String, Object> result;
        try {
            result = ApiClient.uploadImage(
                    "/api/food-images?name=" + URLEncoder.encode(source.getName(), StandardCharsets.UTF_8), source);
        } catch (java.sql.SQLException e) {
            throw new IOException(e.getMessage(), e);
        }
        String imageName = ApiJson.str(result.get("imageName"));
        if (imageName == null || !imageName.startsWith(CUSTOM_PREFIX)) {
            throw new IOException("图片写入失败！");
        }
        ensureCached(imageName);
        return imageName;
    }

    // 确保自定义食物图片已下载到本机缓存（缺失时尝试从服务端下载，失败静默忽略）
    public static void ensureCached(String imageName) {
        Path file = resolveCustomFile(imageName);
        if (file == null || Files.isRegularFile(file)) {
            return;
        }
        String fileName = file.getFileName().toString();
        try {
            byte[] bytes = ApiClient.getBytes("/api/food-images/" + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
            Files.createDirectories(imageDir());
            Files.write(file, bytes);
        } catch (Exception ignored) {
            // 下载失败时界面显示占位图标
        }
    }

    // 取文件扩展名（小写）
    private static String extensionOf(String fileName) {
        int index = fileName == null ? -1 : fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(index + 1).toLowerCase();
    }
}
