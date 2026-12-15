package com.fitlife;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * 应用入口：启动登录界面，登录成功后切换到主界面。
 */
public class FitLifeApplication extends Application {

    private static Stage primaryStage;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        stage.setTitle("FitLife - 健康生活管理系统");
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
