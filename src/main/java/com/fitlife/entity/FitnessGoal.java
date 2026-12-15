
package com.fitlife.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class FitnessGoal {

    private Long id;
    private Long userId;
    private String goalName;
    private LocalDate startDate;
    private LocalDate endDate;
    private String goalType;
    private BigDecimal targetWeight;
    private Integer weeklyExerciseDays;
    private Integer dailyExerciseMinutes;
    private BigDecimal dailyCaloriesGoal;
    private BigDecimal dailyProteinGoal;
    private BigDecimal dailyCarbohydrateGoal;
    private BigDecimal dailyFatGoal;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public FitnessGoal() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getGoalName() {
        return goalName;
    }

    public void setGoalName(String goalName) {
        this.goalName = goalName;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public String getGoalType() {
        return goalType;
    }

    public void setGoalType(String goalType) {
        this.goalType = goalType;
    }

    public BigDecimal getTargetWeight() {
        return targetWeight;
    }

    public void setTargetWeight(BigDecimal targetWeight) {
        this.targetWeight = targetWeight;
    }

    public Integer getWeeklyExerciseDays() {
        return weeklyExerciseDays;
    }

    public void setWeeklyExerciseDays(Integer weeklyExerciseDays) {
        this.weeklyExerciseDays = weeklyExerciseDays;
    }

    public Integer getDailyExerciseMinutes() {
        return dailyExerciseMinutes;
    }

    public void setDailyExerciseMinutes(Integer dailyExerciseMinutes) {
        this.dailyExerciseMinutes = dailyExerciseMinutes;
    }

    public BigDecimal getDailyCaloriesGoal() {
        return dailyCaloriesGoal;
    }

    public void setDailyCaloriesGoal(BigDecimal dailyCaloriesGoal) {
        this.dailyCaloriesGoal = dailyCaloriesGoal;
    }

    public BigDecimal getDailyProteinGoal() {
        return dailyProteinGoal;
    }

    public void setDailyProteinGoal(BigDecimal dailyProteinGoal) {
        this.dailyProteinGoal = dailyProteinGoal;
    }

    public BigDecimal getDailyCarbohydrateGoal() {
        return dailyCarbohydrateGoal;
    }

    public void setDailyCarbohydrateGoal(BigDecimal dailyCarbohydrateGoal) {
        this.dailyCarbohydrateGoal = dailyCarbohydrateGoal;
    }

    public BigDecimal getDailyFatGoal() {
        return dailyFatGoal;
    }

    public void setDailyFatGoal(BigDecimal dailyFatGoal) {
        this.dailyFatGoal = dailyFatGoal;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}
