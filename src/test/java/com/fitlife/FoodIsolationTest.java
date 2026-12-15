package com.fitlife;

import com.fitlife.dao.FoodDAO;
import com.fitlife.entity.Food;
import com.fitlife.server.service.FoodImageService;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 食物按账号隔离 + 自定义食物图片自测：
 * 使用 testuser（id=1）与另一个账号（id=9）验证内置食物共享、自定义食物仅本人可见、
 * 同名校验按账号隔离、图片裁剪缩放保存与清理，测试结束后删除全部测试数据。
 */
public class FoodIsolationTest {

    private static final Long USER_A = 1L;
    private static final Long USER_B = 9L;

    public static void main(String[] args) throws Exception {

        FoodDAO foodDAO = new FoodDAO();
        FoodImageService imageService = new FoodImageService();

        Path tempDir = Files.createTempDirectory("fitlife-food-test");
        Long foodA = null;
        Long foodB = null;
        String imageA = null;
        String imageB = null;

        try {
            // 1. 内置食物对所有账号可见（以测试前各自可见数量为基线，兼容账号已有自定义食物的情况）
            List<Food> visibleA = foodDAO.findVisible(USER_A);
            List<Food> visibleB = foodDAO.findVisible(USER_B);
            long builtinCount = visibleA.stream().filter(f -> f.getUserId() == null).count();
            int baseA = visibleA.size();
            int baseB = visibleB.size();
            check(builtinCount >= 8, "内置食物数量：" + builtinCount);
            check(visibleB.stream().filter(f -> f.getUserId() == null).count() == builtinCount,
                    "两个账号看到的内置食物数量一致");
            System.out.println("测试前可见数量：A=" + baseA + "，B=" + baseB);

            // 2. 自定义食物图片：800x400（左右各 80px 红/蓝，中间绿色），裁剪后应为 16:10 的中间绿色区域
            File source = new File(tempDir.toFile(), "food-800x400.png");
            writeImage(source, 800, 400);

            imageA = imageService.saveCustomImage(USER_A, source);
            check(imageA.startsWith(FoodImageService.CUSTOM_PREFIX), "返回自定义图片标识：" + imageA);
            Path imageFile = FoodImageService.resolveCustomFile(imageA);
            check(imageFile != null && Files.isRegularFile(imageFile), "图片文件已写入：" + imageFile);

            BufferedImage saved = ImageIO.read(imageFile.toFile());
            check(saved != null && saved.getWidth() == FoodImageService.IMAGE_WIDTH
                    && saved.getHeight() == FoodImageService.IMAGE_HEIGHT, "图片已裁剪缩放为 768x480");
            int corner = saved.getRGB(5, 5);
            int r = (corner >> 16) & 0xFF;
            int g = (corner >> 8) & 0xFF;
            int b = corner & 0xFF;
            check(g > r + 40 && g > b + 40,
                    "超出 16:10 的左右边缘被裁掉（角落为绿色），实际 RGB=" + r + "," + g + "," + b);

            // 3. 用户 A 新增自定义食物（带自定义图片）
            String name = "隔离测试食物" + System.currentTimeMillis();
            Food customA = new Food();
            customA.setFoodName(name);
            customA.setCategory("其他");
            customA.setUnit("100g");
            customA.setCalories(new BigDecimal("123"));
            customA.setProtein(new BigDecimal("10"));
            customA.setCarbohydrate(new BigDecimal("15"));
            customA.setFat(new BigDecimal("4"));
            customA.setImageName(imageA);
            customA.setUserId(USER_A);
            check(foodDAO.insert(customA), "用户 A 添加自定义食物成功");

            for (Food item : foodDAO.findVisible(USER_A)) {
                if (name.equals(item.getFoodName())) {
                    foodA = item.getId();
                    check(USER_A.equals(item.getUserId()), "查询到的食物归属用户 A");
                    check(imageA.equals(item.getImageName()), "查询到的食物保留自定义图片名");
                }
            }
            check(foodA != null, "用户 A 可见列表中能找到自己添加的食物");
            check(foodDAO.findVisible(USER_A).size() == baseA + 1, "用户 A 可见食物数量 +1");
            check(foodDAO.findVisible(USER_B).size() == baseB, "用户 B 可见食物数量不变");
            check(foodDAO.findVisible(USER_B).stream().noneMatch(f -> name.equals(f.getFoodName())),
                    "用户 B 看不到用户 A 添加的食物");

            // 4. 同名校验按账号隔离
            check(foodDAO.findByName(name, USER_A) != null, "用户 A 重复添加同名食物会被拦截");
            check(foodDAO.findByName(name, USER_B) == null, "用户 B 仍可添加同名食物（不受用户 A 影响）");
            check(foodDAO.findByName("鸡胸肉", USER_A) != null && foodDAO.findByName("鸡胸肉", USER_B) != null,
                    "内置食物对两个账号都参与重名校验");

            // 5. 用户 B 添加同名自定义食物，两边各自只看到自己的一条
            File sourceB = new File(tempDir.toFile(), "food-b.png");
            writeImage(sourceB, 400, 400);
            imageB = imageService.saveCustomImage(USER_B, sourceB);
            Food customB = new Food();
            customB.setFoodName(name);
            customB.setCategory("其他");
            customB.setUnit("100g");
            customB.setCalories(new BigDecimal("200"));
            customB.setProtein(new BigDecimal("5"));
            customB.setCarbohydrate(new BigDecimal("20"));
            customB.setFat(new BigDecimal("8"));
            customB.setImageName(imageB);
            customB.setUserId(USER_B);
            check(foodDAO.insert(customB), "用户 B 添加同名自定义食物成功");

            for (Food item : foodDAO.findVisible(USER_B)) {
                if (name.equals(item.getFoodName())) {
                    foodB = item.getId();
                }
            }
            check(foodB != null && !foodB.equals(foodA), "两个账号的同名食物是不同记录");
            check(foodDAO.findVisible(USER_A).stream().filter(f -> name.equals(f.getFoodName())).count() == 1,
                    "用户 A 只看到自己的 1 条同名食物");
            check(foodDAO.findVisible(USER_B).stream().filter(f -> name.equals(f.getFoodName())).count() == 1,
                    "用户 B 只看到自己的 1 条同名食物");

            // 6. 图片校验
            File txt = new File(tempDir.toFile(), "note.txt");
            Files.writeString(txt.toPath(), "hello");
            expectIllegal(() -> imageService.saveCustomImage(USER_A, txt), "仅支持 PNG、JPG、JPEG、GIF、BMP");
            File fake = new File(tempDir.toFile(), "fake.png");
            Files.writeString(fake.toPath(), "not an image");
            expectIllegal(() -> imageService.saveCustomImage(USER_A, fake), "无法识别该图片文件");
            File big = new File(tempDir.toFile(), "big.png");
            try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(big, "rw")) {
                raf.setLength(FoodImageService.MAX_FILE_BYTES + 1);
            }
            expectIllegal(() -> imageService.saveCustomImage(USER_A, big), "图片大小不能超过 5 MB");
            expectIllegal(() -> imageService.saveCustomImage(USER_A, new File(tempDir.toFile(), "none.png")),
                    "请选择要上传的图片文件");

            // 7. 路径安全
            check(FoodImageService.resolveCustomFile("food-chicken.png") == null, "内置图片不解析为自定义文件");
            check(FoodImageService.resolveCustomFile("custom:../x.png") == null, "带 .. 的文件名被拒绝");
            check(FoodImageService.resolveCustomFile("custom:a/b.png") == null, "带路径分隔符的文件名被拒绝");

        } finally {
            if (foodA != null) {
                foodDAO.deleteById(foodA);
            }
            if (foodB != null) {
                foodDAO.deleteById(foodB);
            }
            FoodImageService.deleteCustomImage(imageA);
            FoodImageService.deleteCustomImage(imageB);
            deleteQuietly(tempDir);
        }

