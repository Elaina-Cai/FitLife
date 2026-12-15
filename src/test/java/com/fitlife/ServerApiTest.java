package com.fitlife;

import com.fitlife.entity.AiConfig;
import com.fitlife.entity.AiHistory;
import com.fitlife.entity.BodyMetric;
import com.fitlife.entity.DailyNutritionSummary;
import com.fitlife.entity.DietRecord;
import com.fitlife.entity.ExerciseRecord;
import com.fitlife.entity.ExerciseTemplate;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.entity.Food;
import com.fitlife.entity.User;
import com.fitlife.remote.ApiClient;
import com.fitlife.server.FitLifeServer;
import com.fitlife.service.AiAnalysisService;
import com.fitlife.service.AiConfigService;
import com.fitlife.service.AiHistoryService;
import com.fitlife.service.AiService;
import com.fitlife.service.AvatarService;
import com.fitlife.service.BackupService;
import com.fitlife.service.BodyMetricService;
import com.fitlife.service.DietService;
import com.fitlife.service.ExerciseMetService;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.ExerciseTemplateService;
import com.fitlife.service.FitnessGoalService;
import com.fitlife.service.FoodImageService;
import com.fitlife.service.FoodService;
import com.fitlife.service.UserService;
import com.fitlife.util.DBUtil;
import com.sun.net.httpserver.HttpServer;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 端到端接口自测：在进程内启动 FitLife 服务端与模拟大模型服务，
 * 客户端全部 Service 通过 HTTP 调用，覆盖登录注册、资料、头像、食物与图片、饮食、运动、
 * 目标、体重、AI 配置/检索/流式分析/历史、备份恢复、账号隔离与未授权访问等全部功能。
 */
public class ServerApiTest {

    private static final LocalDate TODAY = LocalDate.now();
    private static final long SUFFIX = System.currentTimeMillis() % 10000000L;

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        HttpServer mockModel = startMockModelServer();
        HttpServer appServer = FitLifeServer.start(0);
        int port = appServer.getAddress().getPort();
        System.setProperty("fitlife.server.url", "http://127.0.0.1:" + port);

        String usernameA = "apiA" + SUFFIX;
        String usernameB = "apiB" + SUFFIX;
        List<File> tempFiles = new ArrayList<>();
        try {
            // 1. 健康检查（未登录可访问）
            Map<String, Object> health = ApiClient.checkHealth("http://127.0.0.1:" + port);
            check(Boolean.TRUE.equals(health.get("ok")), "健康检查返回 ok=true");

            // 2. 注册 / 登录
            UserService userService = new UserService();
            check(userService.register(usernameA, "123456", "接口测试A"), "注册用户 A");
            check(userService.register(usernameB, "123456", "接口测试B"), "注册用户 B");
            try {
                userService.register(usernameA, "123456", "重复");
                throw new AssertionError("期望重复用户名报错");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("用户名已存在"), "重复注册提示：" + e.getMessage());
            }
            check(userService.login(usernameA, "wrong-password") == null, "错误密码登录返回 null");
            User user = userService.login(usernameA, "123456");
            check(user != null && user.getId() != null && "接口测试A".equals(user.getNickname()), "登录成功返回用户");
            check(ApiClient.getToken() != null && !ApiClient.getToken().isEmpty(), "登录后保存 token");
            long userA = user.getId();

