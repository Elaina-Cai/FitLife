package com.fitlife;

import com.fitlife.util.DBUtil;

import java.sql.Connection;

public class Main {

    public static void main(String[] args) {

        try (Connection connection =
                     DBUtil.getConnection()) {

            System.out.println("数据库连接成功！");

        } catch (Exception e) {

            System.out.println("数据库连接失败！");
            e.printStackTrace();

        }
    }
}