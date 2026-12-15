package com.fitlife.dao;

import com.fitlife.entity.ExerciseMet;
import com.fitlife.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ExerciseMetDAO {

    // 查询全部 MET 系数
    public List<ExerciseMet> findAll() throws SQLException {

        List<ExerciseMet> metList = new ArrayList<>();

        String sql = "SELECT * FROM exercise_met ORDER BY id";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                metList.add(mapRow(rs));
            }
        }

        return metList;
    }

    // 根据名称（项目名或运动类型默认行）查询 MET 系数
    public ExerciseMet findByName(String name) throws SQLException {

        String sql = "SELECT * FROM exercise_met WHERE name = ?";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, name);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }

        return null;
    }

    // 将结果集当前行映射为 ExerciseMet 对象
    private ExerciseMet mapRow(ResultSet rs) throws SQLException {

        ExerciseMet met = new ExerciseMet();

        met.setId(rs.getLong("id"));
        met.setName(rs.getString("name"));
        met.setCategory(rs.getString("category"));
        met.setMet(rs.getBigDecimal("met"));

        return met;
    }
}
