package com.fitlife.controller;

import com.fitlife.FitLifeApplication;
import com.fitlife.entity.User;
import com.fitlife.service.UserService;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * 登录 / 注册界面控制器。
 */
public class LoginController {

    @FXML
    private Label formTitle;

    @FXML
    private Label formSubtitle;

    @FXML
    private TextField usernameField;

    @FXML
    private Label nicknameLabel;

    @FXML
    private TextField nicknameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private Label confirmLabel;

    @FXML
    private PasswordField confirmField;

    @FXML
    private Label messageLabel;

    @FXML
    private Button submitButton;

    @FXML
    private Label switchHint;

    @FXML
    private Label switchLink;

    private final UserService userService = new UserService();

    private boolean registerMode = false;

    @FXML
    private void initialize() {
        messageLabel.setText("");
    }

    @FXML
    private void handleSubmit() {
        if (registerMode) {
            handleRegister();
        } else {
            handleLogin();
        }
    }

    @FXML
    private void toggleMode() {
        registerMode = !registerMode;

        formTitle.setText(registerMode ? "创建账号" : "欢迎回来");
        formSubtitle.setText(registerMode
                ? "注册一个 FitLife 账号，开始健康生活"
                : "登录你的 FitLife 账号");
        submitButton.setText(registerMode ? "注 册" : "登 录");
        switchHint.setText(registerMode ? "已有账号？" : "还没有账号？");
        switchLink.setText(registerMode ? "返回登录" : "立即注册");

        nicknameLabel.setVisible(registerMode);
        nicknameLabel.setManaged(registerMode);
        nicknameField.setVisible(registerMode);
        nicknameField.setManaged(registerMode);
        confirmLabel.setVisible(registerMode);
        confirmLabel.setManaged(registerMode);
        confirmField.setVisible(registerMode);
        confirmField.setManaged(registerMode);

        messageLabel.setText("");
    }

    private void handleLogin() {
        String username = usernameField.getText();
        String password = passwordField.getText();

        try {
            User user = userService.login(username, password);

            if (user == null) {
                showError("用户名或密码错误！");
                return;
            }

            UiSession.setCurrentUser(user);
            FitLifeApplication.showMain();

        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        } catch (Exception e) {
            showError("登录失败，请检查数据库连接！");
            e.printStackTrace();
        }
    }

    private void handleRegister() {
        String username = usernameField.getText();
        String nickname = nicknameField.getText();
        String password = passwordField.getText();
        String confirm = confirmField.getText();

        if (password == null || !password.equals(confirm)) {
            showError("两次输入的密码不一致！");
            return;
        }

        try {
            boolean success = userService.register(username, password, nickname);

            if (!success) {
                showError("注册失败，请稍后重试！");
                return;
            }

            // 注册成功后切回登录模式
            registerMode = true;
            toggleMode();
            passwordField.setText("");
            messageLabel.getStyleClass().remove("form-message-error");
            if (!messageLabel.getStyleClass().contains("form-message-success")) {
                messageLabel.getStyleClass().add("form-message-success");
            }
            messageLabel.setText("注册成功，请登录！");

        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        } catch (Exception e) {
            showError("注册失败，请检查数据库连接！");
            e.printStackTrace();
        }
    }

    private void showError(String message) {
        messageLabel.getStyleClass().remove("form-message-success");
        if (!messageLabel.getStyleClass().contains("form-message-error")) {
            messageLabel.getStyleClass().add("form-message-error");
        }
        messageLabel.setText(message);
    }
}
