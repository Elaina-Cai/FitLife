package com.fitlife.service;

import com.fitlife.entity.ExerciseTemplate;
import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 运动推荐模板服务（客户端）：推荐内容全部来自服务端的 exercise_template 表。
 */
public class ExerciseTemplateService {

    // 查询全部推荐模板（按排序号升序）
    public List<ExerciseTemplate> getAll() throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/exercise/templates");
        List<ExerciseTemplate> templates = new ArrayList<>();
        for (Map<String, Object> item : ApiJson.asMapList(result.get("templates"))) {
            templates.add(ApiJson.templateFromMap(item));
        }
        return templates;
    }

    // 为一条运动记录匹配缩略图：先按项目名精确匹配，再按运动类型匹配，找不到返回 null
    public String resolveImage(String exerciseName, String exerciseType) throws SQLException {
        return ApiJson.str(ApiClient.get("/api/exercise/templates/image",
                ApiClient.query("name", exerciseName, "type", exerciseType)).get("imageName"));
    }
}
