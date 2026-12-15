package com.fitlife;

import com.fitlife.dao.UserDAO;
import com.fitlife.entity.User;
import com.fitlife.server.service.AvatarService;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 自定义头像自测：使用 testuser（id=1）验证居中裁剪、缩放、文件保存、旧头像清理、
 * 恢复默认头像以及格式/大小/内容非法时的中文提示，测试结束后恢复 testuser 原头像。
 */
public class AvatarServiceTest {

    private static final Long USER_ID = 1L;

    public static void main(String[] args) throws Exception {

        UserDAO userDAO = new UserDAO();
        AvatarService avatarService = new AvatarService();

        User before = userDAO.findById(USER_ID);
        String originalAvatar = before == null ? null : before.getAvatar();
        System.out.println("测试前头像：" + originalAvatar);

        Path tempDir = Files.createTempDirectory("fitlife-avatar-test");
        try {
            // 1. 准备一张 300x100 的横图：左红、中绿、右蓝，居中裁剪后应取到中间的绿色
            File horizontal = new File(tempDir.toFile(), "horizontal.png");
            writeImage(horizontal, 300, 100, true);

            String first = avatarService.saveCustomAvatar(USER_ID, horizontal);
            check(first != null && first.startsWith(AvatarService.CUSTOM_PREFIX),
                    "保存后返回自定义头像标识：" + first);

            Path firstFile = AvatarService.resolveCustomFile(first);
            check(firstFile != null && Files.isRegularFile(firstFile), "自定义头像文件已写入磁盘：" + firstFile);

            BufferedImage saved = ImageIO.read(firstFile.toFile());
            check(saved != null && saved.getWidth() == AvatarService.AVATAR_SIZE
                    && saved.getHeight() == AvatarService.AVATAR_SIZE, "头像已缩放为 256x256");

            int rgb = saved.getRGB(128, 128);
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            check(g > r + 40 && g > b + 40, "横图居中裁剪取中间区域（绿色），实际 RGB=" + r + "," + g + "," + b);

            User afterFirst = userDAO.findById(USER_ID);
            check(first.equals(afterFirst.getAvatar()), "user.avatar 已更新为：" + afterFirst.getAvatar());

            // 2. 再换一张正方形图片，旧的自定义头像文件应被清理
            File square = new File(tempDir.toFile(), "square.jpg");
            writeImage(square, 200, 200, false);
            String second = avatarService.saveCustomAvatar(USER_ID, square);
            Path secondFile = AvatarService.resolveCustomFile(second);
            check(secondFile != null && Files.isRegularFile(secondFile), "第二张头像已保存：" + secondFile);
            check(!Files.exists(firstFile), "旧的自定义头像文件已删除");

            // 3. 恢复默认头像：user.avatar 清空且自定义文件被删除
            check(avatarService.resetAvatar(USER_ID), "恢复默认头像成功");
            User afterReset = userDAO.findById(USER_ID);
            check(afterReset.getAvatar() == null, "恢复默认后 user.avatar 为 null");
            check(!Files.exists(secondFile), "恢复默认后自定义头像文件已删除");

            // 4. 非法文件校验
            File txt = new File(tempDir.toFile(), "note.txt");
            Files.writeString(txt.toPath(), "hello");
            expectIllegal(() -> avatarService.saveCustomAvatar(USER_ID, txt), "仅支持 PNG、JPG、JPEG、GIF、BMP");

            File fakePng = new File(tempDir.toFile(), "fake.png");
            Files.writeString(fakePng.toPath(), "this is not an image");
            expectIllegal(() -> avatarService.saveCustomAvatar(USER_ID, fakePng), "无法识别该图片文件");

            File bigPng = new File(tempDir.toFile(), "big.png");
            try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(bigPng, "rw")) {
                raf.setLength(AvatarService.MAX_FILE_BYTES + 1);
            }
            expectIllegal(() -> avatarService.saveCustomAvatar(USER_ID, bigPng), "图片大小不能超过 5 MB");

            expectIllegal(() -> avatarService.saveCustomAvatar(USER_ID, new File(tempDir.toFile(), "none.png")),
                    "请选择要上传的图片文件");

            // 5. 路径安全：非自定义标识或带路径穿越的文件名不能解析出文件
            check(AvatarService.resolveCustomFile("avatar-elaina.png") == null, "内置头像不解析为自定义文件");
            check(AvatarService.resolveCustomFile("custom:../secret.png") == null, "带 .. 的文件名被拒绝");
            check(AvatarService.resolveCustomFile("custom:a/b.png") == null, "带路径分隔符的文件名被拒绝");

        } finally {
            // 恢复 testuser 原来的头像，并清理本次测试产生的头像文件
            User current = userDAO.findById(USER_ID);
            if (current != null && current.getAvatar() != null
                    && current.getAvatar().startsWith(AvatarService.CUSTOM_PREFIX)) {
                Path file = AvatarService.resolveCustomFile(current.getAvatar());
                if (file != null) {
                    Files.deleteIfExists(file);
                }
            }
            userDAO.updateAvatar(USER_ID, originalAvatar);
            deleteQuietly(tempDir);
        }

        User restored = userDAO.findById(USER_ID);
        check(originalAvatar == null ? restored.getAvatar() == null : originalAvatar.equals(restored.getAvatar()),
                "测试结束后已恢复原头像：" + restored.getAvatar());

        System.out.println("AvatarServiceTest 全部通过");
    }

    // 生成测试图片：horizontal=true 时左红中绿右蓝，否则纯橙色
    private static void writeImage(File file, int width, int height, boolean horizontal) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            if (horizontal) {
                int third = width / 3;
                g.setColor(new Color(220, 40, 40));
                g.fillRect(0, 0, third, height);
                g.setColor(new Color(40, 170, 80));
                g.fillRect(third, 0, width - 2 * third, height);
                g.setColor(new Color(40, 80, 220));
                g.fillRect(width - third, 0, third, height);
            } else {
                g.setColor(new Color(240, 150, 60));
                g.fillRect(0, 0, width, height);
            }
        } finally {
            g.dispose();
        }
        String format = file.getName().endsWith(".jpg") ? "jpg" : "png";
        ImageIO.write(image, format, file);
    }

    private static void deleteQuietly(Path dir) {
        try (java.util.stream.Stream<Path> stream = Files.walk(dir)) {
            stream.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // 忽略清理失败
                }
            });
        } catch (IOException ignored) {
            // 忽略清理失败
        }
    }

    private static void expectIllegal(ThrowingRunnable action, String keyword) throws Exception {
        try {
            action.run();
            throw new AssertionError("期望抛异常：" + keyword);
        } catch (IllegalArgumentException e) {
            check(e.getMessage() != null && e.getMessage().contains(keyword),
                    "非法头像提示：" + e.getMessage());
        }
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError("失败：" + name);
        }
        System.out.println("通过：" + name);
    }
}
