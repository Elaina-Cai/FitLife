package com.fitlife;

import com.fitlife.controller.UiUtil;
import com.fitlife.service.MaintenanceService;
import com.fitlife.util.DBUtil;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.Connection;

/**
 * 应用入口：启动登录界面，登录成功后切换到主界面。
 */
public class FitLifeApplication extends Application {

    private static Stage primaryStage;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        stage.setTitle("FitLife - 健康生活管理系统");

        // 启动时检测数据库连通性，连接失败给出友好提示并退出
        try (Connection ignored = DBUtil.getConnection()) {
            // 连接成功，继续启动
        } catch (Exception e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("数据库连接失败");
            alert.setHeaderText("无法连接数据库");
            alert.setContentText("无法连接数据库，请检查 MySQL 是否已启动，"
                    + "以及 application.properties 中的数据库地址、用户名和密码是否正确。\n\n错误信息："
                    + e.getMessage());
            UiUtil.styleDialog(alert);
            alert.showAndWait();
            Platform.exit();
            return;
        }

        // 清理本机未被数据库引用的自定义图片（失败不影响启动）
        try {
            new MaintenanceService().cleanupOrphanImages();
        } catch (Exception e) {
            e.printStackTrace();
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
