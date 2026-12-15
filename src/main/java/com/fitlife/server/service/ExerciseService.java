
package com.fitlife.server.service;

import com.fitlife.dao.BodyMetricDAO;
import com.fitlife.dao.ExerciseRecordDAO;
import com.fitlife.dao.UserDAO;
import com.fitlife.entity.BodyMetric;
import com.fitlife.entity.ExerciseRecord;
import com.fitlife.entity.User;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ExerciseService {

    private ExerciseRecordDAO exerciseRecordDAO = new ExerciseRecordDAO();
    private ExerciseMetService exerciseMetService = new ExerciseMetService();
    private BodyMetricDAO bodyMetricDAO = new BodyMetricDAO();
    private UserDAO userDAO = new UserDAO();

    // 新增运动记录（传入记录对象）
    public boolean addExercise(ExerciseRecord record) throws SQLException {

        if (record == null) {
            throw new IllegalArgumentException("运动记录不能为空！");
        }

        // 检查用户 ID
        if (record.getUserId() == null || record.getUserId() <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        // 校验并规范化运动名称、类型、时长、日期、备注
        validateAndNormalize(record);

        // 按 MET 公式补全消耗快照（体重优先取最近一次身体指标，没有则取用户资料体重）
        fillMetAndCalories(record);

        return exerciseRecordDAO.insert(record);
    }

    // 校验运动记录字段并去除首尾空格：限制长度、时长上限，且运动日期不能晚于今天
    private void validateAndNormalize(ExerciseRecord record) {

        String name = record.getExerciseName() == null ? "" : record.getExerciseName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("运动名称不能为空！");
        }
        if (name.length() > 100) {
            throw new IllegalArgumentException("运动名称不能超过 100 个字符！");
        }
        record.setExerciseName(name);

        String type = record.getExerciseType() == null ? "" : record.getExerciseType().trim();
        if (type.isEmpty()) {
            throw new IllegalArgumentException("运动类型不能为空！");
        }
        if (type.length() > 50) {
            throw new IllegalArgumentException("运动类型不能超过 50 个字符！");
        }
        record.setExerciseType(type);

        if (record.getDuration() == null || record.getDuration() <= 0) {
            throw new IllegalArgumentException("运动时长必须大于 0！");
        }
        if (record.getDuration() > 600) {
            throw new IllegalArgumentException("运动时长不能超过 600 分钟！");
        }

        if (record.getExerciseDate() == null) {
            throw new IllegalArgumentException("运动日期不能为空！");
        }
        if (record.getExerciseDate().isAfter(java.time.LocalDate.now())) {
            throw new IllegalArgumentException("运动日期不能晚于今天！");
        }

        String remark = record.getRemark() == null ? null : record.getRemark().trim();
        if (remark != null && remark.length() > 500) {
            throw new IllegalArgumentException("备注不能超过 500 个字符！");
        }
        record.setRemark(remark);
    }

    // 补全 MET 系数与运动消耗快照
    private void fillMetAndCalories(ExerciseRecord record) throws SQLException {

        if (record.getMet() == null) {
            record.setMet(exerciseMetService.getMet(
                    record.getExerciseName(), record.getExerciseType()));
        }

        if (record.getCalories() == null) {
            BigDecimal weight = getCurrentWeight(record.getUserId());
            record.setCalories(exerciseMetService.calculateCalories(
                    record.getMet(), weight, record.getDuration()));
        }
    }

    // 新增运动记录（按字段传参的便捷方式）
    public boolean addExerciseRecord(
            Long userId,
            String exerciseName,
            String exerciseType,
            Integer duration,
            java.time.LocalDate exerciseDate,
            String remark
    ) throws SQLException {

        ExerciseRecord record = new ExerciseRecord();
        record.setUserId(userId);
        record.setExerciseName(exerciseName);
        record.setExerciseType(exerciseType);
        record.setDuration(duration);
        record.setExerciseDate(exerciseDate);
        record.setRemark(remark);

        return addExercise(record);
    }

    // 查询用户的全部运动记录
    public List<ExerciseRecord> getAll(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return exerciseRecordDAO.findByUserId(userId);
    }

    // 查询用户某一天的运动记录
    public List<ExerciseRecord> getByDate(
            Long userId,
            java.time.LocalDate exerciseDate
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (exerciseDate == null) {
            throw new IllegalArgumentException("查询日期不能为空！");
        }

        return exerciseRecordDAO.findByUserIdAndDate(userId, exerciseDate);
    }

    // 修改运动记录（只能修改自己的记录）
    public boolean update(
            Long id,
            Long userId,
            String exerciseName,
            String exerciseType,
            Integer duration,
            java.time.LocalDate exerciseDate,
            String remark
    ) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("记录 ID 不合法！");
        }

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        ExerciseRecord record = new ExerciseRecord();
        record.setId(id);
        record.setUserId(userId);
        record.setExerciseName(exerciseName);
        record.setExerciseType(exerciseType);
        record.setDuration(duration);
        record.setExerciseDate(exerciseDate);
        record.setRemark(remark);

        // 修改时同样校验边界，避免绕过新增时的限制
        validateAndNormalize(record);

        // 项目或时长变化后按同一公式重算消耗
        fillMetAndCalories(record);

        return exerciseRecordDAO.update(record);
    }

    // 删除运动记录（只能删除自己的记录）
    public boolean delete(Long id, Long userId) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("记录 ID 不合法！");
        }

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return exerciseRecordDAO.deleteByIdAndUserId(id, userId);
    }

    // 统计用户某一天的运动总时长（分钟）
    public int getDailyDuration(
            Long userId,
            java.time.LocalDate exerciseDate
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (exerciseDate == null) {
            throw new IllegalArgumentException("统计日期不能为空！");
        }

        return exerciseRecordDAO.sumDurationByUserIdAndDate(userId, exerciseDate);
    }

    // 统计用户某一周的运动总时长（分钟），dateInWeek 为本周任意一天
    public int getWeeklyDuration(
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

        return exerciseRecordDAO.sumDurationByUserIdAndDateRange(
                userId, weekStart, weekEnd
        );
    }

    // 统计用户某一周的运动次数
    public int getWeeklyCount(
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

        return exerciseRecordDAO.countByUserIdAndDateRange(
                userId, weekStart, weekEnd
        );
    }

    // 统计用户某一周相对上周的运动时长变化（分钟），正数为增加，负数为减少
    public int getWeeklyDurationChange(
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

        int thisWeekDuration = exerciseRecordDAO.sumDurationByUserIdAndDateRange(
                userId, weekStart, weekEnd
        );
        int lastWeekDuration = exerciseRecordDAO.sumDurationByUserIdAndDateRange(
                userId, weekStart.minusDays(7), weekStart.minusDays(1)
        );

        return thisWeekDuration - lastWeekDuration;
    }

    // 按天汇总日期范围内的运动时长（分钟），返回 日期 -> 总时长
    public java.util.Map<java.time.LocalDate, Integer> getDailyDurationRange(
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

        return exerciseRecordDAO.findDailyDurationByUserIdAndDateRange(
                userId, startDate, endDate);
    }

    // 取用户当前体重：优先最近一条身体指标，没有则取 user 表资料体重，都没有返回 null
    public BigDecimal getCurrentWeight(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        BodyMetric latest = bodyMetricDAO.findLatestByUserId(userId);

        if (latest != null && latest.getWeight() != null) {
            return latest.getWeight();
        }

        User user = userDAO.findById(userId);

        return user == null ? null : user.getWeight();
    }

    // 统计用户某一天的运动消耗（千卡），没有可计算的记录时返回 null
    public BigDecimal getDailyCalories(
            Long userId,
            java.time.LocalDate exerciseDate
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (exerciseDate == null) {
            throw new IllegalArgumentException("统计日期不能为空！");
        }

        return exerciseRecordDAO.sumCaloriesByUserIdAndDate(userId, exerciseDate);
    }

    // 统计用户连续打卡天数（从今天往前数；今天还没有记录时从昨天开始数）
    public int getStreakDays(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        List<java.time.LocalDate> dates =
                exerciseRecordDAO.findExerciseDatesByUserId(userId);
        Set<java.time.LocalDate> dateSet = new HashSet<>(dates);

        java.time.LocalDate day = java.time.LocalDate.now();

        // 今天还没有运动记录时，从昨天开始计算连续天数
        if (!dateSet.contains(day)) {
            day = day.minusDays(1);
        }

        int streak = 0;

        while (dateSet.contains(day)) {
            streak++;
            day = day.minusDays(1);
        }

        return streak;
    }

    // 获取某一天所在周的周一
    private java.time.LocalDate getWeekStart(java.time.LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

}
