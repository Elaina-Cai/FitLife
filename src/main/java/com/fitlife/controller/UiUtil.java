package com.fitlife.controller;

import javafx.beans.binding.Bindings;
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
     * 按食物名称匹配图片文件名，没有匹配返回 null。
     */
    public static String foodImage(String foodName) {
        if (foodName == null) {
            return null;
        }
        switch (foodName) {
            case "鸡胸肉":
                return "food-chicken.png";
            case "鸡蛋":
                return "food-egg.png";
            case "西兰花":
                return "food-broccoli.png";
            case "苹果":
                return "food-apple.png";
            case "香蕉":
                return "food-banana.png";
            case "燕麦片":
                return "food-oatmeal.png";
            case "牛奶":
                return "food-milk.png";
            case "三文鱼":
                return "food-salmon.png";
            default:
                return null;
        }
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
