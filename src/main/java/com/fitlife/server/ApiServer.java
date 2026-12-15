package com.fitlife.server;

import com.fitlife.dao.FoodDAO;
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
import com.fitlife.server.service.AiAnalysisService;
import com.fitlife.server.service.AiConfigService;
import com.fitlife.server.service.AiHistoryService;
import com.fitlife.server.service.AiService;
import com.fitlife.server.service.AvatarService;
import com.fitlife.server.service.BackupService;
import com.fitlife.server.service.BodyMetricService;
import com.fitlife.server.service.DietService;
import com.fitlife.server.service.ExerciseMetService;
import com.fitlife.server.service.ExerciseService;
import com.fitlife.server.service.ExerciseTemplateService;
import com.fitlife.server.service.FitnessGoalService;
import com.fitlife.server.service.FoodImageService;
import com.fitlife.server.service.UserService;
import com.fitlife.util.ApiJson;
import com.fitlife.util.DBUtil;
import com.fitlife.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * REST API 分发器：所有 /api/* 请求在这里完成鉴权、参数解析、业务调用与 JSON 响应。
 * 除健康检查、注册、登录外，其余接口都需要 Authorization: Bearer <token>，
 * 且用户身份一律取自 token 对应的账号，不信任客户端传入的 userId。
 */
public class ApiServer implements HttpHandler {

    private static final Set<String> ALLOWED_IMAGE_EXTENSIONS =
            new HashSet<>(Arrays.asList("png", "jpg", "jpeg", "gif", "bmp"));
    private static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;

    // 登录会话：token -> userId（服务端重启后失效，客户端需重新登录）
    private final Map<String, Long> sessions = new ConcurrentHashMap<>();

    private final UserService userService = new UserService();
    private final AvatarService avatarService = new AvatarService();
    private final FoodDAO foodDAO = new FoodDAO();
    private final FoodImageService foodImageService = new FoodImageService();
    private final DietService dietService = new DietService();
    private final ExerciseService exerciseService = new ExerciseService();
    private final ExerciseMetService exerciseMetService = new ExerciseMetService();
    private final ExerciseTemplateService exerciseTemplateService = new ExerciseTemplateService();
    private final FitnessGoalService goalService = new FitnessGoalService();
    private final BodyMetricService bodyMetricService = new BodyMetricService();
    private final AiConfigService aiConfigService = new AiConfigService();
    private final AiAnalysisService aiAnalysisService = new AiAnalysisService();
    private final AiHistoryService aiHistoryService = new AiHistoryService();
    private final AiService aiService = new AiService();
    private final BackupService backupService = new BackupService();

    // ==================== 请求入口 ====================

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        String path = exchange.getRequestURI().getPath();
        try {
            // 无需登录的接口
            if ("GET".equals(method) && "/api/health".equals(path)) {
                handleHealth(exchange);
                return;
            }
            if ("POST".equals(method) && "/api/auth/register".equals(path)) {
                handleRegister(exchange);
                return;
            }
            if ("POST".equals(method) && "/api/auth/login".equals(path)) {
                handleLogin(exchange);
                return;
            }

            // 其余接口一律校验 token，用户身份以 token 为准
            String token = bearerToken(exchange);
            Long userId = token == null ? null : sessions.get(token);
            if (userId == null) {
                sendError(exchange, 401, "登录已失效，请重新登录！");
                return;
            }
            if ("POST".equals(method) && "/api/auth/logout".equals(path)) {
                sessions.remove(token);
                sendOk(exchange, mapOf("success", true));
                return;
            }
            route(exchange, method, path, userId);
        } catch (ApiException e) {
            safeSendError(exchange, e.status, e.getMessage());
        } catch (IllegalArgumentException e) {
            safeSendError(exchange, 400, e.getMessage() == null ? "请求参数不正确！" : e.getMessage());
        } catch (java.sql.SQLException e) {
            safeSendError(exchange, 500, "数据库操作失败：" + e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            safeSendError(exchange, 500, "服务器内部错误：" + message);
        }
    }

