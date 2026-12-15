package com.fitlife.controller;

import com.fitlife.FitLifeApplication;
import com.fitlife.entity.User;
import com.fitlife.remote.ApiClient;
import com.fitlife.remote.ServerConfig;
import com.fitlife.service.UserService;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.Map;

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

    @FXML
    private Label serverLabel;

    private final UserService userService = new UserService();

    private boolean registerMode = false;

    @FXML
    private void initialize() {
        messageLabel.setText("");
        refreshServerLabel();
    }

    // 刷新登录页底部显示的当前服务器地址
    private void refreshServerLabel() {
        if (serverLabel != null) {
            serverLabel.setText("服务器：" + ServerConfig.getServerUrl() + "（点击修改）");
        }
    }

    // 服务器设置对话框：修改服务端地址、测试连接并保存到本机配置文件
    @FXML
    private void openServerSettings() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("服务器设置");
        dialog.setHeaderText("填写 FitLife 服务端地址，例如 http://192.168.1.10:8080 或 http://服务器公网IP:8080");
        UiUtil.styleDialog(dialog);
        dialog.getDialogPane().setPrefWidth(520);

        TextField urlField = new TextField(ServerConfig.getServerUrl());
        urlField.setId("serverUrlField");
        urlField.setPrefWidth(340);
        urlField.setPromptText("http://localhost:8080");

        Label statusLabel = new Label("修改后点击「保存」生效；可先点「测试连接」确认服务端与数据库可用");
        statusLabel.setId("serverTestStatus");
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(440);
        setServerStatus(statusLabel, statusLabel.getText(), false);

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("服务器地址"), urlField);

        VBox box = new VBox(10, grid, statusLabel);
        box.setPadding(new Insets(14));
        dialog.getDialogPane().setContent(box);

        ButtonType testType = new ButtonType("测试连接", ButtonBar.ButtonData.LEFT);
        ButtonType saveType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(testType, saveType, cancelType);

        // 测试连接：后台线程请求 /api/health，不关闭对话框
        Button testButton = (Button) dialog.getDialogPane().lookupButton(testType);
        testButton.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            String candidate;
            try {
                candidate = ServerConfig.normalize(urlField.getText());
            } catch (IllegalArgumentException ex) {
                setServerStatus(statusLabel, ex.getMessage(), true);
                return;
            }
            testButton.setDisable(true);
            setServerStatus(statusLabel, "正在测试连接，请稍候…", false);
            Task<Map<String, Object>> task = new Task<>() {
                @Override
                protected Map<String, Object> call() throws Exception {
                    return ApiClient.checkHealth(candidate);
                }
            };
            task.setOnSucceeded(ev -> {
                testButton.setDisable(false);
                Map<String, Object> result = task.getValue();
                if (Boolean.TRUE.equals(result.get("ok"))) {
                    setServerStatus(statusLabel, "连接成功！服务端与数据库均可用。", false);
                } else {
                    Object error = result.get("error");
                    setServerStatus(statusLabel, error == null ? "服务器返回异常" : String.valueOf(error), true);
                }
            });
            task.setOnFailed(ev -> {
                testButton.setDisable(false);
                Throwable ex = task.getException();
                setServerStatus(statusLabel, ex == null || ex.getMessage() == null
                        ? "连接失败，请检查地址与网络" : ex.getMessage(), true);
            });
            Thread thread = new Thread(task, "server-health-check");
            thread.setDaemon(true);
            thread.start();
        });

        // 保存地址：校验通过才关闭对话框
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                ServerConfig.setServerUrl(urlField.getText());
                ApiClient.clearToken();
                refreshServerLabel();
            } catch (IllegalArgumentException ex) {
                setServerStatus(statusLabel, ex.getMessage(), true);
                event.consume();
            } catch (Exception ex) {
                setServerStatus(statusLabel, "保存失败：" + ex.getMessage(), true);
                event.consume();
            }
        });

        dialog.showAndWait();
    }

    private void setServerStatus(Label label, String message, boolean error) {
        label.setText(message);
        label.setStyle(error
                ? "-fx-font-size: 12px; -fx-text-fill: #D9534F;"
                : "-fx-font-size: 12px; -fx-text-fill: #35A56B;");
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
            showError("登录失败，请检查服务器连接！");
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
            showError("注册失败，请检查服务器连接！");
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
