package com.fitlife.server.service;

import com.fitlife.dao.BodyMetricDAO;
import com.fitlife.dao.DietDAO;
import com.fitlife.dao.ExerciseRecordDAO;
import com.fitlife.dao.FitnessGoalDAO;
import com.fitlife.dao.FoodDAO;
import com.fitlife.dao.UserDAO;
import com.fitlife.entity.BodyMetric;
import com.fitlife.entity.DietRecord;
import com.fitlife.entity.ExerciseRecord;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.entity.Food;
import com.fitlife.entity.User;
import com.fitlife.util.JsonUtil;

import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据备份与恢复服务：把当前账号的自定义食物、饮食记录、运动记录、体重记录与健身目标
 * 导出为 JSON 文件；导入时先清空当前账号的旧数据再按备份内容恢复，不影响其他账号。
 */
public class BackupService {

    private final UserDAO userDAO = new UserDAO();
    private final FoodDAO foodDAO = new FoodDAO();
    private final DietDAO dietDAO = new DietDAO();
    private final ExerciseRecordDAO exerciseRecordDAO = new ExerciseRecordDAO();
    private final BodyMetricDAO bodyMetricDAO = new BodyMetricDAO();
    private final FitnessGoalDAO fitnessGoalDAO = new FitnessGoalDAO();
    private final DietService dietService = new DietService();
    private final FitnessGoalService goalService = new FitnessGoalService();

    // 导出当前账号的数据到 JSON 文件，返回导出内容摘要
    public String exportBackup(Long userId, File targetFile) throws Exception {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }
        if (targetFile == null) {
            throw new IllegalArgumentException("请选择备份文件的保存位置！");
        }