            // 3. 用户资料与密码
            check(userService.updateNickname(userA, "接口测试A改"), "修改昵称");
            check(userService.updateProfile(userA, new BigDecimal("165"), new BigDecimal("52.5"), 20, "女"), "修改资料");
            check(userService.updateWeight(userA, new BigDecimal("53")), "更新体重");
            User profile = userService.getById(userA);
            check("接口测试A改".equals(profile.getNickname())
                    && profile.getWeight().compareTo(new BigDecimal("53")) == 0
                    && profile.getAge() == 20, "读取资料与修改一致");
            try {
                userService.updateProfile(userA, new BigDecimal("10"), new BigDecimal("52"), 20, "女");
                throw new AssertionError("期望身高校验失败");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("身高必须"), "身高校验提示：" + e.getMessage());
            }
            try {
                userService.changePassword(userA, "bad-old", "654321");
                throw new AssertionError("期望原密码错误");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("原密码错误"), "原密码错误提示：" + e.getMessage());
            }
            check(userService.changePassword(userA, "123456", "654321"), "修改密码");
            check(userService.login(usernameA, "123456") == null, "旧密码不能再登录");
            check(userService.login(usernameA, "654321") != null, "新密码可以登录");
            check(userService.changePassword(userA, "654321", "123456"), "密码改回原值");

            // 4. 头像上传 / 下载缓存 / 恢复默认
            File avatarFile = newTempPng(tempFiles, 400, 300);
            AvatarService avatarService = new AvatarService();
            String avatar = avatarService.saveCustomAvatar(userA, avatarFile);
            check(avatar.startsWith("custom:u" + userA + "_") && avatar.endsWith(".png"), "上传头像返回：" + avatar);
            Path avatarCache = AvatarService.resolveCustomFile(avatar);
            check(avatarCache != null && Files.isRegularFile(avatarCache), "头像已下载到本机缓存");
            check(avatar.equals(userService.getById(userA).getAvatar()), "用户头像字段已更新");
            check(avatarService.resetAvatar(userA), "恢复默认头像");
            check(userService.getById(userA).getAvatar() == null, "恢复后 avatar 为空");

            // 5. 食物与自定义图片
            FoodService foodService = new FoodService();
            List<Food> visible = foodService.findVisible(userA);
            check(visible.size() >= 8, "内置食物可见：" + visible.size());
            Food chicken = foodService.findByName("鸡胸肉", userA);
            check(chicken != null && chicken.getUserId() == null, "按名称查询内置食物");

            File foodImageFile = newTempPng(tempFiles, 600, 400);
            FoodImageService foodImageService = new FoodImageService();
            String imageName = foodImageService.saveCustomImage(userA, foodImageFile);
            check(imageName.startsWith("custom:u" + userA + "_"), "上传食物图片返回：" + imageName);
            check(Files.isRegularFile(FoodImageService.resolveCustomFile(imageName)), "食物图片已缓存到本机");

            Food customFood = new Food();
            customFood.setFoodName("测试自定义餐" + SUFFIX);
            customFood.setCategory("主食");
            customFood.setUnit("100g");
            customFood.setCalories(new BigDecimal("150"));
            customFood.setProtein(new BigDecimal("10"));
            customFood.setCarbohydrate(new BigDecimal("20"));
            customFood.setFat(new BigDecimal("5"));
            customFood.setImageName(imageName);
            check(foodService.insert(customFood), "新增自定义食物");
            Food savedFood = foodService.findByName(customFood.getFoodName(), userA);
            check(savedFood != null && savedFood.getUserId().equals(userA), "自定义食物归属当前账号");
            try {
                foodService.insert(customFood);
                throw new AssertionError("期望同名食物报错");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("已存在"), "同名食物提示：" + e.getMessage());
            }
            savedFood.setCalories(new BigDecimal("160"));
            check(foodService.update(savedFood), "修改自定义食物");
            check(foodService.findById(savedFood.getId()).getCalories().compareTo(new BigDecimal("160")) == 0,
                    "修改后的热量已保存");

            // 6. 饮食记录：增删改查、统计、最近食物
            DietService dietService = new DietService();
            check(dietService.addDietRecord(userA, chicken.getId(), "午餐", new BigDecimal("120"), TODAY), "新增饮食记录");
            List<DietRecord> todayRecords = dietService.getByDate(userA, TODAY);
            check(todayRecords.size() == 1, "查询今日饮食记录");
            DietRecord dietRecord = todayRecords.get(0);
            check(dietRecord.getCalories().compareTo(new BigDecimal("0")) > 0, "营养自动计算：热量 " + dietRecord.getCalories());
            DailyNutritionSummary summary = dietService.getDailySummary(userA, TODAY);
            check(summary != null && summary.getTotalCalories().compareTo(BigDecimal.ZERO) > 0, "每日汇总统计");
            check(dietService.getDailyCalories(userA, TODAY).compareTo(BigDecimal.ZERO) > 0, "每日总热量");
            check(dietService.getWeeklyRecordDays(userA, TODAY) >= 1, "本周饮食记录天数");
            check(dietService.getWeeklyCalories(userA, TODAY).compareTo(BigDecimal.ZERO) > 0, "本周摄入热量");
            check(!dietService.getDailyCaloriesRange(userA, TODAY.minusDays(6), TODAY).isEmpty(), "按天汇总热量范围");
            check(dietService.getRecentFoodIds(userA, 10).contains(chicken.getId()), "最近吃过的食物包含鸡胸肉");
            check(dietService.update(dietRecord.getId(), userA, chicken.getId(), "晚餐", new BigDecimal("200"), TODAY), "修改饮食记录");
            check(dietService.getByDate(userA, TODAY).get(0).getMealType().equals("晚餐"), "修改餐次生效");
            try {
                dietService.addDietRecord(userA, chicken.getId(), "早餐", new BigDecimal("6000"), TODAY);
                throw new AssertionError("期望重量超限报错");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("5000"), "重量上限提示：" + e.getMessage());
            }

            // 7. 运动记录：模板、MET、增删改查、统计
            ExerciseTemplateService templateService = new ExerciseTemplateService();
            List<ExerciseTemplate> templates = templateService.getAll();
            check(!templates.isEmpty(), "运动模板列表非空：" + templates.size());
            check(templateService.resolveImage(templates.get(0).getName(), templates.get(0).getCategory()) != null,
                    "运动模板缩略图匹配");
            ExerciseMetService metService = new ExerciseMetService();
            BigDecimal met = metService.getMet("慢跑", "有氧");
            check(met != null && met.compareTo(BigDecimal.ZERO) > 0, "MET 查询：" + met);
            check(metService.calculateCalories(met, new BigDecimal("53"), 30).compareTo(BigDecimal.ZERO) > 0,
                    "消耗计算");
            ExerciseService exerciseService = new ExerciseService();
            check(exerciseService.getCurrentWeight(userA).compareTo(new BigDecimal("53")) == 0, "当前体重取最新指标/资料");
            check(exerciseService.addExerciseRecord(userA, "慢跑", "有氧", 40, TODAY, "接口测试"), "新增运动记录");
            List<ExerciseRecord> exercises = exerciseService.getByDate(userA, TODAY);
            check(exercises.size() == 1 && exercises.get(0).getCalories() != null, "运动记录自动计算消耗");
            ExerciseRecord exercise = exercises.get(0);
            check(exerciseService.getDailyDuration(userA, TODAY) == 40, "每日运动时长");
            check(exerciseService.getWeeklyCount(userA, TODAY) >= 1, "本周运动次数");
            check(exerciseService.getWeeklyDuration(userA, TODAY) >= 40, "本周运动时长");
            check(exerciseService.getWeeklyDurationChange(userA, TODAY) != 0, "本周相对上周时长变化");
            check(exerciseService.getDailyCalories(userA, TODAY) != null, "每日运动消耗");
            check(exerciseService.getStreakDays(userA) >= 1, "连续打卡天数");
            check(!exerciseService.getDailyDurationRange(userA, TODAY.minusDays(6), TODAY).isEmpty(), "按天汇总运动时长");
            check(exerciseService.update(exercise.getId(), userA, "快走", "有氧", 50, TODAY, "修改"), "修改运动记录");
            check(exerciseService.getByDate(userA, TODAY).get(0).getDuration() == 50, "修改后的时长生效");
            check(exerciseService.getAll(userA).size() == 1, "查询全部运动记录");

            // 8. 健身目标
            FitnessGoalService goalService = new FitnessGoalService();
            check(goalService.saveGoal(userA, "减脂计划", TODAY, TODAY.plusDays(60), "减脂",
                    new BigDecimal("50"), 1, 60, new BigDecimal("1500"), new BigDecimal("90"),
                    new BigDecimal("150"), new BigDecimal("45")), "保存健身目标");
            FitnessGoal goal = goalService.getGoal(userA);
            check(goal != null && "减脂计划".equals(goal.getGoalName())
                    && goal.getTargetWeight().compareTo(new BigDecimal("50")) == 0, "读取健身目标");
            check(goalService.isWeeklyExerciseGoalReached(userA, TODAY), "本周运动次数达标判断");
            check(!goalService.isDailyExerciseGoalReached(userA, TODAY), "每日运动时长未达标判断");

            // 9. 体重 / 体脂率
            BodyMetricService bodyMetricService = new BodyMetricService();
            check(bodyMetricService.saveMetric(userA, TODAY, new BigDecimal("52.8"), new BigDecimal("23.5")), "保存今日体重");
            check(bodyMetricService.saveMetric(userA, TODAY.minusDays(1), new BigDecimal("53.2"), null), "保存昨日体重");
            BodyMetric latest = bodyMetricService.getLatest(userA);
            check(latest != null && latest.getWeight().compareTo(new BigDecimal("52.8")) == 0, "查询最近体重");
            check(bodyMetricService.getRange(userA, TODAY.minusDays(6), TODAY).size() == 2, "查询体重范围");
            check(bodyMetricService.getWeightChange(userA).compareTo(new BigDecimal("-0.4")) == 0,
                    "最近两次体重变化：" + bodyMetricService.getWeightChange(userA));

            // 10. AI 配置、模型检索、快照、分析、流式分析、历史
            AiConfigService aiConfigService = new AiConfigService();
            String mockBase = "http://127.0.0.1:" + mockModel.getAddress().getPort() + "/v1";
            check(aiConfigService.saveConfig(userA, mockBase + "/", "sk-test-key", "mock-model"), "保存 AI 配置");
            AiConfig config = aiConfigService.getConfig(userA);
            check(config != null && mockBase.equals(config.getBaseUrl())
                    && "sk-test-key".equals(config.getApiKey()) && "mock-model".equals(config.getModel()),
                    "读取 AI 配置（地址规范化 + Key 解密）");
            AiService aiService = new AiService();
            List<String> models = aiService.fetchModels(mockBase, "sk-test-key");
            check(models.contains("mock-model"), "检索可用模型：" + models);
            AiAnalysisService analysisService = new AiAnalysisService();
            String snapshot = analysisService.buildDataSummary(userA);
            check(snapshot.contains("【用户资料】") && snapshot.contains("【今日饮食") && snapshot.contains("【健身目标】"),
                    "数据快照包含各板块");
            String answer = analysisService.analyze(userA, AiAnalysisService.TYPE_DIET);
            check(answer.contains("模拟建议"), "非流式分析返回：" + answer);
            List<String> deltas = new ArrayList<>();
            String streamAnswer = analysisService.analyzeStream(userA, AiAnalysisService.TYPE_EXERCISE, deltas::add);
            check(streamAnswer.contains("模拟建议") && deltas.size() >= 2
                    && streamAnswer.equals(String.join("", deltas)), "流式分析增量拼接正确：" + deltas);
            AiHistoryService historyService = new AiHistoryService();
            List<AiHistory> histories = historyService.getRecent(userA, 10);
            check(histories.size() >= 2, "分析历史已保存：" + histories.size());
            check(historyService.delete(histories.get(0).getId(), userA), "删除一条分析历史");
            check(historyService.getRecent(userA, 10).size() == histories.size() - 1, "历史删除后数量减少");
            check(aiConfigService.clearConfig(userA), "清除 AI 配置");
            check(aiConfigService.getConfig(userA) == null, "清除后配置为空");
            try {
                analysisService.analyze(userA, AiAnalysisService.TYPE_ALL);
                throw new AssertionError("期望未配置模型提示");
            } catch (Exception e) {
                check(e.getMessage().contains("AI 模型设置"), "未配置模型提示：" + e.getMessage());
            }

            // 11. 备份导出与导入恢复
            BackupService backupService = new BackupService();
            File backupFile = new File(Files.createTempDirectory("fitlife-backup-test").toFile(),
                    "backup.json");
            tempFiles.add(backupFile);
            String exportSummary = backupService.exportBackup(userA, backupFile);
            check(exportSummary.contains("饮食记录") && exportSummary.contains("运动记录"), "导出摘要：" + exportSummary);
            String backupJson = Files.readString(backupFile.toPath(), StandardCharsets.UTF_8);
            check(backupJson.contains("\"app\":\"FitLife\"") && backupJson.contains("测试自定义餐"),
                    "备份文件包含应用标识与自定义食物");
            check(dietService.delete(dietRecord.getId(), userA), "导入前删除饮食记录");
            check(dietService.getByDate(userA, TODAY).isEmpty(), "删除后今日无饮食记录");
            String importSummary = backupService.importBackup(userA, backupFile);
            check(importSummary.contains("饮食记录 1 条") && importSummary.contains("自定义食物 1 个"),
                    "导入摘要：" + importSummary);
            check(dietService.getByDate(userA, TODAY).size() == 1, "导入后饮食记录已恢复");
            check(foodService.findByName(customFood.getFoodName(), userA) != null, "导入后自定义食物已恢复");
            File badFile = new File(backupFile.getParentFile(), "bad.json");
            Files.writeString(badFile.toPath(), "not-a-json", StandardCharsets.UTF_8);
            tempFiles.add(badFile);
            try {
                backupService.importBackup(userA, badFile);
                throw new AssertionError("期望非法备份文件报错");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("JSON"), "非法备份文件提示：" + e.getMessage());
            }

            // 12. 删除自定义食物（被饮食记录引用时一并删除）与图片清理
            Food restoredFood = foodService.findByName(customFood.getFoodName(), userA);
            check(restoredFood != null, "导入后重新查询自定义食物");
            check(dietService.addDietRecord(userA, restoredFood.getId(), "加餐", new BigDecimal("100"), TODAY),
                    "用自定义食物新增饮食记录");
            check(foodService.countDietReferences(restoredFood.getId()) == 1, "统计食物引用数");
            check(foodService.deleteWithDietRecords(restoredFood.getId()), "删除自定义食物及其饮食记录");
            check(foodService.findById(restoredFood.getId()) == null, "删除后食物不可见");
            foodImageService = new FoodImageService();
            FoodImageService.deleteCustomImage(imageName);
            check(!Files.exists(FoodImageService.resolveCustomFile(imageName)), "自定义食物图片缓存已清理");

            // 13. 账号隔离：用户 B 看不到/改不了用户 A 的数据
            check(userService.login(usernameB, "123456") != null, "切换登录用户 B");
            long userB = userService.getById(0L).getId();
            check(foodService.findVisible(userB).stream().noneMatch(f -> f.getUserId() != null),
                    "用户 B 看不到用户 A 的自定义食物");
            try {
                foodService.update(savedFood);
                throw new AssertionError("期望越权修改报错");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("没有找到对应的食物") || e.getMessage().contains("自定义食物"),
                        "越权修改食物提示：" + e.getMessage());
            }
            check(dietService.getAll(userB).isEmpty() && exerciseService.getAll(userB).isEmpty(),
                    "用户 B 的饮食与运动记录为空");
            check(goalService.getGoal(userB) == null && bodyMetricService.getLatest(userB) == null,
                    "用户 B 无目标与体重记录");

            // 14. 退出登录后 token 失效
            userService.logout();
            try {
                userService.getById(userA);
                throw new AssertionError("期望未登录被拒绝");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("登录已失效"), "退出登录后访问被拒绝：" + e.getMessage());
            }

            System.out.println("ServerApiTest 全部通过（" + passed + " 项检查）");
        } finally {
            cleanupByUsername(usernameA);
            cleanupByUsername(usernameB);
            for (File file : tempFiles) {
                if (file != null && file.isFile()) {
                    file.delete();
                }
            }
            appServer.stop(0);
            mockModel.stop(0);
            System.clearProperty("fitlife.server.url");
            ApiClient.clearToken();
        }
    }

    // 启动模拟大模型服务：支持 /v1/models 与 /v1/chat/completions（stream=true 时返回 SSE 分片）
    private static HttpServer startMockModelServer() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (path.equals("/v1/models")) {
                respondJson(exchange, 200, "{\"object\":\"list\",\"data\":[{\"id\":\"mock-model\"},{\"id\":\"mock-model-2\"}]}");
                return;
            }
            if (path.equals("/v1/chat/completions")) {
                if (body.contains("\"stream\":true")) {
                    exchange.getResponseHeaders().set("Content-Type", "text/event-stream; charset=utf-8");
                    exchange.sendResponseHeaders(200, 0);
                    try (OutputStream out = exchange.getResponseBody()) {
                        String[] chunks = {"1. ", "模拟建议：", "保持规律作息。"};
                        for (String chunk : chunks) {
                            String line = "data: {\"choices\":[{\"index\":0,\"delta\":{\"content\":\""
                                    + chunk + "\"}}]}\n\n";
                            out.write(line.getBytes(StandardCharsets.UTF_8));
                            out.flush();
                        }
                        out.write("data: [DONE]\n\n".getBytes(StandardCharsets.UTF_8));
                        out.flush();
                    }
                } else {
                    respondJson(exchange, 200, "{\"choices\":[{\"message\":{\"role\":\"assistant\","
                            + "\"content\":\"1. 模拟建议：饮食均衡，坚持运动。\"}}]}");
                }
                return;
            }
            respondJson(exchange, 404, "{\"error\":{\"message\":\"not found\"}}");
        });
        server.start();
        return server;
    }

    private static void respondJson(com.sun.net.httpserver.HttpExchange exchange, int status, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static File newTempPng(List<File> tempFiles, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(53, 165, 107));
        g.fillRect(0, 0, width, height);
        g.dispose();
        File file = Files.createTempFile("fitlife-test-", ".png").toFile();
        ImageIO.write(image, "png", file);
        tempFiles.add(file);
        return file;
    }

    // 按用户名清理测试账号（无论测试在哪一步失败都保证清理干净）
    private static void cleanupByUsername(String username) {
        if (username == null) {
            return;
        }
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id FROM user WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    cleanupUser(rs.getLong(1));
                }
            }
        } catch (Exception e) {
            System.out.println("按用户名清理测试账号失败：" + e.getMessage());
        }
    }

    // 清理测试用户的所有业务数据与自定义图片文件
    private static void cleanupUser(long userId) {
        try (Connection conn = DBUtil.getConnection()) {
            String[] sqls = {
                    "DELETE FROM diet_record WHERE user_id = ?",
                    "DELETE FROM exercise_record WHERE user_id = ?",
                    "DELETE FROM body_metric WHERE user_id = ?",
                    "DELETE FROM fitness_goal WHERE user_id = ?",
                    "DELETE FROM ai_config WHERE user_id = ?",
                    "DELETE FROM ai_history WHERE user_id = ?",
                    "DELETE FROM food WHERE user_id = ?",
                    "DELETE FROM user WHERE id = ?"
            };
            for (String sql : sqls) {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, userId);
                    ps.executeUpdate();
                }
            }
        } catch (Exception e) {
            System.out.println("清理测试用户失败：" + e.getMessage());
        }
        String prefix = "u" + userId + "_";
        for (Path dir : new Path[]{AvatarService.avatarDir(), FoodImageService.imageDir()}) {
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
                stream.filter(p -> p.getFileName().toString().startsWith(prefix)).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException ignored) {
                        // 忽略单个文件清理失败
                    }
                });
            } catch (IOException ignored) {
                // 忽略目录读取失败
            }
        }
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError("失败：" + name);
        }
        passed++;
        System.out.println("通过：" + name);
    }
}
