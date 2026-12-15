package com.fitlife.service;

import com.fitlife.entity.User;
import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Map;

/**
 * 用户服务（客户端）：通过 HTTP 调用服务端完成注册、登录、资料与密码修改。
 * 登录成功后保存服务端返回的会话 token，后续请求自动携带。
 */
public class UserService {

    // 注册新用户
    public boolean register(String username, String password, String nickname) throws SQLException {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("username", username);
        body.put("password", password);
        body.put("nickname", nickname);
        Map<String, Object> result = ApiClient.post("/api/auth/register", body);
        return Boolean.TRUE.equals(result.get("success"));
    }

    // 登录校验：成功返回用户对象并记录 token，失败返回 null
    public User login(String username, String password) throws SQLException {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("username", username);
        body.put("password", password);
        Map<String, Object> result = ApiClient.post("/api/auth/login", body);
        String token = ApiJson.str(result.get("token"));
        if (token == null || token.isEmpty()) {
            return null;
        }
        ApiClient.setToken(token);
        return ApiJson.userFromMap(ApiJson.asMap(result.get("user")));
    }

    // 退出登录：通知服务端注销当前 token 并清除本地 token
    public void logout() {
        try {
            if (ApiClient.getToken() != null) {
                ApiClient.post("/api/auth/logout", new java.util.LinkedHashMap<>());
            }
        } catch (Exception ignored) {
            // 网络异常时仍清除本地登录态
        } finally {
            ApiClient.clearToken();
        }
    }

    // 根据用户 ID 查询用户（服务端以 token 对应账号为准）
    public User getById(Long id) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/user/profile");
        return ApiJson.userFromMap(ApiJson.asMap(result.get("user")));
    }

    // 修改用户昵称
    public boolean updateNickname(Long id, String nickname) throws SQLException {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("nickname", nickname);
        return Boolean.TRUE.equals(ApiClient.post("/api/user/nickname", body).get("success"));
    }

    // 修改用户基础资料（身高、体重、年龄、性别）
    public boolean updateProfile(Long id, BigDecimal height, BigDecimal weight, Integer age, String gender)
            throws SQLException {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("height", ApiJson.dec(height));
        body.put("weight", ApiJson.dec(weight));
        body.put("age", age);
        body.put("gender", gender);
        return Boolean.TRUE.equals(ApiClient.post("/api/user/profile", body).get("success"));
    }

    // 只更新体重（统计页记录体重时同步，保持与 body_metric 一致）
    public boolean updateWeight(Long id, BigDecimal weight) throws SQLException {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("weight", ApiJson.dec(weight));
        return Boolean.TRUE.equals(ApiClient.post("/api/user/weight", body).get("success"));
    }

    // 修改密码（需要校验原密码）
    public boolean changePassword(Long id, String oldPassword, String newPassword) throws SQLException {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("oldPassword", oldPassword);
        body.put("newPassword", newPassword);
        return Boolean.TRUE.equals(ApiClient.post("/api/user/password", body).get("success"));
    }
}
