package com.fitlife.server.service;

import com.fitlife.dao.ExerciseTemplateDAO;
import com.fitlife.entity.ExerciseTemplate;

import java.sql.SQLException;
import java.util.List;

/**
 * 运动推荐模板服务：推荐内容全部来自 exercise_template 表。
 */
public class ExerciseTemplateService {

    private ExerciseTemplateDAO exerciseTemplateDAO = new ExerciseTemplateDAO();

    // 查询全部推荐模板（按排序号升序）
    public List<ExerciseTemplate> getAll() throws SQLException {
        return exerciseTemplateDAO.findAll();
    }

    // 为一条运动记录匹配缩略图：先按项目名精确匹配模板，再按运动类型匹配同类模板，找不到返回 null
    public String resolveImage(String exerciseName, String exerciseType) throws SQLException {

        List<ExerciseTemplate> templateList = exerciseTemplateDAO.findAll();

        if (exerciseName != null) {
            for (ExerciseTemplate template : templateList) {
                if (exerciseName.trim().equals(template.getName())) {
                    return template.getImageName();
                }
            }
        }

        if (exerciseType != null) {
            for (ExerciseTemplate template : templateList) {
                if (exerciseType.trim().equals(template.getCategory())) {
                    return template.getImageName();
                }
            }
        }

        return null;
    }
}
