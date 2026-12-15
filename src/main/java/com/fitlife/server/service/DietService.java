
package com.fitlife.server.service;

import com.fitlife.dao.DietDAO;
import com.fitlife.dao.FoodDAO;
import com.fitlife.entity.DailyNutritionSummary;
import com.fitlife.entity.DietRecord;
import com.fitlife.entity.Food;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

public class DietService {

    private FoodDAO foodDAO = new FoodDAO();
    private DietDAO dietDAO = new DietDAO();

    // 根据食物重量计算营养数据
    public DietRecord calculateNutrition(Food food, BigDecimal weight) {

        // 计算比例：食用重量 / 100
        BigDecimal ratio = weight.divide(
                new BigDecimal("100"), 4, RoundingMode.HALF_UP
        );

        // 创建饮食记录对象
        DietRecord record = new DietRecord();

        // 设置食物 ID 和食用重量
        record.setFoodId(food.getId());
        record.setFoodWeight(weight);

        // 计算热量
        record.setCalories(
                food.getCalories().multiply(ratio)
        );

        // 计算蛋白质
        record.setProtein(
                food.getProtein().multiply(ratio)
        );

        // 计算碳水化合物
        record.setCarbohydrate(
                food.getCarbohydrate().multiply(ratio)
        );

        // 计算脂肪
        record.setFat(
                food.getFat().multiply(ratio)
        );

        return record;
    }

    // 新增饮食记录（传入记录对象，自动计算营养数据后保存）
    public boolean addDiet(DietRecord record) throws SQLException {

        if (record == null) {
            throw new IllegalArgumentException("饮食记录不能为空！");
        }

        // 检查用户 ID
        if (record.getUserId() == null || record.getUserId() <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        // 检查食物 ID
        if (record.getFoodId() == null || record.getFoodId() <= 0) {
            throw new IllegalArgumentException("食物 ID 不合法！");
        }

        // 检查用餐类型
        if (record.getMealType() == null || record.getMealType().trim().isEmpty()) {
            throw new IllegalArgumentException("用餐类型不能为空！");
        }
        record.setMealType(record.getMealType().trim());
        if (record.getMealType().length() > 20) {
            throw new IllegalArgumentException("用餐类型不能超过 20 个字符！");
        }

        // 检查食用重量
        if (record.getFoodWeight() == null
                || record.getFoodWeight().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("食用重量必须大于 0！");
        }
        if (record.getFoodWeight().compareTo(new BigDecimal("5000")) > 0) {
            throw new IllegalArgumentException("食用重量不能超过 5000 克！");
        }

        // 检查日期
        if (record.getRecordDate() == null) {
            throw new IllegalArgumentException("饮食记录日期不能为空！");
        }
        if (record.getRecordDate().isAfter(java.time.LocalDate.now())) {
            throw new IllegalArgumentException("饮食记录日期不能晚于今天！");
        }

        // 根据食物 ID 查询食物信息
        Food food = foodDAO.findById(record.getFoodId());

        if (food == null) {
            throw new IllegalArgumentException("没有找到对应的食物！");
        }

        // 自动计算营养数据
        DietRecord calculated = calculateNutrition(food, record.getFoodWeight());

        // 设置其他记录信息（记录时间未指定时取当前时间）
        calculated.setUserId(record.getUserId());
        calculated.setMealType(record.getMealType());
        calculated.setRecordDate(record.getRecordDate());
        calculated.setRecordTime(record.getRecordTime() == null
                ? java.time.LocalTime.now() : record.getRecordTime());

        // 保存到数据库
        return dietDAO.insert(calculated);
    }

    // 按天汇总日期范围内的摄入热量（千卡），返回 日期 -> 总热量
    public java.util.Map<java.time.LocalDate, java.math.BigDecimal> getDailyCaloriesRange(
            Long userId,
            java.time.LocalDate startDate,
            java.time.LocalDate endDate
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("查询日期不能为空！");
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("开始日期不能晚于结束日期！");
        }

        return dietDAO.findDailyCaloriesByUserIdAndDateRange(userId, startDate, endDate);
    }

    // 新增饮食记录（按字段传参的便捷方式，记录时间取当前时间）
    public boolean addDietRecord(
            Long userId,
            Long foodId,
            String mealType,
            BigDecimal weight,
            java.time.LocalDate recordDate
    ) throws SQLException {

        return addDietRecord(userId, foodId, mealType, weight, recordDate,
                java.time.LocalTime.now());
    }

    // 新增饮食记录（带真实记录时间）
    public boolean addDietRecord(
            Long userId,
            Long foodId,
            String mealType,
            BigDecimal weight,
            java.time.LocalDate recordDate,
            java.time.LocalTime recordTime
    ) throws SQLException {

        DietRecord record = new DietRecord();
        record.setUserId(userId);
        record.setFoodId(foodId);
        record.setMealType(mealType);
        record.setFoodWeight(weight);
        record.setRecordDate(recordDate);
        record.setRecordTime(recordTime);

        return addDiet(record);
    }

