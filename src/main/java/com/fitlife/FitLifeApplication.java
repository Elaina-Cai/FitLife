package com.fitlife;

import com.fitlife.controller.UiUtil;
import com.fitlife.remote.ApiClient;
import com.fitlife.remote.ServerConfig;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Map;

/**
 * 应用入口：启动时检测服务端连通性，通过后显示登录界面，登录成功后切换到主界面。
 * 客户端所有数据都通过 HTTP 访问 FitLife 服务端，不再直接连接数据库。
 */
public class FitLifeApplication extends Application {

    private static Stage primaryStage;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        stage.setTitle("FitLife - 健康生活管理系统");

        // 启动时检测服务端与数据库连通性，失败给出友好提示并退出
        String serverUrl = ServerConfig.getServerUrl();
        Map<String, Object> health;
        try {
            health = ApiClient.checkHealth(serverUrl);
        } catch (Exception e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("服务器连接失败");
            alert.setHeaderText("无法连接服务器");
            alert.setContentText("无法连接 FitLife 服务器（" + serverUrl + "）。\n"
                    + "请确认服务端已启动、网络可达，或在登录页「服务器设置」中修改服务器地址。\n\n错误信息："
                    + e.getMessage());
            UiUtil.styleDialog(alert);
            alert.showAndWait();
            Platform.exit();
            return;
        }
        if (!Boolean.TRUE.equals(health.get("ok"))) {
            Object error = health.get("error");
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("服务器异常");
            alert.setHeaderText("服务器暂时不可用");
            alert.setContentText("已连接到服务器（" + serverUrl + "），但服务端报告异常：\n"
                    + (error == null ? "未知错误" : String.valueOf(error))
                    + "\n\n请检查服务端的数据库连接配置后重试。");
            UiUtil.styleDialog(alert);
            alert.showAndWait();
            Platform.exit();
            return;
        }

        stage.setMinWidth(1000);
        stage.setMinHeight(680);
        showLogin();
        stage.show();
    }

    /**
     * 显示登录界面。
     */
    public static void showLogin() {
        switchScene("/com/fitlife/view/login-view.fxml", 980, 640, 900, 600);
    }

    /**
     * 显示主界面。
     */
    public static void showMain() {
        switchScene("/com/fitlife/view/main-view.fxml", 1440, 830, 1100, 720);
    }

    private static void switchScene(String fxmlPath, double width, double height,
                                    double minWidth, double minHeight) {
        try {
            Parent root = FXMLLoader.load(
                    FitLifeApplication.class.getResource(fxmlPath)
            );
            Scene scene = new Scene(root, width, height);
            scene.getStylesheets().add(
                    FitLifeApplication.class.getResource("/com/fitlife/css/main.css")
                            .toExternalForm()
            );

            primaryStage.setScene(scene);
            primaryStage.setMinWidth(minWidth);
            primaryStage.setMinHeight(minHeight);
            primaryStage.setWidth(width);
            primaryStage.setHeight(height);
            primaryStage.centerOnScreen();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
