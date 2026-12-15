package com.fitlife.dao;

import com.fitlife.entity.ExerciseTemplate;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ExerciseTemplateDAO {

    // 查询全部运动推荐模板（按排序号升序）
    public List<ExerciseTemplate> findAll() throws SQLException {

        List<ExerciseTemplate> templateList = new ArrayList<>();

        String sql = "SELECT * FROM exercise_template ORDER BY sort_order, id";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                templateList.add(mapRow(rs));
            }
        }

        return templateList;
    }

    // 将结果集当前行映射为 ExerciseTemplate 对象
    private ExerciseTemplate mapRow(ResultSet rs) throws SQLException {

        ExerciseTemplate template = new ExerciseTemplate();

        template.setId(rs.getLong("id"));
        template.setName(rs.getString("name"));
        template.setCategory(rs.getString("category"));
        template.setDuration(rs.getInt("duration"));
        template.setDescription(rs.getString("description"));
        template.setImageName(rs.getString("image_name"));
        template.setGoalMode(rs.getString("goal_mode"));
        template.setSortOrder(rs.getInt("sort_order"));

        return template;
    }
}
