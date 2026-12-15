
package com.fitlife.server.service;

import com.fitlife.dao.UserDAO;
import com.fitlife.entity.User;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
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

        if (!matchesPassword(password, user.getPasswordHash())) {
            return null;
        }

        // 旧版无盐哈希登录成功后自动升级为加盐哈希
        if (!isSaltedHash(user.getPasswordHash())) {
            try {
                userDAO.updatePassword(user.getId(), hashPassword(password));
                user.setPasswordHash(hashPassword(password));
            } catch (SQLException e) {
                // 升级失败不影响本次登录
                e.printStackTrace();
            }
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

        if (!matchesPassword(oldPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("原密码错误！");
        }

        return userDAO.updatePassword(id, hashPassword(newPassword));
    }

    // 生成加盐密码哈希：格式为 "16 字节随机盐的十六进制$sha256(盐 + 密码)"，同一密码每次结果不同
    private String hashPassword(String password) {

        byte[] saltBytes = new byte[16];
        new SecureRandom().nextBytes(saltBytes);
        String salt = HexFormat.of().formatHex(saltBytes);
        return salt + "$" + sha256Hex(salt + password);
    }

    // 校验密码：支持新版加盐哈希，同时兼容旧版无盐 SHA-256 哈希
    private boolean matchesPassword(String password, String storedHash) {

        if (storedHash == null) {
            return false;
        }
        int index = storedHash.indexOf('$');
        if (index > 0 && index < storedHash.length() - 1) {
            String salt = storedHash.substring(0, index);
            String expected = storedHash.substring(index + 1);
            String actual = sha256Hex(salt + password);
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    actual.getBytes(StandardCharsets.UTF_8));
        }
        // 旧版无盐哈希：sha256(password)
        String legacy = sha256Hex(password);
        return MessageDigest.isEqual(
                storedHash.getBytes(StandardCharsets.UTF_8),
                legacy.getBytes(StandardCharsets.UTF_8));
    }

    // 判断是否为加盐哈希格式
    private boolean isSaltedHash(String storedHash) {
        return storedHash != null && storedHash.indexOf('$') > 0;
    }

    // 使用 SHA-256 计算十六进制摘要
    private String sha256Hex(String text) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 算法不可用！", e);
        }
    }

}