    // 路由分发：所有业务接口都要求已登录，uid 为当前登录账号
    private void route(HttpExchange exchange, String method, String path, long uid) throws Exception {
        Map<String, String> query = parseQuery(exchange);

        // ---------- 用户资料与账号 ----------
        if (path.equals("/api/user/profile")) {
            if ("GET".equals(method)) {
                sendOk(exchange, mapOf("user", ApiJson.userToMap(userService.getById(uid))));
            } else if ("POST".equals(method)) {
                Map<String, Object> body = readJsonBody(exchange);
                boolean success = userService.updateProfile(uid,
                        ApiJson.toDecimal(body.get("height")),
                        ApiJson.toDecimal(body.get("weight")),
                        ApiJson.toInt(body.get("age")),
                        ApiJson.str(body.get("gender")));
                sendOk(exchange, mapOf("success", success));
            } else {
                methodNotAllowed(exchange);
            }
            return;
        }
        if (path.equals("/api/user/nickname") && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(exchange);
            sendOk(exchange, mapOf("success", userService.updateNickname(uid, ApiJson.str(body.get("nickname")))));
            return;
        }
        if (path.equals("/api/user/weight") && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(exchange);
            sendOk(exchange, mapOf("success", userService.updateWeight(uid, ApiJson.toDecimal(body.get("weight")))));
            return;
        }
        if (path.equals("/api/user/password") && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(exchange);
            boolean success = userService.changePassword(uid,
                    ApiJson.str(body.get("oldPassword")), ApiJson.str(body.get("newPassword")));
            sendOk(exchange, mapOf("success", success));
            return;
        }

        // ---------- 自定义头像 ----------
        if (path.equals("/api/avatar")) {
            if ("POST".equals(method)) {
                String originalName = query.get("name");
                Path temp = saveUploadToTemp(exchange, originalName);
                try {
                    String avatar = avatarService.saveCustomAvatar(uid, temp.toFile());
                    sendOk(exchange, mapOf("avatar", avatar));
                } finally {
                    Files.deleteIfExists(temp);
                }
            } else if ("DELETE".equals(method)) {
                sendOk(exchange, mapOf("success", avatarService.resetAvatar(uid)));
            } else {
                methodNotAllowed(exchange);
            }
            return;
        }
        if (path.startsWith("/api/avatar/") && "GET".equals(method)) {
            String fileName = path.substring("/api/avatar/".length());
            serveImage(exchange, AvatarService.avatarDir(), fileName, uid);
            return;
        }

        // ---------- 食物 ----------
        if (path.equals("/api/foods")) {
            if ("GET".equals(method)) {
                List<Map<String, Object>> items = new ArrayList<>();
                for (Food food : foodDAO.findVisible(uid)) {
                    items.add(ApiJson.foodToMap(food));
                }
                sendOk(exchange, mapOf("foods", items));
            } else if ("POST".equals(method)) {
                Map<String, Object> body = readJsonBody(exchange);
                Food food = ApiJson.foodFromMap(body);
                food.setId(null);
                food.setUserId(uid);
                normalizeAndValidateFood(food, uid);
                sendOk(exchange, mapOf("success", foodDAO.insert(food)));
            } else {
                methodNotAllowed(exchange);
            }
            return;
        }
        if (path.equals("/api/foods/lookup") && "GET".equals(method)) {
            String name = query.get("name");
            Food food = name == null ? null : foodDAO.findByName(name, uid);
            sendOk(exchange, mapOf("food", ApiJson.foodToMap(food)));
            return;
        }
        if (path.startsWith("/api/foods/")) {
            String rest = path.substring("/api/foods/".length());
            if (rest.endsWith("/references") && "GET".equals(method)) {
                long foodId = parseId(rest.substring(0, rest.length() - "/references".length()), "食物 ID");
                requireVisibleFood(foodId, uid);
                sendOk(exchange, mapOf("count", foodDAO.countDietReferences(foodId)));
                return;
            }
            if (!rest.contains("/")) {
                long foodId = parseId(rest, "食物 ID");
                if ("GET".equals(method)) {
                    Food food = foodDAO.findById(foodId);
                    sendOk(exchange, mapOf("food", isVisible(food, uid) ? ApiJson.foodToMap(food) : null));
                    return;
                }
                if ("PUT".equals(method)) {
                    Food existing = requireOwnCustomFood(foodId, uid);
                    Map<String, Object> body = readJsonBody(exchange);
                    Food food = ApiJson.foodFromMap(body);
                    food.setId(foodId);
                    food.setUserId(uid);
                    if (food.getImageName() == null) {
                        food.setImageName(existing.getImageName());
                    }
                    normalizeAndValidateFood(food, uid);
                    sendOk(exchange, mapOf("success", foodDAO.update(food)));
                    return;
                }
                if ("DELETE".equals(method)) {
                    requireOwnCustomFood(foodId, uid);
                    boolean withDiet = "true".equalsIgnoreCase(query.get("withDiet"));
                    boolean deleted = withDiet
                            ? foodDAO.deleteWithDietRecords(foodId)
                            : foodDAO.deleteById(foodId);
                    sendOk(exchange, mapOf("success", deleted));
                    return;
                }
            }
        }

        // ---------- 自定义食物图片 ----------
        if (path.equals("/api/food-images") && "POST".equals(method)) {
            Path temp = saveUploadToTemp(exchange, query.get("name"));
            try {
                String imageName = foodImageService.saveCustomImage(uid, temp.toFile());
                sendOk(exchange, mapOf("imageName", imageName));
            } finally {
                Files.deleteIfExists(temp);
            }
            return;
        }
        if (path.startsWith("/api/food-images/")) {
            String fileName = path.substring("/api/food-images/".length());
            if ("GET".equals(method)) {
                serveImage(exchange, FoodImageService.imageDir(), fileName, uid);
                return;
            }
            if ("DELETE".equals(method)) {
                requireOwnImageName(fileName, uid);
                Path file = FoodImageService.resolveCustomFile(FoodImageService.CUSTOM_PREFIX + fileName);
                if (file != null) {
                    Files.deleteIfExists(file);
                }
                sendOk(exchange, mapOf("success", true));
                return;
            }
        }

        // ---------- 饮食记录 ----------
        if (path.equals("/api/diet/records")) {
            if ("GET".equals(method)) {
                List<DietRecord> records = query.containsKey("date")
                        ? dietService.getByDate(uid, requireDate(query.get("date"), "查询日期"))
                        : dietService.getAll(uid);
                sendOk(exchange, mapOf("records", dietRecordMaps(records)));
            } else if ("POST".equals(method)) {
                Map<String, Object> body = readJsonBody(exchange);
                DietRecord record = new DietRecord();
                record.setUserId(uid);
                record.setFoodId(ApiJson.toLong(body.get("foodId")));
                record.setMealType(ApiJson.str(body.get("mealType")));
                record.setFoodWeight(ApiJson.toDecimal(body.get("foodWeight")));
                record.setRecordDate(ApiJson.toDate(body.get("recordDate")));
                record.setRecordTime(ApiJson.toTime(body.get("recordTime")));
                if (record.getFoodId() != null) {
                    requireVisibleFood(record.getFoodId(), uid);
                }
                sendOk(exchange, mapOf("success", dietService.addDiet(record)));
            } else if ("DELETE".equals(method)) {
                sendOk(exchange, mapOf("count", dietService.deleteAllByUserId(uid)));
            } else {
                methodNotAllowed(exchange);
            }
            return;
        }
        if (path.startsWith("/api/diet/records/")) {
            String rest = path.substring("/api/diet/records/".length());
            if (rest.contains("/")) {
                // 非记录 ID 的子路径，继续向后匹配
            } else {
                long recordId = parseId(rest, "记录 ID");
                if ("PUT".equals(method)) {
                    Map<String, Object> body = readJsonBody(exchange);
                    Long foodId = ApiJson.toLong(body.get("foodId"));
                    if (foodId != null) {
                        requireVisibleFood(foodId, uid);
                    }
                    boolean success = dietService.update(recordId, uid, foodId,
                            ApiJson.str(body.get("mealType")),
                            ApiJson.toDecimal(body.get("foodWeight")),
                            ApiJson.toDate(body.get("recordDate")),
                            ApiJson.toTime(body.get("recordTime")));
                    sendOk(exchange, mapOf("success", success));
                    return;
                }
                if ("DELETE".equals(method)) {
                    sendOk(exchange, mapOf("success", dietService.delete(recordId, uid)));
                    return;
                }
            }
        }
        if (path.equals("/api/diet/recent-foods") && "GET".equals(method)) {
            int limit = intParam(query, "limit", 10);
            sendOk(exchange, mapOf("ids", dietService.getRecentFoodIds(uid, limit)));
            return;
        }
        if (path.equals("/api/diet/summary") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "统计日期");
            sendOk(exchange, mapOf("summary", ApiJson.summaryToMap(dietService.getDailySummary(uid, date))));
            return;
        }
        if (path.equals("/api/diet/calories") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "统计日期");
            sendOk(exchange, mapOf("calories", ApiJson.dec(dietService.getDailyCalories(uid, date))));
            return;
        }
        if (path.equals("/api/diet/weekly-days") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "统计日期");
            sendOk(exchange, mapOf("days", dietService.getWeeklyRecordDays(uid, date)));
            return;
        }
        if (path.equals("/api/diet/weekly-calories") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "统计日期");
            sendOk(exchange, mapOf("calories", ApiJson.dec(dietService.getWeeklyCalories(uid, date))));
            return;
        }
        if (path.equals("/api/diet/range") && "GET".equals(method)) {
            LocalDate start = requireDate(query.get("start"), "查询日期");
            LocalDate end = requireDate(query.get("end"), "查询日期");
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<LocalDate, BigDecimal> entry
                    : dietService.getDailyCaloriesRange(uid, start, end).entrySet()) {
                result.put(entry.getKey().toString(), ApiJson.dec(entry.getValue()));
            }
            sendOk(exchange, mapOf("map", result));
            return;
        }

        // ---------- 运动记录与统计 ----------
        if (path.equals("/api/exercise/records")) {
            if ("GET".equals(method)) {
                List<ExerciseRecord> records = query.containsKey("date")
                        ? exerciseService.getByDate(uid, requireDate(query.get("date"), "查询日期"))
                        : exerciseService.getAll(uid);
                List<Map<String, Object>> items = new ArrayList<>();
                for (ExerciseRecord record : records) {
                    items.add(ApiJson.exerciseRecordToMap(record));
                }
                sendOk(exchange, mapOf("records", items));
                return;
            }
            if ("POST".equals(method)) {
                Map<String, Object> body = readJsonBody(exchange);
                ExerciseRecord record = new ExerciseRecord();
                record.setUserId(uid);
                record.setExerciseName(ApiJson.str(body.get("exerciseName")));
                record.setExerciseType(ApiJson.str(body.get("exerciseType")));
                record.setDuration(ApiJson.toInt(body.get("duration")));
                record.setExerciseDate(ApiJson.toDate(body.get("exerciseDate")));
                record.setRemark(ApiJson.str(body.get("remark")));
                record.setMet(ApiJson.toDecimal(body.get("met")));
                record.setCalories(ApiJson.toDecimal(body.get("calories")));
                sendOk(exchange, mapOf("success", exerciseService.addExercise(record)));
                return;
            }
            methodNotAllowed(exchange);
            return;
        }
        if (path.startsWith("/api/exercise/records/")) {
            String rest = path.substring("/api/exercise/records/".length());
            if (!rest.contains("/")) {
                long recordId = parseId(rest, "记录 ID");
                if ("PUT".equals(method)) {
                    Map<String, Object> body = readJsonBody(exchange);
                    boolean success = exerciseService.update(recordId, uid,
                            ApiJson.str(body.get("exerciseName")),
                            ApiJson.str(body.get("exerciseType")),
                            ApiJson.toInt(body.get("duration")),
                            ApiJson.toDate(body.get("exerciseDate")),
                            ApiJson.str(body.get("remark")));
                    sendOk(exchange, mapOf("success", success));
                    return;
                }
                if ("DELETE".equals(method)) {
                    sendOk(exchange, mapOf("success", exerciseService.delete(recordId, uid)));
                    return;
                }
            }
        }
        if (path.equals("/api/exercise/daily-duration") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "统计日期");
            sendOk(exchange, mapOf("value", exerciseService.getDailyDuration(uid, date)));
            return;
        }
        if (path.equals("/api/exercise/weekly-duration") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "统计日期");
            sendOk(exchange, mapOf("value", exerciseService.getWeeklyDuration(uid, date)));
            return;
        }
        if (path.equals("/api/exercise/weekly-count") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "统计日期");
            sendOk(exchange, mapOf("value", exerciseService.getWeeklyCount(uid, date)));
            return;
        }
        if (path.equals("/api/exercise/weekly-change") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "统计日期");
            sendOk(exchange, mapOf("value", exerciseService.getWeeklyDurationChange(uid, date)));
            return;
        }
        if (path.equals("/api/exercise/daily-calories") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "统计日期");
            sendOk(exchange, mapOf("calories", ApiJson.dec(exerciseService.getDailyCalories(uid, date))));
            return;
        }
        if (path.equals("/api/exercise/streak") && "GET".equals(method)) {
            sendOk(exchange, mapOf("value", exerciseService.getStreakDays(uid)));
            return;
        }
        if (path.equals("/api/exercise/current-weight") && "GET".equals(method)) {
            sendOk(exchange, mapOf("weight", ApiJson.dec(exerciseService.getCurrentWeight(uid))));
            return;
        }
        if (path.equals("/api/exercise/duration-range") && "GET".equals(method)) {
            LocalDate start = requireDate(query.get("start"), "查询日期");
            LocalDate end = requireDate(query.get("end"), "查询日期");
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<LocalDate, Integer> entry
                    : exerciseService.getDailyDurationRange(uid, start, end).entrySet()) {
                result.put(entry.getKey().toString(), entry.getValue());
            }
            sendOk(exchange, mapOf("map", result));
            return;
        }
        if (path.equals("/api/exercise/met") && "GET".equals(method)) {
            BigDecimal met = exerciseMetService.getMet(query.get("name"), query.get("type"));
            sendOk(exchange, mapOf("met", ApiJson.dec(met)));
            return;
        }
        if (path.equals("/api/exercise/templates") && "GET".equals(method)) {
            List<Map<String, Object>> items = new ArrayList<>();
            for (ExerciseTemplate template : exerciseTemplateService.getAll()) {
                items.add(ApiJson.templateToMap(template));
            }
            sendOk(exchange, mapOf("templates", items));
            return;
        }
        if (path.equals("/api/exercise/templates/image") && "GET".equals(method)) {
            sendOk(exchange, mapOf("imageName",
                    exerciseTemplateService.resolveImage(query.get("name"), query.get("type"))));
            return;
        }

        // ---------- 健身目标 ----------
        if (path.equals("/api/goal")) {
            if ("GET".equals(method)) {
                sendOk(exchange, mapOf("goal", ApiJson.goalToMap(goalService.getGoal(uid))));
                return;
            }
            if ("POST".equals(method)) {
                Map<String, Object> body = readJsonBody(exchange);
                boolean success = goalService.saveGoal(uid,
                        ApiJson.str(body.get("goalName")),
                        ApiJson.toDate(body.get("startDate")),
                        ApiJson.toDate(body.get("endDate")),
                        ApiJson.str(body.get("goalType")),
                        ApiJson.toDecimal(body.get("targetWeight")),
                        ApiJson.toInt(body.get("weeklyExerciseDays")),
                        ApiJson.toInt(body.get("dailyExerciseMinutes")),
                        ApiJson.toDecimal(body.get("dailyCaloriesGoal")),
                        ApiJson.toDecimal(body.get("dailyProteinGoal")),
                        ApiJson.toDecimal(body.get("dailyCarbohydrateGoal")),
                        ApiJson.toDecimal(body.get("dailyFatGoal")));
                sendOk(exchange, mapOf("success", success));
                return;
            }
            methodNotAllowed(exchange);
            return;
        }
        if (path.equals("/api/goal/weekly-reached") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "查询日期");
            sendOk(exchange, mapOf("reached", goalService.isWeeklyExerciseGoalReached(uid, date)));
            return;
        }
        if (path.equals("/api/goal/daily-reached") && "GET".equals(method)) {
            LocalDate date = requireDate(query.get("date"), "查询日期");
            sendOk(exchange, mapOf("reached", goalService.isDailyExerciseGoalReached(uid, date)));
            return;
        }

        // ---------- 体重 / 体脂率 ----------
        if (path.equals("/api/metrics")) {
            if ("GET".equals(method)) {
                LocalDate start = requireDate(query.get("start"), "查询日期");
                LocalDate end = requireDate(query.get("end"), "查询日期");
                List<Map<String, Object>> items = new ArrayList<>();
                for (BodyMetric metric : bodyMetricService.getRange(uid, start, end)) {
                    items.add(ApiJson.bodyMetricToMap(metric));
                }
                sendOk(exchange, mapOf("metrics", items));
                return;
            }
            if ("POST".equals(method)) {
                Map<String, Object> body = readJsonBody(exchange);
                boolean success = bodyMetricService.saveMetric(uid,
                        ApiJson.toDate(body.get("recordDate")),
                        ApiJson.toDecimal(body.get("weight")),
                        ApiJson.toDecimal(body.get("bodyFat")));
                sendOk(exchange, mapOf("success", success));
                return;
            }
            methodNotAllowed(exchange);
            return;
        }
        if (path.equals("/api/metrics/latest") && "GET".equals(method)) {
            sendOk(exchange, mapOf("metric", ApiJson.bodyMetricToMap(bodyMetricService.getLatest(uid))));
            return;
        }
        if (path.equals("/api/metrics/change") && "GET".equals(method)) {
            sendOk(exchange, mapOf("change", ApiJson.dec(bodyMetricService.getWeightChange(uid))));
            return;
        }

        // ---------- AI 配置 / 分析 / 历史 ----------
        if (path.equals("/api/ai/config")) {
            if ("GET".equals(method)) {
                sendOk(exchange, mapOf("config", ApiJson.aiConfigToMap(aiConfigService.getConfig(uid))));
                return;
            }
            if ("POST".equals(method)) {
                Map<String, Object> body = readJsonBody(exchange);
                boolean success = aiConfigService.saveConfig(uid,
                        ApiJson.str(body.get("baseUrl")),
                        ApiJson.str(body.get("apiKey")),
                        ApiJson.str(body.get("model")));
                sendOk(exchange, mapOf("success", success));
                return;
            }
            if ("DELETE".equals(method)) {
                sendOk(exchange, mapOf("success", aiConfigService.clearConfig(uid)));
                return;
            }
            methodNotAllowed(exchange);
            return;
        }
        if (path.equals("/api/ai/models") && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(exchange);
            String normalized = AiConfigService.normalizeBaseUrl(ApiJson.str(body.get("baseUrl")));
            try {
                List<String> models = aiService.fetchModels(normalized, ApiJson.str(body.get("apiKey")));
                sendOk(exchange, mapOf("models", models));
            } catch (IOException e) {
                throw new ApiException(400, e.getMessage() == null ? "检索模型失败！" : e.getMessage());
            }
            return;
        }
        if (path.equals("/api/ai/summary") && "GET".equals(method)) {
            sendOk(exchange, mapOf("summary", aiAnalysisService.buildDataSummary(uid)));
            return;
        }
        if (path.equals("/api/ai/analyze") && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(exchange);
            String type = ApiJson.str(body.get("analysisType"));
            try {
                String content = aiAnalysisService.analyze(uid, type);
                sendOk(exchange, mapOf("content", content));
            } catch (IllegalArgumentException e) {
                throw e;
            } catch (Exception e) {
                throw new ApiException(400, e.getMessage() == null ? "AI 分析失败！" : e.getMessage());
            }
            return;
        }
        if (path.equals("/api/ai/analyze/stream") && "POST".equals(method)) {
            handleAiAnalyzeStream(exchange, uid);
            return;
        }
        if (path.equals("/api/ai/history") && "GET".equals(method)) {
            int limit = intParam(query, "limit", 30);
            List<Map<String, Object>> items = new ArrayList<>();
            for (AiHistory history : aiHistoryService.getRecent(uid, limit)) {
                items.add(ApiJson.aiHistoryToMap(history));
            }
            sendOk(exchange, mapOf("history", items));
            return;
        }
        if (path.startsWith("/api/ai/history/") && "DELETE".equals(method)) {
            long historyId = parseId(path.substring("/api/ai/history/".length()), "历史记录 ID");
            sendOk(exchange, mapOf("success", aiHistoryService.delete(historyId, uid)));
            return;
        }

        // ---------- 备份导出 / 导入 ----------
        if (path.equals("/api/backup/export") && "GET".equals(method)) {
            Path temp = newBackupTempFile();
            try {
                String summary = backupService.exportBackup(uid, temp.toFile());
                String content = Files.readString(temp, StandardCharsets.UTF_8);
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("summary", summary);
                result.put("content", content);
                sendOk(exchange, result);
            } finally {
                Files.deleteIfExists(temp);
            }
            return;
        }
        if (path.equals("/api/backup/import") && "POST".equals(method)) {
            byte[] bytes = exchange.getRequestBody().readAllBytes();
            Path temp = newBackupTempFile();
            try {
                Files.write(temp, bytes);
                String summary = backupService.importBackup(uid, temp.toFile());
                sendOk(exchange, mapOf("summary", summary));
            } finally {
                Files.deleteIfExists(temp);
            }
            return;
        }

        throw new ApiException(404, "接口不存在：" + path);
    }

    // ==================== 无需登录的接口 ====================

    // 健康检查：同时检测服务与数据库连通性，客户端启动时调用
    private void handleHealth(HttpExchange exchange) throws IOException {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("app", "FitLife");
        result.put("version", 1);
        result.put("time", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        try (Connection ignored = DBUtil.getConnection()) {
            result.put("ok", true);
            sendJson(exchange, 200, result);
        } catch (Exception e) {
            result.put("ok", false);
            result.put("error", "服务器无法连接数据库：" + e.getMessage());
            sendJson(exchange, 503, result);
        }
    }

    private void handleRegister(HttpExchange exchange) throws Exception {
        Map<String, Object> body = readJsonBody(exchange);
        boolean success = userService.register(
                ApiJson.str(body.get("username")),
                ApiJson.str(body.get("password")),
                ApiJson.str(body.get("nickname")));
        sendOk(exchange, mapOf("success", success));
    }

    private void handleLogin(HttpExchange exchange) throws Exception {
        Map<String, Object> body = readJsonBody(exchange);
        User user = userService.login(ApiJson.str(body.get("username")), ApiJson.str(body.get("password")));
        Map<String, Object> result = new LinkedHashMap<>();
        if (user == null) {
            result.put("token", null);
            result.put("user", null);
        } else {
            String token = UUID.randomUUID().toString().replace("-", "");
            sessions.put(token, user.getId());
            result.put("token", token);
            result.put("user", ApiJson.userToMap(user));
        }
        sendOk(exchange, result);
    }

    // 流式 AI 分析：以 NDJSON 逐行返回，每行是 {"delta":"..."} 增量，最后一行 {"done":true,"content":"..."}
    // 发生错误时返回 {"error":"中文提示"}
    private void handleAiAnalyzeStream(HttpExchange exchange, long uid) throws IOException {
        String type;
        try {
            Map<String, Object> body = readJsonBody(exchange);
            type = ApiJson.str(body.get("analysisType"));
        } catch (Exception e) {
            sendError(exchange, 400, e.getMessage() == null ? "请求参数不正确！" : e.getMessage());
            return;
        }

        exchange.getResponseHeaders().set("Content-Type", "application/x-ndjson; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        exchange.sendResponseHeaders(200, 0);
        OutputStream out = exchange.getResponseBody();
        Object lock = new Object();
        try {
            String content = aiAnalysisService.analyzeStream(uid, type, delta -> {
                if (delta == null || delta.isEmpty()) {
                    return;
                }
                Map<String, Object> line = new LinkedHashMap<>();
                line.put("delta", delta);
                writeStreamLine(out, lock, line);
            });
            Map<String, Object> done = new LinkedHashMap<>();
            done.put("done", true);
            done.put("content", content == null ? "" : content);
            writeStreamLine(out, lock, done);
        } catch (Exception e) {
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("error", e.getMessage() == null ? "AI 分析失败！" : e.getMessage());
            writeStreamLine(out, lock, error);
        } finally {
            try {
                out.close();
            } catch (IOException ignored) {
                // 连接已断开时忽略
            }
        }
    }

    private void writeStreamLine(OutputStream out, Object lock, Map<String, Object> line) {
        byte[] bytes = (JsonUtil.toJson(line) + "\n").getBytes(StandardCharsets.UTF_8);
        synchronized (lock) {
            try {
                out.write(bytes);
                out.flush();
            } catch (IOException ignored) {
                // 客户端断开后忽略后续写入
            }
        }
    }

    // ==================== 校验与业务辅助 ====================

    // 食物是否对当前账号可见：内置食物（userId 为空）或本人自定义
    private boolean isVisible(Food food, long uid) {
        return food != null && (food.getUserId() == null || food.getUserId() == uid);
    }

    private void requireVisibleFood(long foodId, long uid) throws Exception {
        if (!isVisible(foodDAO.findById(foodId), uid)) {
            throw new IllegalArgumentException("没有找到对应的食物！");
        }
    }

    // 只有自己添加的自定义食物才允许修改或删除
    private Food requireOwnCustomFood(long foodId, long uid) throws Exception {
        Food food = foodDAO.findById(foodId);
        if (food == null || !isVisible(food, uid)) {
            throw new IllegalArgumentException("没有找到对应的食物！");
        }
        if (food.getUserId() == null || food.getUserId() != uid) {
            throw new IllegalArgumentException("只能操作自己添加的自定义食物！");
        }
        return food;
    }

    // 规范化并校验食物字段（与客户端表单校验保持一致，防止绕过界面写入非法数据）
    private void normalizeAndValidateFood(Food food, long uid) throws Exception {
        String name = food.getFoodName() == null ? "" : food.getFoodName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("食物名称不能为空！");
        }
        if (name.length() > 100) {
            throw new IllegalArgumentException("食物名称不能超过 100 个字符！");
        }
        food.setFoodName(name);
        String category = food.getCategory() == null ? "" : food.getCategory().trim();
        food.setCategory(category.isEmpty() ? "其他" : category);
        String unit = food.getUnit() == null ? "" : food.getUnit().trim();
        food.setUnit(unit.isEmpty() ? "100g" : unit);

        BigDecimal calories = food.getCalories();
        BigDecimal protein = food.getProtein();
        BigDecimal carbohydrate = food.getCarbohydrate();
        BigDecimal fat = food.getFat();
        if (calories == null || protein == null || carbohydrate == null || fat == null) {
            throw new IllegalArgumentException("营养数值不能为空！");
        }
        if (calories.compareTo(BigDecimal.ZERO) < 0 || protein.compareTo(BigDecimal.ZERO) < 0
                || carbohydrate.compareTo(BigDecimal.ZERO) < 0 || fat.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("营养数值不能为负数！");
        }
        if (calories.compareTo(new BigDecimal("1000")) > 0) {
            throw new IllegalArgumentException("热量不能超过 1000 千卡！");
        }
        if (protein.compareTo(new BigDecimal("100")) > 0
                || carbohydrate.compareTo(new BigDecimal("100")) > 0
                || fat.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("蛋白质、碳水、脂肪不能超过 100 克！");
        }

        Food existing = foodDAO.findByName(name, uid);
        if (existing != null && (food.getId() == null || !existing.getId().equals(food.getId()))) {
            throw new IllegalArgumentException("食物「" + name + "」已存在，请勿重复添加！");
        }
    }

    private List<Map<String, Object>> dietRecordMaps(List<DietRecord> records) {
        List<Map<String, Object>> items = new ArrayList<>();
        if (records != null) {
            for (DietRecord record : records) {
                items.add(ApiJson.dietRecordToMap(record));
            }
        }
        return items;
    }

    // 图片文件名必须是当前用户上传的文件（u<userId>_ 开头），防止越权读取/删除他人图片
    private void requireOwnImageName(String fileName, long uid) {
        if (fileName == null || fileName.isEmpty() || fileName.contains("/")
                || fileName.contains("\\") || fileName.contains("..")) {
            throw new IllegalArgumentException("图片文件名不合法！");
        }
        if (!fileName.startsWith("u" + uid + "_")) {
            throw new IllegalArgumentException("无权访问该图片！");
        }
    }

    // 读取上传的原始图片字节并写入服务端临时文件（保留原始扩展名，供图片服务校验格式）
    private Path saveUploadToTemp(HttpExchange exchange, String originalName) throws IOException {
        String ext = extensionOf(originalName);
        if (!ALLOWED_IMAGE_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("仅支持 PNG、JPG、JPEG、GIF、BMP 格式的图片！");
        }
        Path tmpDir = Paths.get(System.getProperty("user.home"), ".fitlife", "tmp");
        Files.createDirectories(tmpDir);
        Path temp = tmpDir.resolve("upload-" + UUID.randomUUID() + "." + ext);
        long total = 0;
        try (InputStream in = exchange.getRequestBody();
             OutputStream out = Files.newOutputStream(temp)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > MAX_UPLOAD_BYTES) {
                    out.close();
                    Files.deleteIfExists(temp);
                    throw new IllegalArgumentException("图片大小不能超过 5 MB！");
                }
                out.write(buffer, 0, read);
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (IOException e) {
            Files.deleteIfExists(temp);
            throw e;
        }
        if (total == 0) {
            Files.deleteIfExists(temp);
            throw new IllegalArgumentException("请选择要上传的图片文件！");
        }
        return temp;
    }

    private void serveImage(HttpExchange exchange, Path dir, String fileName, long uid) throws IOException {
        requireOwnImageName(fileName, uid);
        Path file = dir.resolve(fileName);
        if (!Files.isRegularFile(file)) {
            sendError(exchange, 404, "图片不存在！");
            return;
        }
        byte[] bytes = Files.readAllBytes(file);
        exchange.getResponseHeaders().set("Content-Type", "image/png");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private Path newBackupTempFile() throws IOException {
        Path tmpDir = Paths.get(System.getProperty("user.home"), ".fitlife", "tmp");
        Files.createDirectories(tmpDir);
        return tmpDir.resolve("backup-" + UUID.randomUUID() + ".json");
    }

    private String extensionOf(String fileName) {
        int index = fileName == null ? -1 : fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(index + 1).toLowerCase();
    }

    // ==================== HTTP 工具 ====================

    private String bearerToken(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null) {
            return null;
        }
        String value = header.trim();
        if (value.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return value.substring(7).trim();
        }
        return value.isEmpty() ? null : value;
    }

    private Map<String, Object> readJsonBody(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readAllBytes();
        if (bytes.length == 0) {
            return new LinkedHashMap<>();
        }
        String text = new String(bytes, StandardCharsets.UTF_8);
        try {
            return JsonUtil.parseObject(text);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("请求内容不是有效的 JSON！");
        }
    }

    private Map<String, String> parseQuery(HttpExchange exchange) {
        Map<String, String> result = new LinkedHashMap<>();
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) {
            return result;
        }
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int index = pair.indexOf('=');
            String key = index < 0 ? pair : pair.substring(0, index);
            String value = index < 0 ? "" : pair.substring(index + 1);
            result.put(URLDecoder.decode(key, StandardCharsets.UTF_8),
                    URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
        return result;
    }

    private int intParam(Map<String, String> query, String key, int fallback) {
        String value = query.get(key);
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private LocalDate requireDate(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + "不能为空！");
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(fieldName + "格式不正确！");
        }
    }

    private long parseId(String text, String fieldName) {
        try {
            long id = Long.parseLong(text);
            if (id <= 0) {
                throw new IllegalArgumentException(fieldName + "不合法！");
            }
            return id;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + "不合法！");
        }
    }

    private void methodNotAllowed(HttpExchange exchange) throws IOException {
        sendError(exchange, 405, "不支持的请求方法！");
    }

    private void sendOk(HttpExchange exchange, Object data) throws IOException {
        sendJson(exchange, 200, data);
    }

    private void sendJson(HttpExchange exchange, int status, Object data) throws IOException {
        byte[] bytes = JsonUtil.toJson(data).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void sendError(HttpExchange exchange, int status, String message) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", message);
        sendJson(exchange, status, body);
    }

    // 响应已开始写出（如流式接口）时不再尝试返回错误 JSON
    private void safeSendError(HttpExchange exchange, int status, String message) {
        try {
            if (exchange.getResponseCode() == -1) {
                sendError(exchange, status, message);
            }
        } catch (Exception ignored) {
            // 连接已关闭时忽略
        }
    }

    private Map<String, Object> mapOf(String key, Object value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(key, value);
        return map;
    }

    // 业务异常：携带 HTTP 状态码与中文提示
    private static final class ApiException extends RuntimeException {
        private final int status;

        private ApiException(int status, String message) {
            super(message);
            this.status = status;
        }
    }
}
