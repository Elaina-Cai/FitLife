
package com.fitlife;

import com.fitlife.dao.DietDAO;
import com.fitlife.entity.DietRecord;

import java.util.List;

public class DietDAOTest {

    public static void main(String[] args) {
        try {
            DietDAO dao = new DietDAO();

            List<DietRecord> records = dao.findAll();

            System.out.println("饮食记录查询成功！");
            System.out.println("当前共有 " + records.size() + " 条饮食记录。");

        } catch (Exception e) {
            System.out.println("饮食记录查询失败！");
            e.printStackTrace();
        }
    }
}
