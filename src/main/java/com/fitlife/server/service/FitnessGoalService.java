
package com.fitlife.server.service;

import com.fitlife.dao.FitnessGoalDAO;
import com.fitlife.entity.FitnessGoal;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;

public class FitnessGoalService {

    private FitnessGoalDAO fitnessGoalDAO = new FitnessGoalDAO();
    private ExerciseService exerciseService = new ExerciseService();

    // 查询用户的健身目标
    public FitnessGoal getGoal(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return fitnessGoalDAO.findByUserId(userId);
    }

    // 保存健身目标（没有则新增，已有则修改）
    public boolean saveGoal(
            Long userId,
            Integer weeklyExerciseDays,
            Integer dailyExerciseMinutes,
            BigDecimal dailyCaloriesGoal,
            BigDecimal dailyProteinGoal,
            BigDecimal dailyCarbohydrateGoal,
            BigDecimal dailyFatGoal
    ) throws SQLException {

        return saveGoal(
                userId,
                "减脂塑形",
                LocalDate.now(),
                LocalDate.now().plusDays(90),
                weeklyExerciseDays,
                dailyExerciseMinutes,
                dailyCaloriesGoal,
                dailyProteinGoal,
                dailyCarbohydrateGoal,
                dailyFatGoal
        );
    }

    // 保存健身目标（含目标名称与周期，不带目标方向与目标体重）
    public boolean saveGoal(
            Long userId,
            String goalName,
            LocalDate startDate,
            LocalDate endDate,
            Integer weeklyExerciseDays,
            Integer dailyExerciseMinutes,
            BigDecimal dailyCaloriesGoal,
            BigDecimal dailyProteinGoal,
            BigDecimal dailyCarbohydrateGoal,
            BigDecimal dailyFatGoal
    ) throws SQLException {

        return saveGoal(
                userId,
                goalName,
                startDate,
                endDate,
                null,
                null,
                weeklyExerciseDays,
                dailyExerciseMinutes,
                dailyCaloriesGoal,
                dailyProteinGoal,
                dailyCarbohydrateGoal,
                dailyFatGoal
        );
    }

    // 保存健身目标（含目标方向与目标体重，完整参数）
    public boolean saveGoal(
            Long userId,
            String goalName,
            LocalDate startDate,
            LocalDate endDate,
            String goalType,
            BigDecimal targetWeight,
            Integer weeklyExerciseDays,
            Integer dailyExerciseMinutes,
            BigDecimal dailyCaloriesGoal,
            BigDecimal dailyProteinGoal,
            BigDecimal dailyCarbohydrateGoal,
            BigDecimal dailyFatGoal
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (goalName == null || goalName.trim().isEmpty()) {
            goalName = "减脂塑形";
        } else {
            goalName = goalName.trim();
        }

        if (goalName.length() > 50) {
            throw new IllegalArgumentException("目标名称不能超过 50 个字符！");
        }

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("目标周期不能为空！");
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("开始日期不能晚于结束日期！");
        }

        if (goalType != null && !goalType.trim().isEmpty()) {
            goalType = goalType.trim();
            if (!"减脂".equals(goalType) && !"维持".equals(goalType) && !"增肌".equals(goalType)) {
                throw new IllegalArgumentException("目标方向只能填写减脂、维持或增肌！");
            }
        } else {
            goalType = null;
        }

        if (targetWeight != null
                && (targetWeight.compareTo(new BigDecimal("20")) < 0
                || targetWeight.compareTo(new BigDecimal("300")) > 0)) {
            throw new IllegalArgumentException("目标体重必须在 20 到 300 kg 之间！");
        }

        if (weeklyExerciseDays == null
                || weeklyExerciseDays < 1 || weeklyExerciseDays > 7) {
            throw new IllegalArgumentException("每周运动天数必须在 1 到 7 之间！");
        }

        if (dailyExerciseMinutes == null || dailyExerciseMinutes <= 0) {
            throw new IllegalArgumentException("每日运动时长必须大于 0！");
        }

        if (dailyCaloriesGoal == null
                || dailyCaloriesGoal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("每日热量目标不能小于 0！");
        }

        if (dailyProteinGoal == null
                || dailyProteinGoal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("每日蛋白质目标不能小于 0！");
        }

        if (dailyCarbohydrateGoal == null
                || dailyCarbohydrateGoal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("每日碳水目标不能小于 0！");
        }

        if (dailyFatGoal == null
                || dailyFatGoal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("每日脂肪目标不能小于 0！");
        }

        FitnessGoal goal = new FitnessGoal();
        goal.setUserId(userId);
        goal.setGoalName(goalName);
        goal.setStartDate(startDate);
        goal.setEndDate(endDate);
        goal.setGoalType(goalType);
        goal.setTargetWeight(targetWeight);
        goal.setWeeklyExerciseDays(weeklyExerciseDays);
        goal.setDailyExerciseMinutes(dailyExerciseMinutes);
        goal.setDailyCaloriesGoal(dailyCaloriesGoal);
        goal.setDailyProteinGoal(dailyProteinGoal);
        goal.setDailyCarbohydrateGoal(dailyCarbohydrateGoal);
        goal.setDailyFatGoal(dailyFatGoal);

        FitnessGoal existing = fitnessGoalDAO.findByUserId(userId);

        // 没有目标则新增，已有目标则修改
        if (existing == null) {
            return fitnessGoalDAO.insert(goal);
        }

        goal.setId(existing.getId());
        return fitnessGoalDAO.update(goal);
    }

    // 判断用户某一周的运动次数是否达到目标
    public boolean isWeeklyExerciseGoalReached(
            Long userId,
            java.time.LocalDate dateInWeek
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (dateInWeek == null) {
            throw new IllegalArgumentException("查询日期不能为空！");
        }

        FitnessGoal goal = fitnessGoalDAO.findByUserId(userId);

        if (goal == null) {
            return false;
        }

        int weeklyCount = exerciseService.getWeeklyCount(userId, dateInWeek);

        return weeklyCount >= goal.getWeeklyExerciseDays();
    }

    // 判断用户某一天的运动时长是否达到目标
    public boolean isDailyExerciseGoalReached(
            Long userId,
            java.time.LocalDate exerciseDate
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (exerciseDate == null) {
            throw new IllegalArgumentException("查询日期不能为空！");
        }

        FitnessGoal goal = fitnessGoalDAO.findByUserId(userId);

        if (goal == null) {
            return false;
        }

        int dailyDuration = exerciseService.getDailyDuration(userId, exerciseDate);

        return dailyDuration >= goal.getDailyExerciseMinutes();
    }

}