        // 清理后确认恢复原状
        List<Food> afterA = foodDAO.findVisible(USER_A);
        List<Food> afterB = foodDAO.findVisible(USER_B);
        check(afterA.stream().noneMatch(f -> f.getFoodName() != null && f.getFoodName().startsWith("隔离测试食物")),
                "测试结束后用户 A 看不到测试食物");
        check(afterB.stream().noneMatch(f -> f.getFoodName() != null && f.getFoodName().startsWith("隔离测试食物")),
                "测试结束后用户 B 看不到测试食物");
        if (imageA != null) {
            Path f = FoodImageService.resolveCustomFile(imageA);
            check(f == null || !Files.exists(f), "测试结束后自定义图片文件已清理");
        }

        System.out.println("FoodIsolationTest 全部通过");
    }

    // 生成 800x400 测试图片：左右各 80px 红/蓝，中间绿色（居中裁剪后应只剩绿色）
    private static void writeImage(File file, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(new Color(220, 40, 40));
            g.fillRect(0, 0, 80, height);
            g.setColor(new Color(40, 170, 80));
            g.fillRect(80, 0, width - 160, height);
            g.setColor(new Color(40, 80, 220));
            g.fillRect(width - 80, 0, 80, height);
        } finally {
            g.dispose();
        }
        ImageIO.write(image, "png", file);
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
                    "非法食物图片提示：" + e.getMessage());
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