        User user = userDAO.findById(userId);

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("app", "FitLife");
        root.put("version", 1);
        root.put("exportTime", LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        root.put("username", user == null ? null : user.getUsername());

        // 自定义食物（系统内置食物不导出，避免与其他账号冲突）
        List<Map<String, Object>> customFoods = new ArrayList<>();
        for (Food food : foodDAO.findVisible(userId)) {
            if (food.getUserId() == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("foodName", food.getFoodName());
            item.put("category", food.getCategory());
            item.put("unit", food.getUnit());
            item.put("calories", food.getCalories());
            item.put("protein", food.getProtein());
            item.put("carbohydrate", food.getCarbohydrate());
            item.put("fat", food.getFat());
            customFoods.add(item);
        }
        root.put("customFoods", customFoods);

        // 饮食记录：按食物名称导出，导入时再按名称映射回当前账号可见的食物 ID
        List<Map<String, Object>> dietRecords = new ArrayList<>();
        for (DietRecord record : dietDAO.findByUserId(userId)) {
            Food food = foodDAO.findById(record.getFoodId());
            if (food == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("foodName", food.getFoodName());
            item.put("mealType", record.getMealType());
            item.put("foodWeight", record.getFoodWeight());
            item.put("calories", record.getCalories());
            item.put("protein", record.getProtein());
            item.put("carbohydrate", record.getCarbohydrate());
            item.put("fat", record.getFat());
            item.put("recordDate", record.getRecordDate() == null
                    ? null : record.getRecordDate().toString());
            item.put("recordTime", record.getRecordTime() == null
                    ? null : record.getRecordTime().toString());
            dietRecords.add(item);
        }
        root.put("dietRecords", dietRecords);

        // 运动记录
        List<Map<String, Object>> exerciseRecords = new ArrayList<>();
        for (ExerciseRecord record : exerciseRecordDAO.findByUserId(userId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("exerciseName", record.getExerciseName());
            item.put("exerciseType", record.getExerciseType());
            item.put("duration", record.getDuration());
            item.put("met", record.getMet());
            item.put("calories", record.getCalories());
            item.put("exerciseDate", record.getExerciseDate() == null
                    ? null : record.getExerciseDate().toString());
            item.put("remark", record.getRemark());
            exerciseRecords.add(item);
        }
        root.put("exerciseRecords", exerciseRecords);

        // 体重 / 体脂率记录
        List<Map<String, Object>> bodyMetrics = new ArrayList<>();
        for (BodyMetric metric : bodyMetricDAO.findAllByUserId(userId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("recordDate", metric.getRecordDate() == null
                    ? null : metric.getRecordDate().toString());
            item.put("weight", metric.getWeight());
            item.put("bodyFat", metric.getBodyFat());
            bodyMetrics.add(item);
        }
        root.put("bodyMetrics", bodyMetrics);

        // 健身目标
        FitnessGoal goal = fitnessGoalDAO.findByUserId(userId);
        if (goal != null) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("goalName", goal.getGoalName());
            item.put("startDate", goal.getStartDate() == null ? null : goal.getStartDate().toString());
            item.put("endDate", goal.getEndDate() == null ? null : goal.getEndDate().toString());
            item.put("goalType", goal.getGoalType());
            item.put("targetWeight", goal.getTargetWeight());
            item.put("weeklyExerciseDays", goal.getWeeklyExerciseDays());
            item.put("dailyExerciseMinutes", goal.getDailyExerciseMinutes());
            item.put("dailyCaloriesGoal", goal.getDailyCaloriesGoal());
            item.put("dailyProteinGoal", goal.getDailyProteinGoal());
            item.put("dailyCarbohydrateGoal", goal.getDailyCarbohydrateGoal());
            item.put("dailyFatGoal", goal.getDailyFatGoal());
            root.put("goal", item);
        } else {
            root.put("goal", null);
        }

        Files.writeString(targetFile.toPath(), JsonUtil.toJson(root), StandardCharsets.UTF_8);

        return "自定义食物 " + customFoods.size() + " 个，饮食记录 " + dietRecords.size()
                + " 条，运动记录 " + exerciseRecords.size() + " 条，体重记录 "
                + bodyMetrics.size() + " 条" + (goal == null ? "，未设置健身目标" : "，健身目标 1 条");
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
        Map<String, Object> root;
        try {
            root = JsonUtil.parseObject(json);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("备份文件不是有效的 JSON 格式！");
        }
        if (!"FitLife".equals(root.get("app")) || !(root.get("version") instanceof Number)) {
            throw new IllegalArgumentException("备份文件格式不正确，请选择由 FitLife 导出的备份文件！");
        }

        List<Map<String, Object>> customFoods = mapList(root.get("customFoods"));
        List<Map<String, Object>> dietRecords = mapList(root.get("dietRecords"));
        List<Map<String, Object>> exerciseRecords = mapList(root.get("exerciseRecords"));
        List<Map<String, Object>> bodyMetrics = mapList(root.get("bodyMetrics"));
        Map<String, Object> goalMap = root.get("goal") instanceof Map
                ? castMap(root.get("goal")) : null;

        // 按外键依赖顺序清空当前账号旧数据：饮食记录 -> 自定义食物，其余独立表
        dietDAO.deleteByUserId(userId);
        exerciseRecordDAO.deleteByUserId(userId);
        bodyMetricDAO.deleteByUserId(userId);
        fitnessGoalDAO.deleteByUserId(userId);
        foodDAO.deleteCustomByUserId(userId);

        // 恢复自定义食物
        int foodCount = 0;
        for (Map<String, Object> item : customFoods) {
            String name = text(item.get("foodName"));
            if (name == null || name.isEmpty()) {
                continue;
            }
            Food food = new Food();
            food.setFoodName(name);
            food.setCategory(textOr(item.get("category"), "其他"));
            food.setUnit(textOr(item.get("unit"), "100g"));
            food.setCalories(decimal(item.get("calories"), BigDecimal.ZERO));
            food.setProtein(decimal(item.get("protein"), BigDecimal.ZERO));
            food.setCarbohydrate(decimal(item.get("carbohydrate"), BigDecimal.ZERO));
            food.setFat(decimal(item.get("fat"), BigDecimal.ZERO));
            food.setUserId(userId);
            if (foodDAO.insert(food)) {
                foodCount++;
            }
        }

        // 恢复饮食记录：按食物名称映射当前账号可见食物（内置 + 已恢复的自定义食物）
        int dietCount = 0;
        int skippedDiet = 0;
        for (Map<String, Object> item : dietRecords) {
            String foodName = text(item.get("foodName"));
            Food food = foodName == null ? null : foodDAO.findByName(foodName, userId);
            LocalDate date = parseDate(item.get("recordDate"));
            BigDecimal weight = decimal(item.get("foodWeight"), null);
            if (food == null || date == null
                    || weight == null || weight.compareTo(BigDecimal.ZERO) <= 0) {
                skippedDiet++;
                continue;
            }
            DietRecord record = dietService.calculateNutrition(food, weight);
            record.setUserId(userId);
            record.setMealType(textOr(item.get("mealType"), "加餐"));
            record.setRecordDate(date);
            record.setRecordTime(parseTime(item.get("recordTime")));
            if (dietDAO.insert(record)) {
                dietCount++;
            }
        }

        // 恢复运动记录
        int exerciseCount = 0;
        for (Map<String, Object> item : exerciseRecords) {
            String name = text(item.get("exerciseName"));
            LocalDate date = parseDate(item.get("exerciseDate"));
            Integer duration = parseInteger(item.get("duration"));
            if (name == null || name.isEmpty() || date == null || duration == null || duration <= 0) {
                continue;
            }
            ExerciseRecord record = new ExerciseRecord();
            record.setUserId(userId);
            record.setExerciseName(name);
            record.setExerciseType(textOr(item.get("exerciseType"), "其他"));
            record.setDuration(duration);
            record.setMet(decimal(item.get("met"), null));
            record.setCalories(decimal(item.get("calories"), null));
            record.setExerciseDate(date);
            record.setRemark(text(item.get("remark")));
            if (exerciseRecordDAO.insert(record)) {
                exerciseCount++;
            }
        }

        // 恢复体重 / 体脂率记录
        int metricCount = 0;
        for (Map<String, Object> item : bodyMetrics) {
            LocalDate date = parseDate(item.get("recordDate"));
            BigDecimal weight = decimal(item.get("weight"), null);
            BigDecimal bodyFat = decimal(item.get("bodyFat"), null);
            if (date == null || (weight == null && bodyFat == null)) {
                continue;
            }
            BodyMetric metric = new BodyMetric();
            metric.setUserId(userId);
            metric.setRecordDate(date);
            metric.setWeight(weight);
            metric.setBodyFat(bodyFat);
            if (bodyMetricDAO.upsert(metric)) {
                metricCount++;
            }
        }

        // 恢复健身目标
        int goalCount = 0;
        if (goalMap != null) {
            LocalDate start = parseDate(goalMap.get("startDate"));
            LocalDate end = parseDate(goalMap.get("endDate"));
            if (start == null) {
                start = LocalDate.now();
            }
            if (end == null || end.isBefore(start)) {
                end = start.plusDays(90);
            }
            Integer weeklyDays = parseInteger(goalMap.get("weeklyExerciseDays"));
            Integer dailyMinutes = parseInteger(goalMap.get("dailyExerciseMinutes"));
            if (weeklyDays == null || weeklyDays < 1 || weeklyDays > 7) {
                weeklyDays = 3;
            }
            if (dailyMinutes == null || dailyMinutes <= 0) {
                dailyMinutes = 30;
            }
            boolean saved = goalService.saveGoal(
                    userId,
                    textOr(goalMap.get("goalName"), "减脂塑形"),
                    start,
                    end,
                    text(goalMap.get("goalType")),
                    decimal(goalMap.get("targetWeight"), null),
                    weeklyDays,
                    dailyMinutes,
                    decimal(goalMap.get("dailyCaloriesGoal"), BigDecimal.ZERO),
                    decimal(goalMap.get("dailyProteinGoal"), BigDecimal.ZERO),
                    decimal(goalMap.get("dailyCarbohydrateGoal"), BigDecimal.ZERO),
                    decimal(goalMap.get("dailyFatGoal"), BigDecimal.ZERO)
            );
            if (saved) {
                goalCount = 1;
            }
        }

        return "自定义食物 " + foodCount + " 个，饮食记录 " + dietCount + " 条"
                + (skippedDiet > 0 ? "（跳过 " + skippedDiet + " 条无法匹配食物的记录）" : "")
                + "，运动记录 " + exerciseCount + " 条，体重记录 " + metricCount + " 条，健身目标 "
                + (goalCount > 0 ? "1 条" : "无");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> mapList(Object value) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                if (item instanceof Map) {
                    result.add((Map<String, Object>) item);
                }
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> castMap(Object value) {
        return (Map<String, Object>) value;
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private String textOr(Object value, String fallback) {
        String text = text(value);
        return text == null || text.isEmpty() ? fallback : text;
    }

    private BigDecimal decimal(Object value, BigDecimal fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private Integer parseInteger(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(value)).intValue();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private LocalDate parseDate(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(String.valueOf(value).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private LocalTime parseTime(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalTime.parse(text);
        } catch (Exception e) {
            return null;
        }
    }
}
