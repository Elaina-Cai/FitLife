
package com.fitlife.service;

import com.fitlife.dao.UserDAO;
import com.fitlife.entity.User;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.HexFormat;

public class UserService {

    private UserDAO userDAO = new UserDAO();

    // 注册新用户
    public boolean register(
            String username,
            String password,
            String nickname
    ) throws SQLException {

        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("用户名不能为空！");
        }

        username = username.trim();

        if (username.length() < 3 || username.length() > 20) {
            throw new IllegalArgumentException("用户名长度必须在 3 到 20 个字符之间！");
        }

        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("密码不能为空！");
        }

        if (password.length() < 6) {
            throw new IllegalArgumentException("密码长度不能少于 6 位！");
        }

        // 检查用户名是否已被注册
        if (userDAO.findByUsername(username) != null) {
            throw new IllegalArgumentException("用户名已存在！");
        }

        // 昵称为空时默认使用用户名
        if (nickname == null || nickname.trim().isEmpty()) {
            nickname = username;
        } else {
            nickname = nickname.trim();
        }

        if (nickname.length() > 50) {
            throw new IllegalArgumentException("昵称长度不能超过 50 个字符！");
        }

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(hashPassword(password));
        user.setNickname(nickname);

        return userDAO.insert(user);
    }

    // 登录校验：成功返回用户对象，失败返回 null
    public User login(String username, String password) throws SQLException {

        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("用户名不能为空！");
        }

        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("密码不能为空！");
        }

        User user = userDAO.findByUsername(username.trim());

        if (user == null) {
            return null;
        }

        if (!user.getPasswordHash().equals(hashPassword(password))) {
            return null;
        }

        return user;
    }

    // 根据用户 ID 查询用户
    public User getById(Long id) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return userDAO.findById(id);
    }

    // 修改用户昵称
    public boolean updateNickname(Long id, String nickname) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (nickname == null || nickname.trim().isEmpty()) {
            throw new IllegalArgumentException("昵称不能为空！");
        }

        nickname = nickname.trim();

        if (nickname.length() > 50) {
            throw new IllegalArgumentException("昵称长度不能超过 50 个字符！");
        }

        return userDAO.updateNickname(id, nickname);
    }

    // 修改用户基础资料（身高、体重、年龄、性别）
    public boolean updateProfile(
            Long id,
            BigDecimal height,
            BigDecimal weight,
            Integer age,
            String gender
    ) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (height == null
                || height.compareTo(new BigDecimal("50")) < 0
                || height.compareTo(new BigDecimal("250")) > 0) {
            throw new IllegalArgumentException("身高必须在 50 到 250 cm 之间！");
        }

        if (weight == null
                || weight.compareTo(new BigDecimal("20")) < 0
                || weight.compareTo(new BigDecimal("300")) > 0) {
            throw new IllegalArgumentException("体重必须在 20 到 300 kg 之间！");
        }

        if (age == null || age < 1 || age > 150) {
            throw new IllegalArgumentException("年龄必须在 1 到 150 岁之间！");
        }

        if (gender == null || gender.trim().isEmpty()) {
            throw new IllegalArgumentException("性别不能为空！");
        }

        gender = gender.trim();

        if (!"男".equals(gender) && !"女".equals(gender) && !"其他".equals(gender)) {
            throw new IllegalArgumentException("性别只能填写男、女或其他！");
        }

        return userDAO.updateProfile(id, height, weight, age, gender);
    }

    // 只更新体重（统计页记录体重时同步，保持与 body_metric 一致）
    public boolean updateWeight(Long id, BigDecimal weight) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (weight == null
                || weight.compareTo(new BigDecimal("20")) < 0
                || weight.compareTo(new BigDecimal("300")) > 0) {
            throw new IllegalArgumentException("体重必须在 20 到 300 kg 之间！");
        }

        return userDAO.updateWeight(id, weight);
    }

    // 修改密码（需要校验原密码）
    public boolean changePassword(
            Long id,
            String oldPassword,
            String newPassword
    ) throws SQLException {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (oldPassword == null || oldPassword.isEmpty()) {
            throw new IllegalArgumentException("原密码不能为空！");
        }

        if (newPassword == null || newPassword.isEmpty()) {
            throw new IllegalArgumentException("新密码不能为空！");
        }

        if (newPassword.length() < 6) {
            throw new IllegalArgumentException("新密码长度不能少于 6 位！");
        }

        User user = userDAO.findById(id);

        if (user == null) {
            throw new IllegalArgumentException("用户不存在！");
        }

        if (!user.getPasswordHash().equals(hashPassword(oldPassword))) {
            throw new IllegalArgumentException("原密码错误！");
        }

        return userDAO.updatePassword(id, hashPassword(newPassword));
    }

    // 使用 SHA-256 计算密码哈希，返回 64 位十六进制字符串
    private String hashPassword(String password) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 算法不可用！", e);
        }
    }

}
