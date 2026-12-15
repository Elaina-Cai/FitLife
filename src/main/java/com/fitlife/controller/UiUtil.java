package com.fitlife.controller;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Dialog;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

/**
 * 界面通用小工具：图片加载、圆角裁切与圆形裁切。
 */
public final class UiUtil {

    private UiUtil() {
    }

    /**
     * 给对话框应用主样式表。
     */
    public static void styleDialog(Dialog<?> dialog) {
        dialog.getDialogPane().getStylesheets().add(
                UiUtil.class.getResource("/com/fitlife/css/main.css").toExternalForm());
    }

    public static Image loadImage(String fileName) {
        return new Image(UiUtil.class
                .getResourceAsStream("/com/fitlife/images/" + fileName));
    }

    /**
     * 头像文件名：user.avatar 为空时使用占位头像。
     */
    public static String avatarFile(String avatar) {
        if (avatar == null || avatar.trim().isEmpty()) {
            return "avatar-elaina.png";
        }
        return avatar.trim();
    }

    public static void setRounded(ImageView imageView, String fileName, double radius) {
        imageView.setImage(loadImage(fileName));
        Rectangle clip = new Rectangle();
        clip.setArcWidth(radius * 2);
        clip.setArcHeight(radius * 2);
        clip.widthProperty().bind(Bindings.createDoubleBinding(
                () -> imageView.getLayoutBounds().getWidth(),
                imageView.layoutBoundsProperty()));
        clip.heightProperty().bind(Bindings.createDoubleBinding(
                () -> imageView.getLayoutBounds().getHeight(),
                imageView.layoutBoundsProperty()));
        imageView.setClip(clip);
    }

    /**
     * 给饼图各切片显式上色：PieChart 重新 setData 后 default-color 索引会错位导致配色漂移，
     * 这里在数据渲染完成后直接给切片节点写入颜色。
     */
    public static void applyPieColors(PieChart chart, String... colors) {
        Platform.runLater(() -> {
            ObservableList<PieChart.Data> dataList = chart.getData();
            for (int i = 0; i < dataList.size() && i < colors.length; i++) {
                Node node = dataList.get(i).getNode();
                if (node != null) {
                    node.setStyle("-fx-pie-color: " + colors[i] + ";");
                }
            }
        });
    }

    public static void setCircle(ImageView imageView, String fileName) {
        imageView.setImage(loadImage(fileName));
        Circle clip = new Circle();
        clip.centerXProperty().bind(Bindings.createDoubleBinding(
                () -> imageView.getLayoutBounds().getWidth() / 2,
                imageView.layoutBoundsProperty()));
        clip.centerYProperty().bind(Bindings.createDoubleBinding(
                () -> imageView.getLayoutBounds().getHeight() / 2,
                imageView.layoutBoundsProperty()));
        clip.radiusProperty().bind(Bindings.createDoubleBinding(
                () -> Math.min(imageView.getLayoutBounds().getWidth(),
                        imageView.getLayoutBounds().getHeight()) / 2,
                imageView.layoutBoundsProperty()));
        imageView.setClip(clip);
    }
}
