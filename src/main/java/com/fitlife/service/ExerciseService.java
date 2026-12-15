package com.fitlife.service;

import com.fitlife.entity.ExerciseRecord;
import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 运动服务（客户端）：运动记录的增删改查与统计通过 HTTP 调用服务端，
 * MET 系数与消耗快照由服务端按统一公式计算。
 */
public class ExerciseService {

    // 新增运动记录（传入记录对象）
    public boolean addExercise(ExerciseRecord record) throws SQLException {
        if (record == null) {
            throw new IllegalArgumentException("运动记录不能为空！");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("exerciseName", record.getExerciseName());
        body.put("exerciseType", record.getExerciseType());
        body.put("duration", record.getDuration());
        body.put("exerciseDate", ApiJson.date(record.getExerciseDate()));
        body.put("remark", record.getRemark());
        body.put("met", ApiJson.dec(record.getMet()));
        body.put("calories", ApiJson.dec(record.getCalories()));
        return Boolean.TRUE.equals(ApiClient.post("/api/exercise/records", body).get("success"));
    }

    // 新增运动记录（按字段传参的便捷方式）
    public boolean addExerciseRecord(Long userId, String exerciseName, String exerciseType,
                                     Integer duration, LocalDate exerciseDate, String remark)
            throws SQLException {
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
        return recordsFrom(ApiClient.get("/api/exercise/records"));
    }

    // 查询用户某一天的运动记录
    public List<ExerciseRecord> getByDate(Long userId, LocalDate exerciseDate) throws SQLException {
        return recordsFrom(ApiClient.get("/api/exercise/records",
                ApiClient.query("date", ApiJson.date(exerciseDate))));
    }

    // 修改运动记录（只能修改自己的记录）
    public boolean update(Long id, Long userId, String exerciseName, String exerciseType,
                          Integer duration, LocalDate exerciseDate, String remark) throws SQLException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("exerciseName", exerciseName);
        body.put("exerciseType", exerciseType);
        body.put("duration", duration);
        body.put("exerciseDate", ApiJson.date(exerciseDate));
        body.put("remark", remark);
        return Boolean.TRUE.equals(ApiClient.put("/api/exercise/records/" + id, body).get("success"));
    }

    // 删除运动记录（只能删除自己的记录）
    public boolean delete(Long id, Long userId) throws SQLException {
        return Boolean.TRUE.equals(ApiClient.delete("/api/exercise/records/" + id).get("success"));
    }

    // 统计用户某一天的运动总时长（分钟）
    public int getDailyDuration(Long userId, LocalDate exerciseDate) throws SQLException {
        return intValue("/api/exercise/daily-duration", exerciseDate);
    }

    // 统计用户某一周的运动总时长（分钟）
    public int getWeeklyDuration(Long userId, LocalDate dateInWeek) throws SQLException {
        return intValue("/api/exercise/weekly-duration", dateInWeek);
    }

    // 统计用户某一周的运动次数
    public int getWeeklyCount(Long userId, LocalDate dateInWeek) throws SQLException {
        return intValue("/api/exercise/weekly-count", dateInWeek);
    }

    // 统计用户某一周相对上周的运动时长变化（分钟）
    public int getWeeklyDurationChange(Long userId, LocalDate dateInWeek) throws SQLException {
        return intValue("/api/exercise/weekly-change", dateInWeek);
    }

    // 按天汇总日期范围内的运动时长（分钟），返回 日期 -> 总时长
    public Map<LocalDate, Integer> getDailyDurationRange(Long userId, LocalDate startDate, LocalDate endDate)
            throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/exercise/duration-range", ApiClient.query(
                "start", ApiJson.date(startDate), "end", ApiJson.date(endDate)));
        Map<LocalDate, Integer> map = new LinkedHashMap<>();
        Map<String, Object> raw = ApiJson.asMap(result.get("map"));
        if (raw != null) {
            for (Map.Entry<String, Object> entry : raw.entrySet()) {
                Integer value = ApiJson.toInt(entry.getValue());
                map.put(LocalDate.parse(entry.getKey()), value == null ? 0 : value);
            }
        }
        return map;
    }

    // 取用户当前体重：优先最近一条身体指标，没有则取 user 表资料体重，都没有返回 null
    public BigDecimal getCurrentWeight(Long userId) throws SQLException {
        return ApiJson.toDecimal(ApiClient.get("/api/exercise/current-weight").get("weight"));
    }

    // 统计用户某一天的运动消耗（千卡），没有可计算的记录时返回 null
    public BigDecimal getDailyCalories(Long userId, LocalDate exerciseDate) throws SQLException {
        return ApiJson.toDecimal(ApiClient.get("/api/exercise/daily-calories",
                ApiClient.query("date", ApiJson.date(exerciseDate))).get("calories"));
    }

    // 统计用户连续打卡天数
    public int getStreakDays(Long userId) throws SQLException {
        Integer value = ApiJson.toInt(ApiClient.get("/api/exercise/streak").get("value"));
        return value == null ? 0 : value;
    }

    private int intValue(String path, LocalDate date) throws SQLException {
        Integer value = ApiJson.toInt(ApiClient.get(path,
                ApiClient.query("date", ApiJson.date(date))).get("value"));
        return value == null ? 0 : value;
    }

    private List<ExerciseRecord> recordsFrom(Map<String, Object> result) {
        List<ExerciseRecord> records = new ArrayList<>();
        for (Map<String, Object> item : ApiJson.asMapList(result.get("records"))) {
            records.add(ApiJson.exerciseRecordFromMap(item));
        }
        return records;
    }
}
