package com.fitlife.server.service;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 自定义食物图片服务：把用户为自定义食物选择的本地图片居中裁剪为 16:10 横图
 * 并缩放到 768x480 PNG，保存到本机用户目录（~/.fitlife/foods），
 * food.image_name 中记录 "custom:文件名"（内置食物仍保存 classpath 资源文件名）。
 */
public class FoodImageService {

    public static final String CUSTOM_PREFIX = "custom:";
    public static final int IMAGE_WIDTH = 768;
    public static final int IMAGE_HEIGHT = 480;
    public static final long MAX_FILE_BYTES = 5L * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS =
            new HashSet<>(Arrays.asList("png", "jpg", "jpeg", "gif", "bmp"));

    // 自定义食物图片的存放目录
    public static Path imageDir() {
        return Paths.get(System.getProperty("user.home"), ".fitlife", "foods");
    }

    // 根据 food.image_name 的值解析出自定义图片路径，非自定义图片返回 null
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

    // 删除自定义图片文件（内置资源或删除失败时忽略）
    public static void deleteCustomImage(String imageName) {
        Path file = resolveCustomFile(imageName);
        if (file != null) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException ignored) {
                // 清理失败不影响主流程
            }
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
     * 保存自定义食物图片：校验格式与大小，居中裁剪为 16:10 并缩放后保存为 PNG，
     * 返回 "custom:文件名" 供写入 food.image_name。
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

        BufferedImage foodImage = cropAndScale(sourceImage, IMAGE_WIDTH, IMAGE_HEIGHT);

        Path dir = imageDir();
        Files.createDirectories(dir);
        String fileName = "u" + userId + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")) + ".png";
        Path target = dir.resolve(fileName);
        if (!ImageIO.write(foodImage, "png", target.toFile())) {
            throw new IOException("图片写入失败！");
        }
        return CUSTOM_PREFIX + fileName;
    }

    // 按目标宽高比居中裁剪并缩放到目标尺寸
    private BufferedImage cropAndScale(BufferedImage source, int targetWidth, int targetHeight) {

        int width = source.getWidth();
        int height = source.getHeight();
        double targetRatio = (double) targetWidth / targetHeight;
        double sourceRatio = (double) width / height;

        int cropWidth;
        int cropHeight;
        if (sourceRatio > targetRatio) {
            cropHeight = height;
            cropWidth = (int) Math.round(height * targetRatio);
        } else {
            cropWidth = width;
            cropHeight = (int) Math.round(width / targetRatio);
        }
        cropWidth = Math.max(1, Math.min(cropWidth, width));
        cropHeight = Math.max(1, Math.min(cropHeight, height));

        int startX = (width - cropWidth) / 2;
        int startY = (height - cropHeight) / 2;

        BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(source, 0, 0, targetWidth, targetHeight,
                    startX, startY, startX + cropWidth, startY + cropHeight, null);
        } finally {
            g.dispose();
        }
        return target;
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
