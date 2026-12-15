package com.fitlife.controller;

import com.fitlife.entity.User;

import java.time.format.DateTimeFormatter;

/**
 * 会话状态：保存当前登录用户与演示资料（后端暂无身高/体重等字段，先用内存演示值）。
 */
public final class UiSession {

    private static User currentUser;

    private static double height = 165;
    private static double weight = 52.5;
    private static int age = 20;
    private static String gender = "女";

    private UiSession() {
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static void setCurrentUser(User user) {
        currentUser = user;
    }

    public static long getUserId() {
        return currentUser == null || currentUser.getId() == null ? 1L : currentUser.getId();
    }

    public static String getNickname() {
        if (currentUser == null || currentUser.getNickname() == null
                || currentUser.getNickname().trim().isEmpty()) {
            return "Elaina";
        }
        return currentUser.getNickname();
    }

    public static String getDisplayId() {
        if (currentUser != null && currentUser.getCreateTime() != null) {
            return "FL" + currentUser.getCreateTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        }
        return "FL20250426";
    }

    public static double getHeight() {
        return height;
    }

    public static void setHeight(double height) {
        UiSession.height = height;
    }

    public static double getWeight() {
        return weight;
    }

    public static void setWeight(double weight) {
        UiSession.weight = weight;
    }

    public static int getAge() {
        return age;
    }

    public static void setAge(int age) {
        UiSession.age = age;
    }

    public static String getGender() {
        return gender;
    }

    public static void setGender(String gender) {
        UiSession.gender = gender;
    }
}
