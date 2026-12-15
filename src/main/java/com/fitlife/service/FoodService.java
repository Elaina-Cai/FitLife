package com.fitlife.service;

import com.fitlife.entity.Food;
import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 食物服务（客户端）：替代原先控制器直接使用的 FoodDAO，
 * 按账号隔离查询可见食物并完成新增、修改、删除与引用统计。
 */
public class FoodService {

    // 查询某个用户可见的食物：系统内置（user_id 为 NULL）+ 该用户自己添加的自定义食物
    public List<Food> findVisible(Long userId) throws SQLException {
        List<Food> foods = new ArrayList<>();
        for (Map<String, Object> item : ApiJson.asMapList(ApiClient.get("/api/foods").get("foods"))) {
            foods.add(ApiJson.foodFromMap(item));
        }
        return foods;
    }

    // 根据食物 ID 查询单个食物（仅返回当前账号可见的食物）
    public Food findById(Long id) throws SQLException {
        return ApiJson.foodFromMap(ApiJson.asMap(ApiClient.get("/api/foods/" + id).get("food")));
    }

    // 在当前账号可见范围内按名称查询（系统内置 + 本人自定义）
    public Food findByName(String foodName, Long userId) throws SQLException {
        return ApiJson.foodFromMap(ApiJson.asMap(ApiClient.get("/api/foods/lookup",
                ApiClient.query("name", foodName)).get("food")));
    }

    // 新增自定义食物（归属当前登录账号）
    public boolean insert(Food food) throws SQLException {
        return Boolean.TRUE.equals(ApiClient.post("/api/foods", ApiJson.foodToMap(food)).get("success"));
    }

    // 修改自定义食物信息
    public boolean update(Food food) throws SQLException {
        return Boolean.TRUE.equals(ApiClient.put("/api/foods/" + food.getId(), ApiJson.foodToMap(food))
                .get("success"));
    }

    // 统计某个食物被多少条饮食记录引用
    public int countDietReferences(Long foodId) throws SQLException {
        Integer count = ApiJson.toInt(ApiClient.get("/api/foods/" + foodId + "/references").get("count"));
        return count == null ? 0 : count;
    }

    // 在同一事务中删除引用该食物的饮食记录并删除食物本身
    public boolean deleteWithDietRecords(Long foodId) throws SQLException {
        return Boolean.TRUE.equals(ApiClient.delete("/api/foods/" + foodId + "?withDiet=true").get("success"));
    }
}
