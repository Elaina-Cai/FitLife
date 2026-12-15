package com.fitlife.service;

import com.fitlife.entity.FitnessGoal;
import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健身目标服务（客户端）：通过 HTTP 调用服务端读写健身目标与达标判断。
 */
public class FitnessGoalService {

    // 查询用户的健身目标
    public FitnessGoal getGoal(Long userId) throws SQLException {
        return ApiJson.goalFromMap(ApiJson.asMap(ApiClient.get("/api/goal").get("goal")));
    }

    // 保存健身目标（没有则新增，已有则修改）
    public boolean saveGoal(Long userId, Integer weeklyExerciseDays, Integer dailyExerciseMinutes,
                            BigDecimal dailyCaloriesGoal, BigDecimal dailyProteinGoal,
                            BigDecimal dailyCarbohydrateGoal, BigDecimal dailyFatGoal) throws SQLException {
        return saveGoal(userId, "减脂塑形", LocalDate.now(), LocalDate.now().plusDays(90),
                weeklyExerciseDays, dailyExerciseMinutes,
                dailyCaloriesGoal, dailyProteinGoal, dailyCarbohydrateGoal, dailyFatGoal);
    }

    // 保存健身目标（含目标名称与周期，不带目标方向与目标体重）
    public boolean saveGoal(Long userId, String goalName, LocalDate startDate, LocalDate endDate,
                            Integer weeklyExerciseDays, Integer dailyExerciseMinutes,
                            BigDecimal dailyCaloriesGoal, BigDecimal dailyProteinGoal,
                            BigDecimal dailyCarbohydrateGoal, BigDecimal dailyFatGoal) throws SQLException {
        return saveGoal(userId, goalName, startDate, endDate, null, null,
                weeklyExerciseDays, dailyExerciseMinutes,
                dailyCaloriesGoal, dailyProteinGoal, dailyCarbohydrateGoal, dailyFatGoal);
    }

    // 保存健身目标（含目标方向与目标体重，完整参数）
    public boolean saveGoal(Long userId, String goalName, LocalDate startDate, LocalDate endDate,
                            String goalType, BigDecimal targetWeight,
                            Integer weeklyExerciseDays, Integer dailyExerciseMinutes,
                            BigDecimal dailyCaloriesGoal, BigDecimal dailyProteinGoal,
                            BigDecimal dailyCarbohydrateGoal, BigDecimal dailyFatGoal) throws SQLException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("goalName", goalName);
        body.put("startDate", ApiJson.date(startDate));
        body.put("endDate", ApiJson.date(endDate));
        body.put("goalType", goalType);
        body.put("targetWeight", ApiJson.dec(targetWeight));
        body.put("weeklyExerciseDays", weeklyExerciseDays);
        body.put("dailyExerciseMinutes", dailyExerciseMinutes);
        body.put("dailyCaloriesGoal", ApiJson.dec(dailyCaloriesGoal));
        body.put("dailyProteinGoal", ApiJson.dec(dailyProteinGoal));
        body.put("dailyCarbohydrateGoal", ApiJson.dec(dailyCarbohydrateGoal));
        body.put("dailyFatGoal", ApiJson.dec(dailyFatGoal));
        return Boolean.TRUE.equals(ApiClient.post("/api/goal", body).get("success"));
    }

    // 判断用户某一周的运动次数是否达到目标
    public boolean isWeeklyExerciseGoalReached(Long userId, LocalDate dateInWeek) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/goal/weekly-reached",
                ApiClient.query("date", ApiJson.date(dateInWeek)));
        return Boolean.TRUE.equals(result.get("reached"));
    }

    // 判断用户某一天的运动时长是否达到目标
    public boolean isDailyExerciseGoalReached(Long userId, LocalDate exerciseDate) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/goal/daily-reached",
                ApiClient.query("date", ApiJson.date(exerciseDate)));
        return Boolean.TRUE.equals(result.get("reached"));
    }
}
