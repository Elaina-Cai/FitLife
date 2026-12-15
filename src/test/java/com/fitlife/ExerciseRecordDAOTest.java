
package com.fitlife;

import com.fitlife.dao.ExerciseRecordDAO;
import com.fitlife.entity.ExerciseRecord;

import java.util.List;

public class ExerciseRecordDAOTest {

    public static void main(String[] args) {
        try {
            ExerciseRecordDAO dao = new ExerciseRecordDAO();

            List<ExerciseRecord> records = dao.findByUserId(1L);

            System.out.println("运动记录查询成功！");
            System.out.println("当前共有 " + records.size() + " 条运动记录。");

        } catch (Exception e) {
            System.out.println("运动记录查询失败！");
            e.printStackTrace();
        }
    }
}
