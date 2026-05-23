package com.pixellab.ui;

import com.pixellab.model.ColorSpaceType;
import com.pixellab.theme.AppColors;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.DrawMode;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;

/**
 * Rotatable / zoomable 3D color-space model with a marker for the picked color.
 */
public final class ColorSpace3DView {

    private static final double MODEL_SIZE = 120;

    private final StackPane root = new StackPane();
    private final Group world = new Group();
    private final Group modelGroup = new Group();
    private final Sphere marker = new Sphere(6);
    private final PerspectiveCamera camera = new PerspectiveCamera(true);
    private final Rotate rotateX = new Rotate(20, Rotate.X_AXIS);
    private final Rotate rotateY = new Rotate(-30, Rotate.Y_AXIS);

    private double dragStartX;
    private double dragStartY;
    private double angleX;
    private double angleY;
    private double cameraZ = -450;
    private ColorSpaceType space = ColorSpaceType.RGB;

    public ColorSpace3DView(double width, double height) {
        marker.setMaterial(new PhongMaterial(Color.WHITE));
        world.getChildren().add(modelGroup);
        world.getChildren().add(marker);
        world.getTransforms().addAll(rotateX, rotateY);

        SubScene subScene = new SubScene(world, width, height, true, SceneAntialiasing.BALANCED);
        subScene.setFill(Color.web(AppColors.toHex(AppColors.SURFACE_ELEVATED)));
        subScene.setCamera(camera);
        camera.setNearClip(0.1);
        camera.setFarClip(2000);
        camera.setTranslateZ(cameraZ);

        root.getChildren().add(subScene);
        root.setMinSize(width, height);
        root.setPrefSize(width, height);

        bindMouse(subScene);
        rebuildModel(ColorSpaceType.RGB);
    }

    public StackPane getRoot() {
        return root;
    }

    public void setColorSpace(ColorSpaceType type) {
        this.space = type;
        rebuildModel(type);
    }

    public void setRgb(int r, int g, int b) {
        double[] c = com.pixellab.service.ColorSpaceMath.fromRgb(r, g, b, space);
        marker.setTranslateX(mapComponent(c, 0, -MODEL_SIZE / 2, MODEL_SIZE / 2));
        marker.setTranslateY(-mapComponent(c, 1, -MODEL_SIZE / 2, MODEL_SIZE / 2));
        marker.setTranslateZ(mapComponent(c, 2, -MODEL_SIZE / 2, MODEL_SIZE / 2));
        marker.setMaterial(new PhongMaterial(Color.rgb(r, g, b)));
    }

    private void rebuildModel(ColorSpaceType type) {
        modelGroup.getChildren().clear();
        PhongMaterial wire = new PhongMaterial(Color.web(AppColors.toHex(AppColors.BORDER)));
        wire.setSpecularColor(Color.TRANSPARENT);

        switch (type) {
            case HSV -> {
                Cylinder cylinder = new Cylinder(MODEL_SIZE / 2, MODEL_SIZE, 24);
                cylinder.setMaterial(wire);
                cylinder.setDrawMode(DrawMode.LINE);
                modelGroup.getChildren().add(cylinder);
            }
            case CMYK -> {
                Box box = new Box(MODEL_SIZE, MODEL_SIZE, MODEL_SIZE * 0.6);
                box.setMaterial(wire);
                box.setDrawMode(DrawMode.LINE);
                modelGroup.getChildren().add(box);
            }
            default -> {
                Box cube = new Box(MODEL_SIZE, MODEL_SIZE, MODEL_SIZE);
                cube.setMaterial(wire);
                cube.setDrawMode(DrawMode.LINE);
                modelGroup.getChildren().add(cube);
            }
        }
    }

    private double mapComponent(double[] c, int index, double min, double max) {
        if (index >= c.length) {
            return 0;
        }
        double maxVal = switch (space) {
            case RGB, YUV, YCBCR -> 255;
            case CMYK, HSV -> index == 0 && space == ColorSpaceType.HSV ? 360 : 100;
            case LAB -> index == 0 ? 100 : 127;
        };
        double minVal = (space == ColorSpaceType.LAB && index > 0) ? -128 : 0;
        double t = (c[index] - minVal) / (maxVal - minVal);
        t = Math.max(0, Math.min(1, t));
        return min + t * (max - min);
    }

    private void bindMouse(SubScene subScene) {
        subScene.setOnMousePressed(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                dragStartX = e.getSceneX();
                dragStartY = e.getSceneY();
                angleX = rotateX.getAngle();
                angleY = rotateY.getAngle();
            }
        });
        subScene.setOnMouseDragged(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                rotateY.setAngle(angleY + (e.getSceneX() - dragStartX) * 0.4);
                rotateX.setAngle(angleX - (e.getSceneY() - dragStartY) * 0.4);
            }
        });
        subScene.setOnScroll((ScrollEvent e) -> {
            cameraZ = Math.max(-900, Math.min(-200, cameraZ + e.getDeltaY()));
            camera.setTranslateZ(cameraZ);
        });
    }
}
