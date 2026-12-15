package com.fitlife.service;

import com.fitlife.entity.DailyNutritionSummary;
import com.fitlife.entity.DietRecord;
import com.fitlife.entity.Food;
import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 饮食服务（客户端）：营养计算在本地完成，记录的增删改查与统计通过 HTTP 调用服务端。
 */
public class DietService {

    // 根据食物重量计算营养数据（纯本地计算，与服务端算法一致）
    public DietRecord calculateNutrition(Food food, BigDecimal weight) {

        BigDecimal ratio = weight.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);

        DietRecord record = new DietRecord();
        record.setFoodId(food.getId());
        record.setFoodWeight(weight);
        record.setCalories(food.getCalories().multiply(ratio));
        record.setProtein(food.getProtein().multiply(ratio));
        record.setCarbohydrate(food.getCarbohydrate().multiply(ratio));
        record.setFat(food.getFat().multiply(ratio));
        return record;
    }

    // 新增饮食记录（传入记录对象，服务端重新按食物计算营养数据后保存）
    public boolean addDiet(DietRecord record) throws SQLException {
        if (record == null) {
            throw new IllegalArgumentException("饮食记录不能为空！");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("foodId", record.getFoodId());
        body.put("mealType", record.getMealType());
        body.put("foodWeight", ApiJson.dec(record.getFoodWeight()));
        body.put("recordDate", ApiJson.date(record.getRecordDate()));
        body.put("recordTime", ApiJson.time(record.getRecordTime()));
        return Boolean.TRUE.equals(ApiClient.post("/api/diet/records", body).get("success"));
    }

    // 新增饮食记录（按字段传参的便捷方式，记录时间取当前时间）
    public boolean addDietRecord(Long userId, Long foodId, String mealType, BigDecimal weight,
                                 LocalDate recordDate) throws SQLException {
        return addDietRecord(userId, foodId, mealType, weight, recordDate, LocalTime.now());
    }

    // 新增饮食记录（带真实记录时间）
    public boolean addDietRecord(Long userId, Long foodId, String mealType, BigDecimal weight,
                                 LocalDate recordDate, LocalTime recordTime) throws SQLException {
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
        return recordsFrom(ApiClient.get("/api/diet/records"));
    }

    // 查询用户某一天的饮食记录
    public List<DietRecord> getByDate(Long userId, LocalDate recordDate) throws SQLException {
        return recordsFrom(ApiClient.get("/api/diet/records",
                ApiClient.query("date", ApiJson.date(recordDate))));
    }

    // 修改饮食记录（会根据新的食物和重量重新计算营养数据）
    public boolean update(Long id, Long userId, Long foodId, String mealType, BigDecimal weight,
                          LocalDate recordDate) throws SQLException {
        return update(id, userId, foodId, mealType, weight, recordDate, null);
    }

    // 修改饮食记录（带记录时间，时间传 null 时保持为空）
    public boolean update(Long id, Long userId, Long foodId, String mealType, BigDecimal weight,
                          LocalDate recordDate, LocalTime recordTime) throws SQLException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("foodId", foodId);
        body.put("mealType", mealType);
        body.put("foodWeight", ApiJson.dec(weight));
        body.put("recordDate", ApiJson.date(recordDate));
        body.put("recordTime", ApiJson.time(recordTime));
        return Boolean.TRUE.equals(ApiClient.put("/api/diet/records/" + id, body).get("success"));
    }

    // 删除饮食记录（只能删除自己的记录）
    public boolean delete(Long id, Long userId) throws SQLException {
        return Boolean.TRUE.equals(ApiClient.delete("/api/diet/records/" + id).get("success"));
    }

    // 查询用户最近吃过的食物 ID 列表（按最近食用时间倒序）
    public List<Long> getRecentFoodIds(Long userId, int limit) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/diet/recent-foods",
                ApiClient.query("limit", String.valueOf(limit)));
        List<Long> ids = new ArrayList<>();
        Object raw = result.get("ids");
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                Long id = ApiJson.toLong(item);
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    // 删除某个用户的全部饮食记录（备份恢复前清空）
    public int deleteAllByUserId(Long userId) throws SQLException {
        Map<String, Object> result = ApiClient.delete("/api/diet/records");
        Integer count = ApiJson.toInt(result.get("count"));
        return count == null ? 0 : count;
    }

    // 统计用户某一天摄入的总热量、蛋白质、碳水化合物和脂肪
    public DailyNutritionSummary getDailySummary(Long userId, LocalDate recordDate) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/diet/summary",
                ApiClient.query("date", ApiJson.date(recordDate)));
        return ApiJson.summaryFromMap(ApiJson.asMap(result.get("summary")));
    }

    // 统计用户某一天摄入的总热量（千卡）
    public BigDecimal getDailyCalories(Long userId, LocalDate recordDate) throws SQLException {
        DailyNutritionSummary summary = getDailySummary(userId, recordDate);
        return summary == null ? null : summary.getTotalCalories();
    }

    // 统计用户某一周有饮食记录的天数
    public int getWeeklyRecordDays(Long userId, LocalDate dateInWeek) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/diet/weekly-days",
                ApiClient.query("date", ApiJson.date(dateInWeek)));
        Integer days = ApiJson.toInt(result.get("days"));
        return days == null ? 0 : days;
    }

    // 统计用户某一周摄入的总热量（千卡）
    public BigDecimal getWeeklyCalories(Long userId, LocalDate dateInWeek) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/diet/weekly-calories",
                ApiClient.query("date", ApiJson.date(dateInWeek)));
        return ApiJson.toDecimal(result.get("calories"));
    }

    // 按天汇总日期范围内的摄入热量（千卡），返回 日期 -> 总热量
    public Map<LocalDate, BigDecimal> getDailyCaloriesRange(Long userId, LocalDate startDate, LocalDate endDate)
            throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/diet/range", ApiClient.query(
                "start", ApiJson.date(startDate), "end", ApiJson.date(endDate)));
        Map<LocalDate, BigDecimal> map = new LinkedHashMap<>();
        Map<String, Object> raw = ApiJson.asMap(result.get("map"));
        if (raw != null) {
            for (Map.Entry<String, Object> entry : raw.entrySet()) {
                map.put(LocalDate.parse(entry.getKey()), ApiJson.toDecimal(entry.getValue()));
            }
        }
        return map;
    }

    private List<DietRecord> recordsFrom(Map<String, Object> result) {
        List<DietRecord> records = new ArrayList<>();
        for (Map<String, Object> item : ApiJson.asMapList(result.get("records"))) {
            records.add(ApiJson.dietRecordFromMap(item));
        }
        return records;
    }
}
