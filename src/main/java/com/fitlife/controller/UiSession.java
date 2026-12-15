package com.fitlife.controller;

import com.fitlife.entity.User;

import java.time.format.DateTimeFormatter;

/**
 * 会话状态：保存当前登录用户（资料均从数据库 user 表读取）。
 */
public final class UiSession {

    private static User currentUser;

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
        return "FL" + String.format("%08d", getUserId());
    }
}
