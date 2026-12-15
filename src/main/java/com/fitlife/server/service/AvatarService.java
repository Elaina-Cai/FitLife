package com.fitlife.server.service;

import com.fitlife.dao.UserDAO;
import com.fitlife.entity.User;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 自定义头像服务：把用户选择的本地图片居中裁剪为正方形并缩放到 256x256 PNG，
 * 保存到本机用户目录（~/.fitlife/avatars），user.avatar 中记录 "custom:文件名"。
 * 头像文件放在磁盘而不是数据库，避免大字段拖慢用户查询；不同用户、不同次上传文件名唯一。
 */
public class AvatarService {

    public static final String CUSTOM_PREFIX = "custom:";
    public static final int AVATAR_SIZE = 256;
    public static final long MAX_FILE_BYTES = 5L * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS =
            new HashSet<>(Arrays.asList("png", "jpg", "jpeg", "gif", "bmp"));

    private final UserDAO userDAO = new UserDAO();

    // 自定义头像的存放目录
    public static Path avatarDir() {
        return Paths.get(System.getProperty("user.home"), ".fitlife", "avatars");
    }

    // 根据 user.avatar 的值解析出自定义头像文件路径，非自定义头像返回 null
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
     * 保存用户自定义头像：校验图片格式与大小，居中裁剪为正方形并缩放后保存为 PNG，
     * 更新 user.avatar 并清理该用户之前上传的旧头像文件，返回新的 avatar 值。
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

        BufferedImage avatarImage = cropAndScale(sourceImage, AVATAR_SIZE);

        Path dir = avatarDir();
        Files.createDirectories(dir);
        String fileName = "u" + userId + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")) + ".png";
        Path target = dir.resolve(fileName);
        if (!ImageIO.write(avatarImage, "png", target.toFile())) {
            throw new IOException("头像写入失败！");
        }

        User user = userDAO.findById(userId);
        String oldAvatar = user == null ? null : user.getAvatar();

        if (!userDAO.updateAvatar(userId, CUSTOM_PREFIX + fileName)) {
            Files.deleteIfExists(target);
            throw new SQLException("头像保存失败！");
        }

        // 保存成功后清理旧的自定义头像文件
        deleteOldCustomFile(oldAvatar);
        return CUSTOM_PREFIX + fileName;
    }

    // 恢复默认头像：清空 user.avatar 并删除之前上传的自定义头像文件
    public boolean resetAvatar(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        User user = userDAO.findById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在！");
        }

        boolean updated = userDAO.updateAvatar(userId, null);
        if (updated) {
            deleteOldCustomFile(user.getAvatar());
        }
        return updated;
    }

    // 居中裁剪为正方形并缩放到指定边长
    private BufferedImage cropAndScale(BufferedImage source, int size) {

        int width = source.getWidth();
        int height = source.getHeight();
        int side = Math.min(width, height);
        int startX = (width - side) / 2;
        int startY = (height - side) / 2;

        BufferedImage target = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(source, 0, 0, size, size,
                    startX, startY, startX + side, startY + side, null);
        } finally {
            g.dispose();
        }
        return target;
    }

    // 删除旧的自定义头像文件（失败不影响主流程）
    private void deleteOldCustomFile(String oldAvatar) {
        Path oldFile = resolveCustomFile(oldAvatar);
        if (oldFile != null) {
            try {
                Files.deleteIfExists(oldFile);
            } catch (IOException ignored) {
                // 旧文件清理失败不影响新头像使用
            }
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