    // 查询用户的全部饮食记录
    public List<DietRecord> getAll(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return dietDAO.findByUserId(userId);
    }

    // 查询用户某一天的饮食记录
    public List<DietRecord> getByDate(
            Long userId,
            java.time.LocalDate recordDate
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (recordDate == null) {
            throw new IllegalArgumentException("查询日期不能为空！");
        }

        return dietDAO.findByUserIdAndDate(userId, recordDate);
    }

    // 修改饮食记录（会根据新的食物和重量重新计算营养数据）
    public boolean update(
            Long id,
            Long userId,
            Long foodId,
            String mealType,
            BigDecimal weight,
            java.time.LocalDate recordDate
    ) throws SQLException {

        return update(id, userId, foodId, mealType, weight, recordDate, null);
    }

    // 修改饮食记录（带记录时间，时间传 null 时保持为空）
    public boolean update(
            Long id,
            Long userId,
            Long foodId,
            String mealType,
            BigDecimal weight,
            java.time.LocalDate recordDate,
            java.time.LocalTime recordTime
    ) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("记录 ID 不合法！");
        }

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (foodId == null || foodId <= 0) {
            throw new IllegalArgumentException("食物 ID 不合法！");
        }

        if (mealType == null || mealType.trim().isEmpty()) {
            throw new IllegalArgumentException("用餐类型不能为空！");
        }
        if (mealType.trim().length() > 20) {
            throw new IllegalArgumentException("用餐类型不能超过 20 个字符！");
        }

        if (weight == null || weight.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("食用重量必须大于 0！");
        }
        if (weight.compareTo(new BigDecimal("5000")) > 0) {
            throw new IllegalArgumentException("食用重量不能超过 5000 克！");
        }

        if (recordDate == null) {
            throw new IllegalArgumentException("饮食记录日期不能为空！");
        }
        if (recordDate.isAfter(java.time.LocalDate.now())) {
            throw new IllegalArgumentException("饮食记录日期不能晚于今天！");
        }

        Food food = foodDAO.findById(foodId);

        if (food == null) {
            throw new IllegalArgumentException("没有找到对应的食物！");
        }

        DietRecord record = calculateNutrition(food, weight);
        record.setId(id);
        record.setUserId(userId);
        record.setMealType(mealType.trim());
        record.setRecordDate(recordDate);
        record.setRecordTime(recordTime);

        return dietDAO.update(record);
    }

    // 删除饮食记录（只能删除自己的记录）
    public boolean delete(Long id, Long userId) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("记录 ID 不合法！");
        }

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return dietDAO.deleteByIdAndUserId(id, userId);
    }

    // 查询用户最近吃过的食物 ID 列表（按最近食用时间倒序），用于添加饮食时优先展示
    public List<Long> getRecentFoodIds(Long userId, int limit) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return dietDAO.findRecentFoodIds(userId, limit);
    }

    // 删除某个用户的全部饮食记录（导入备份前清空当前账号数据）
    public int deleteAllByUserId(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return dietDAO.deleteByUserId(userId);
    }

    // 统计用户某一天摄入的总热量、蛋白质、碳水化合物和脂肪
    public DailyNutritionSummary getDailySummary(
            Long userId,
            java.time.LocalDate recordDate
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (recordDate == null) {
            throw new IllegalArgumentException("统计日期不能为空！");
        }

        return dietDAO.sumByUserIdAndDate(userId, recordDate);
    }

    // 统计用户某一天摄入的总热量（千卡）
    public BigDecimal getDailyCalories(
            Long userId,
            java.time.LocalDate recordDate
    ) throws SQLException {

        return getDailySummary(userId, recordDate).getTotalCalories();
    }

    // 统计用户某一周有饮食记录的天数，dateInWeek 为本周任意一天
    public int getWeeklyRecordDays(
            Long userId,
            java.time.LocalDate dateInWeek
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (dateInWeek == null) {
            throw new IllegalArgumentException("统计日期不能为空！");
        }

        java.time.LocalDate weekStart = getWeekStart(dateInWeek);
        java.time.LocalDate weekEnd = weekStart.plusDays(6);

        return dietDAO.countDaysByUserIdAndDateRange(userId, weekStart, weekEnd);
    }

    // 统计用户某一周摄入的总热量（千卡）
    public BigDecimal getWeeklyCalories(
            Long userId,
            java.time.LocalDate dateInWeek
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (dateInWeek == null) {
            throw new IllegalArgumentException("统计日期不能为空！");
        }

        java.time.LocalDate weekStart = getWeekStart(dateInWeek);
        java.time.LocalDate weekEnd = weekStart.plusDays(6);

        return dietDAO.sumCaloriesByUserIdAndDateRange(userId, weekStart, weekEnd);
    }

    // 获取某一天所在周的周一
    private java.time.LocalDate getWeekStart(java.time.LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

}
