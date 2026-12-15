
package com.fitlife;

import com.fitlife.dao.UserDAO;
import com.fitlife.entity.User;

public class UserDAOTest {

    public static void main(String[] args) {
        try {
            UserDAO dao = new UserDAO();

            User user = dao.findByUsername("test_user");

            if (user != null) {
                System.out.println("用户查询成功！");
                System.out.println("用户ID：" + user.getId()
                        + "，用户名：" + user.getUsername()
                        + "，昵称：" + user.getNickname());
            } else {
                System.out.println("未查询到该用户。");
            }

        } catch (Exception e) {
            System.out.println("用户查询失败！");
            e.printStackTrace();
        }
    }
}
