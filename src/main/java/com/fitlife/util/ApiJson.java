package com.fitlife.util;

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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 客户端与服务端之间传输实体时使用的 JSON 映射工具：
 * 实体 -> Map（交给 JsonUtil 序列化），Map -> 实体（从 JsonUtil 解析结果还原）。
 * 日期时间统一使用 ISO 文本，BigDecimal 统一转为不带科学计数法的字符串以保持精度。
 */
public final class ApiJson {

    private ApiJson() {
    }

    // ==================== 基础类型转换 ====================

    // 转字符串（保留原样，null 安全）
    public static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    // 转 Long
    public static Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        return new BigDecimal(text).longValue();
    }

    // 转 Integer
    public static Integer toInt(Object value) {
        Long number = toLong(value);
        return number == null ? null : number.intValue();
    }

    // 转 BigDecimal（空值或空串返回 null）
    public static BigDecimal toDecimal(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        return new BigDecimal(text);
    }

    // BigDecimal 转字符串（去掉末尾多余的 0，避免科学计数法）
    public static String dec(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    // 转 LocalDate
    public static LocalDate toDate(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        return LocalDate.parse(text);
    }

    // 转 LocalTime
    public static LocalTime toTime(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        return LocalTime.parse(text);
    }

    // 转 LocalDateTime
    public static LocalDateTime toDateTime(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        return LocalDateTime.parse(text.replace(' ', 'T'));
    }

    // LocalDate 转字符串
    public static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    // LocalTime 转字符串
    public static String time(LocalTime value) {
        return value == null ? null : value.toString();
    }

    // LocalDateTime 转字符串
    public static String dateTime(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    // 取嵌套对象
    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object value) {
        if (value instanceof Map) {
            return (Map<String, Object>) value;
        }
        return null;
    }

    // 取对象数组中的每个对象
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> asMapList(Object value) {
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

    // ==================== 实体 <-> Map ====================

    // User：不向前端传输密码哈希
    public static Map<String, Object> userToMap(User user) {
        if (user == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("username", user.getUsername());
        map.put("nickname", user.getNickname());
        map.put("height", dec(user.getHeight()));
        map.put("weight", dec(user.getWeight()));
        map.put("age", user.getAge());
        map.put("gender", user.getGender());
        map.put("avatar", user.getAvatar());
        map.put("createTime", dateTime(user.getCreateTime()));
        return map;
    }

    public static User userFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        User user = new User();
        user.setId(toLong(map.get("id")));
        user.setUsername(str(map.get("username")));
        user.setNickname(str(map.get("nickname")));
        user.setHeight(toDecimal(map.get("height")));
        user.setWeight(toDecimal(map.get("weight")));
        user.setAge(toInt(map.get("age")));
        user.setGender(str(map.get("gender")));
        user.setAvatar(str(map.get("avatar")));
        user.setCreateTime(toDateTime(map.get("createTime")));
        return user;
    }

    public static Map<String, Object> foodToMap(Food food) {
        if (food == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", food.getId());
        map.put("foodName", food.getFoodName());
        map.put("category", food.getCategory());
        map.put("calories", dec(food.getCalories()));
        map.put("protein", dec(food.getProtein()));
        map.put("carbohydrate", dec(food.getCarbohydrate()));
        map.put("fat", dec(food.getFat()));
        map.put("imageName", food.getImageName());
        map.put("unit", food.getUnit());
        map.put("userId", food.getUserId());
        map.put("createTime", dateTime(food.getCreateTime()));
        return map;
    }

    public static Food foodFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        Food food = new Food();
        food.setId(toLong(map.get("id")));
        food.setFoodName(str(map.get("foodName")));
        food.setCategory(str(map.get("category")));
        food.setCalories(toDecimal(map.get("calories")));
        food.setProtein(toDecimal(map.get("protein")));
        food.setCarbohydrate(toDecimal(map.get("carbohydrate")));
        food.setFat(toDecimal(map.get("fat")));
        food.setImageName(str(map.get("imageName")));
        food.setUnit(str(map.get("unit")));
        food.setUserId(toLong(map.get("userId")));
        food.setCreateTime(toDateTime(map.get("createTime")));
        return food;
    }

    public static Map<String, Object> dietRecordToMap(DietRecord record) {
        if (record == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", record.getId());
        map.put("userId", record.getUserId());
        map.put("foodId", record.getFoodId());
        map.put("mealType", record.getMealType());
        map.put("foodWeight", dec(record.getFoodWeight()));
        map.put("calories", dec(record.getCalories()));
        map.put("protein", dec(record.getProtein()));
        map.put("carbohydrate", dec(record.getCarbohydrate()));
        map.put("fat", dec(record.getFat()));
        map.put("recordDate", date(record.getRecordDate()));
        map.put("recordTime", time(record.getRecordTime()));
        map.put("createTime", dateTime(record.getCreateTime()));
        return map;
    }

    public static DietRecord dietRecordFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        DietRecord record = new DietRecord();
        record.setId(toLong(map.get("id")));
        record.setUserId(toLong(map.get("userId")));
        record.setFoodId(toLong(map.get("foodId")));
        record.setMealType(str(map.get("mealType")));
        record.setFoodWeight(toDecimal(map.get("foodWeight")));
        record.setCalories(toDecimal(map.get("calories")));
        record.setProtein(toDecimal(map.get("protein")));
        record.setCarbohydrate(toDecimal(map.get("carbohydrate")));
        record.setFat(toDecimal(map.get("fat")));
        record.setRecordDate(toDate(map.get("recordDate")));
        record.setRecordTime(toTime(map.get("recordTime")));
        record.setCreateTime(toDateTime(map.get("createTime")));
        return record;
    }

    public static Map<String, Object> exerciseRecordToMap(ExerciseRecord record) {
        if (record == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", record.getId());
        map.put("userId", record.getUserId());
        map.put("exerciseName", record.getExerciseName());
        map.put("exerciseType", record.getExerciseType());
        map.put("duration", record.getDuration());
        map.put("met", dec(record.getMet()));
        map.put("calories", dec(record.getCalories()));
        map.put("exerciseDate", date(record.getExerciseDate()));
        map.put("remark", record.getRemark());
        map.put("createTime", dateTime(record.getCreateTime()));
        return map;
    }

    public static ExerciseRecord exerciseRecordFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        ExerciseRecord record = new ExerciseRecord();
        record.setId(toLong(map.get("id")));
        record.setUserId(toLong(map.get("userId")));
        record.setExerciseName(str(map.get("exerciseName")));
        record.setExerciseType(str(map.get("exerciseType")));
        record.setDuration(toInt(map.get("duration")));
        record.setMet(toDecimal(map.get("met")));
        record.setCalories(toDecimal(map.get("calories")));
        record.setExerciseDate(toDate(map.get("exerciseDate")));
        record.setRemark(str(map.get("remark")));
        record.setCreateTime(toDateTime(map.get("createTime")));
        return record;
    }

    public static Map<String, Object> bodyMetricToMap(BodyMetric metric) {
        if (metric == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", metric.getId());
        map.put("userId", metric.getUserId());
        map.put("recordDate", date(metric.getRecordDate()));
        map.put("weight", dec(metric.getWeight()));
        map.put("bodyFat", dec(metric.getBodyFat()));
        map.put("createTime", dateTime(metric.getCreateTime()));
        return map;
    }

    public static BodyMetric bodyMetricFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        BodyMetric metric = new BodyMetric();
        metric.setId(toLong(map.get("id")));
        metric.setUserId(toLong(map.get("userId")));
        metric.setRecordDate(toDate(map.get("recordDate")));
        metric.setWeight(toDecimal(map.get("weight")));
        metric.setBodyFat(toDecimal(map.get("bodyFat")));
        metric.setCreateTime(toDateTime(map.get("createTime")));
        return metric;
    }

    public static Map<String, Object> goalToMap(FitnessGoal goal) {
        if (goal == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", goal.getId());
        map.put("userId", goal.getUserId());
        map.put("goalName", goal.getGoalName());
        map.put("startDate", date(goal.getStartDate()));
        map.put("endDate", date(goal.getEndDate()));
        map.put("goalType", goal.getGoalType());
        map.put("targetWeight", dec(goal.getTargetWeight()));
        map.put("weeklyExerciseDays", goal.getWeeklyExerciseDays());
        map.put("dailyExerciseMinutes", goal.getDailyExerciseMinutes());
        map.put("dailyCaloriesGoal", dec(goal.getDailyCaloriesGoal()));
        map.put("dailyProteinGoal", dec(goal.getDailyProteinGoal()));
        map.put("dailyCarbohydrateGoal", dec(goal.getDailyCarbohydrateGoal()));
        map.put("dailyFatGoal", dec(goal.getDailyFatGoal()));
        map.put("createTime", dateTime(goal.getCreateTime()));
        map.put("updateTime", dateTime(goal.getUpdateTime()));
        return map;
    }

    public static FitnessGoal goalFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        FitnessGoal goal = new FitnessGoal();
        goal.setId(toLong(map.get("id")));
        goal.setUserId(toLong(map.get("userId")));
        goal.setGoalName(str(map.get("goalName")));
        goal.setStartDate(toDate(map.get("startDate")));
        goal.setEndDate(toDate(map.get("endDate")));
        goal.setGoalType(str(map.get("goalType")));
        goal.setTargetWeight(toDecimal(map.get("targetWeight")));
        goal.setWeeklyExerciseDays(toInt(map.get("weeklyExerciseDays")));
        goal.setDailyExerciseMinutes(toInt(map.get("dailyExerciseMinutes")));
        goal.setDailyCaloriesGoal(toDecimal(map.get("dailyCaloriesGoal")));
        goal.setDailyProteinGoal(toDecimal(map.get("dailyProteinGoal")));
        goal.setDailyCarbohydrateGoal(toDecimal(map.get("dailyCarbohydrateGoal")));
        goal.setDailyFatGoal(toDecimal(map.get("dailyFatGoal")));
        goal.setCreateTime(toDateTime(map.get("createTime")));
        goal.setUpdateTime(toDateTime(map.get("updateTime")));
        return goal;
    }

    public static Map<String, Object> summaryToMap(DailyNutritionSummary summary) {
        if (summary == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", summary.getUserId());
        map.put("recordDate", date(summary.getRecordDate()));
        map.put("recordCount", summary.getRecordCount());
        map.put("totalCalories", dec(summary.getTotalCalories()));
        map.put("totalProtein", dec(summary.getTotalProtein()));
        map.put("totalCarbohydrate", dec(summary.getTotalCarbohydrate()));
        map.put("totalFat", dec(summary.getTotalFat()));
        return map;
    }

    public static DailyNutritionSummary summaryFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        DailyNutritionSummary summary = new DailyNutritionSummary();
        summary.setUserId(toLong(map.get("userId")));
        summary.setRecordDate(toDate(map.get("recordDate")));
        Integer count = toInt(map.get("recordCount"));
        summary.setRecordCount(count == null ? 0 : count);
        summary.setTotalCalories(toDecimal(map.get("totalCalories")));
        summary.setTotalProtein(toDecimal(map.get("totalProtein")));
        summary.setTotalCarbohydrate(toDecimal(map.get("totalCarbohydrate")));
        summary.setTotalFat(toDecimal(map.get("totalFat")));
        return summary;
    }

    public static Map<String, Object> aiConfigToMap(AiConfig config) {
        if (config == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", config.getId());
        map.put("userId", config.getUserId());
        map.put("baseUrl", config.getBaseUrl());
        map.put("apiKey", config.getApiKey());
        map.put("model", config.getModel());
        map.put("createTime", dateTime(config.getCreateTime()));
        map.put("updateTime", dateTime(config.getUpdateTime()));
        return map;
    }

    public static AiConfig aiConfigFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        AiConfig config = new AiConfig();
        config.setId(toLong(map.get("id")));
        config.setUserId(toLong(map.get("userId")));
        config.setBaseUrl(str(map.get("baseUrl")));
        config.setApiKey(str(map.get("apiKey")));
        config.setModel(str(map.get("model")));
        config.setCreateTime(toDateTime(map.get("createTime")));
        config.setUpdateTime(toDateTime(map.get("updateTime")));
        return config;
    }

    public static Map<String, Object> aiHistoryToMap(AiHistory history) {
        if (history == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", history.getId());
        map.put("userId", history.getUserId());
        map.put("analysisType", history.getAnalysisType());
        map.put("model", history.getModel());
        map.put("content", history.getContent());
        map.put("createTime", dateTime(history.getCreateTime()));
        return map;
    }

    public static AiHistory aiHistoryFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        AiHistory history = new AiHistory();
        history.setId(toLong(map.get("id")));
        history.setUserId(toLong(map.get("userId")));
        history.setAnalysisType(str(map.get("analysisType")));
        history.setModel(str(map.get("model")));
        history.setContent(str(map.get("content")));
        history.setCreateTime(toDateTime(map.get("createTime")));
        return history;
    }

    public static Map<String, Object> templateToMap(ExerciseTemplate template) {
        if (template == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", template.getId());
        map.put("name", template.getName());
        map.put("category", template.getCategory());
        map.put("duration", template.getDuration());
        map.put("description", template.getDescription());
        map.put("imageName", template.getImageName());
        map.put("goalMode", template.getGoalMode());
        map.put("sortOrder", template.getSortOrder());
        return map;
    }

    public static ExerciseTemplate templateFromMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        ExerciseTemplate template = new ExerciseTemplate();
        template.setId(toLong(map.get("id")));
        template.setName(str(map.get("name")));
        template.setCategory(str(map.get("category")));
        template.setDuration(toInt(map.get("duration")));
        template.setDescription(str(map.get("description")));
        template.setImageName(str(map.get("imageName")));
        template.setGoalMode(str(map.get("goalMode")));
        template.setSortOrder(toInt(map.get("sortOrder")));
        return template;
    }
}
