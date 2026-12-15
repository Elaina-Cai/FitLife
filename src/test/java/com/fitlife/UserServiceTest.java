
package com.fitlife;

import com.fitlife.entity.User;
import com.fitlife.server.service.UserService;

public class UserServiceTest {

    public static void main(String[] args) {

        testRegisterAndLogin();
        testUpdateNickname();
        testChangePassword();

    }

    // 测试注册与登录（使用带时间戳的用户名，避免重复）
    public static void testRegisterAndLogin() {

        try {
            UserService service = new UserService();
            String username = "tu" + (System.currentTimeMillis() % 100000000L);

            boolean registered = service.register(username, "123456", "测试用户");
            System.out.println("注册测试用户：" + (registered ? "成功" : "失败"));

            User user = service.login(username, "123456");
            if (user != null) {
                System.out.println("正确密码登录成功！用户ID：" + user.getId()
                        + "，用户名：" + user.getUsername()
                        + "，昵称：" + user.getNickname());
            } else {
                System.out.println("正确密码登录失败！");
            }

            User wrongUser = service.login(username, "654321");
            System.out.println("错误密码登录："
                    + (wrongUser == null ? "被正确拒绝" : "异常：竟然登录成功"));

        } catch (Exception e) {
            System.out.println("注册登录测试失败！");
            e.printStackTrace();
        }
    }

    // 测试修改昵称
    public static void testUpdateNickname() {

        try {
            UserService service = new UserService();
            String username = "tn" + (System.currentTimeMillis() % 100000000L);

            service.register(username, "123456", "旧昵称");
            User user = service.login(username, "123456");

            boolean updated = service.updateNickname(user.getId(), "新昵称");
            System.out.println("修改昵称：" + (updated ? "成功" : "失败"));

            User after = service.getById(user.getId());
            System.out.println("修改后昵称：" + after.getNickname());

        } catch (Exception e) {
            System.out.println("修改昵称测试失败！");
            e.printStackTrace();
        }
    }

    // 测试修改密码
    public static void testChangePassword() {

        try {
            UserService service = new UserService();
            String username = "tp" + (System.currentTimeMillis() % 100000000L);

            service.register(username, "123456", "改密测试");
            User user = service.login(username, "123456");

            boolean changed = service.changePassword(
                    user.getId(), "123456", "abc123456"
            );
            System.out.println("修改密码：" + (changed ? "成功" : "失败"));

            User oldLogin = service.login(username, "123456");
            System.out.println("旧密码登录："
                    + (oldLogin == null ? "被正确拒绝" : "异常：旧密码仍可登录"));

            User newLogin = service.login(username, "abc123456");
            System.out.println("新密码登录：" + (newLogin != null ? "成功" : "失败"));

        } catch (Exception e) {
            System.out.println("修改密码测试失败！");
            e.printStackTrace();
        }
    }
}
