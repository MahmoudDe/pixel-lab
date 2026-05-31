package com.pixellab.ui;

import com.pixellab.model.ColorSpaceType;
import com.pixellab.service.ColorSpaceMath;
import com.pixellab.theme.AppColors;
import javafx.geometry.Bounds;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.DepthTest;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.ScrollEvent;
import javafx.beans.binding.Bindings;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Shape3D;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

/**
 * Rotatable / zoomable 3D color-space model with a marker for the picked color.
 * Scroll and drag are consumed so the sidebar does not scroll underneath.
 */
public final class ColorSpace3DView {

    private static final double MODEL_SIZE = 120;
    private static final double HALF_BOX = MODEL_SIZE / 2.0;
    private static final double EDGE_RADIUS = 1.4;
    private static final double MARKER_RADIUS = 8;
    /** Face alpha for cube / cylinder hull (0 = invisible, 1 = opaque). */
    private static final double HULL_ALPHA = 0.14;
    private static final double MIN_VIEWPORT = 2;

    private final StackPane root = new StackPane();
    private final Group content = new Group();
    private final Group modelGroup = new Group();
    private final Sphere marker = new Sphere(MARKER_RADIUS);
    /** High-contrast ring so dot stays visible against any hue. */
    private final Sphere markerRing = new Sphere(MARKER_RADIUS + 1.5);
    private final PerspectiveCamera camera = new PerspectiveCamera(true);
    private final Rotate rotateX = new Rotate(25, Rotate.X_AXIS);
    private final Rotate rotateY = new Rotate(-35, Rotate.Y_AXIS);

    private SubScene subScene;
    private double dragStartX;
    private double dragStartY;
    private double angleX;
    private double angleY;
    private double cameraZ = -380;
    private ColorSpaceType space = ColorSpaceType.RGB;

    public ColorSpace3DView() {
        marker.setMaterial(new PhongMaterial(Color.WHITE));
        markerRing.setMaterial(wireMaterial(Color.web(AppColors.toHex(AppColors.BACKGROUND))));
        markerRing.setDrawMode(javafx.scene.shape.DrawMode.LINE);
        markerRing.setMouseTransparent(true);

        AmbientLight ambient = new AmbientLight(Color.color(0.92, 0.93, 0.96, 0.75));
        PointLight key = new PointLight(Color.color(1, 1, 1, 0.9));
        key.setTranslateX(-180);
        key.setTranslateY(-120);
        key.setTranslateZ(-200);
        PointLight fill = new PointLight(Color.color(0.7, 0.8, 1, 0.5));
        fill.setTranslateX(200);
        fill.setTranslateY(80);
        fill.setTranslateZ(100);

        // Ring behind fill so silhouette reads on dark hues; draws on top via order + wireframe.
        content.getChildren().addAll(ambient, key, fill, modelGroup, markerRing, marker);
        content.getTransforms().addAll(rotateX, rotateY);

        subScene = new SubScene(content, 280, 200, true, SceneAntialiasing.BALANCED);
        subScene.setFill(Color.web(AppColors.toHex(AppColors.SURFACE_ELEVATED)));
        subScene.setCamera(camera);
        subScene.setCache(false);
        camera.setFieldOfView(42);
        camera.setNearClip(0.1);
        camera.setFarClip(3000);
        camera.setTranslateZ(cameraZ);

        root.getChildren().add(subScene);
        root.setMinSize(200, 180);
        root.setPrefSize(280, 200);
        root.setPickOnBounds(true);
        root.setCache(false);
        root.getStyleClass().add("view-port-3d");
        StackPane.setAlignment(subScene, javafx.geometry.Pos.CENTER);

        bindInteraction(subScene);
        bindInteraction(root);

        rebuildModel(ColorSpaceType.RGB);
        setRgb(128, 128, 128);
    }

    public StackPane getRoot() {
        return root;
    }

    /** Bind 3D viewport size to the FXML host pane. */
    public void bindToHost(StackPane host) {
        if (host == null) {
            return;
        }
        host.getStyleClass().add("view-port-3d");
        host.setMinHeight(200);
        host.setPrefHeight(200);
        host.setCache(false);

        var w = Bindings.createDoubleBinding(
                () -> viewportDim(host.getWidth() - 8), host.widthProperty());
        var h = Bindings.createDoubleBinding(
                () -> viewportDim(host.getHeight() - 8), host.heightProperty());

        subScene.widthProperty().bind(w);
        subScene.heightProperty().bind(h);
        root.prefWidthProperty().bind(w);
        root.prefHeightProperty().bind(h);
        root.minWidthProperty().bind(w);
        root.minHeightProperty().bind(h);

        host.addEventFilter(ScrollEvent.ANY, this::handleScroll);
    }

    private static double viewportDim(double value) {
        if (!Double.isFinite(value) || value < MIN_VIEWPORT) {
            return MIN_VIEWPORT;
        }
        return value;
    }

    public void setColorSpace(ColorSpaceType type) {
        this.space = type;
        rebuildModel(type);
        marker.setVisible(true);
    }

    /** True when scene coordinates are over the 3D viewport (for sidebar scroll routing). */
    public boolean isOverViewport(double sceneX, double sceneY) {
        if (root.getScene() == null) {
            return false;
        }
        Bounds b = root.localToScene(root.getBoundsInLocal());
        return b.contains(sceneX, sceneY);
    }

    public void zoomFromScroll(ScrollEvent e) {
        handleScroll(e);
    }

    public void setRgb(int r, int g, int b) {
        double[] c = ColorSpaceMath.fromRgb(r, g, b, space);
        positionMarker(c);
        var mat = new PhongMaterial(Color.rgb(r, g, b));
        mat.setSpecularPower(96);
        mat.setSpecularColor(Color.color(1, 1, 1, 0.45));
        marker.setMaterial(mat);
    }

    private void positionMarker(double[] c) {
        double ix;
        double iy;
        double iz;

        if (space == ColorSpaceType.HSV && c.length >= 3) {
            double hRad = Math.toRadians(c[0]);
            double sNorm = clamp01(c[1] / 100.0);
            double vNorm = clamp01(c[2] / 100.0);
            double cylR = sNorm * HALF_BOX;
            ix = cylR * Math.sin(hRad);
            iz = cylR * Math.cos(hRad);
            iy = (vNorm - 0.5) * MODEL_SIZE;
        } else {
            ix = mapLinear(c, 0);
            iy = -mapLinear(c, 1);
            iz = mapLinear(c, 2);
        }

        marker.setTranslateX(ix);
        marker.setTranslateY(iy);
        marker.setTranslateZ(iz);
        markerRing.setTranslateX(ix);
        markerRing.setTranslateY(iy);
        markerRing.setTranslateZ(iz);
    }

    private double mapLinear(double[] c, int index) {
        if (index >= c.length) {
            return 0;
        }
        double maxVal = maxFor(space, index);
        double minVal = minFor(space, index);
        double t = clamp01((c[index] - minVal) / (maxVal - minVal));
        return -MODEL_SIZE / 2 + t * MODEL_SIZE;
    }

    private static double maxFor(ColorSpaceType space, int ch) {
        return switch (space) {
            case RGB, YUV, YCBCR -> 255;
            case CMYK -> 100;
            case HSV -> ch == 0 ? 360 : 100;
            case LAB -> ch == 0 ? 100 : 127;
        };
    }

    private static double minFor(ColorSpaceType space, int ch) {
        return (space == ColorSpaceType.LAB && ch > 0) ? -128 : 0;
    }

    private void rebuildModel(ColorSpaceType type) {
        modelGroup.getChildren().clear();
        Color edgeColor = Color.web(AppColors.toHex(AppColors.ACCENT));
        Color fillColor = Color.web(AppColors.toHex(AppColors.BORDER));

        switch (type) {
            case HSV -> buildHsvModel(edgeColor, fillColor);
            case CMYK -> buildBoxModel(MODEL_SIZE, MODEL_SIZE, MODEL_SIZE * 0.65, edgeColor, fillColor);
            default -> buildBoxModel(MODEL_SIZE, MODEL_SIZE, MODEL_SIZE, edgeColor, fillColor);
        }
        addAxes(modelGroup);
    }

    private void buildHsvModel(Color edgeColor, Color fillColor) {
        double h = MODEL_SIZE;
        double r = MODEL_SIZE / 2.0;
        Cylinder body = new Cylinder(r, h, 32);
        applyGlassSurface(body, glassMaterial(fillColor));
        modelGroup.getChildren().add(body);

        PhongMaterial wire = wireMaterial(edgeColor);
        Cylinder outline = new Cylinder(r, h, 32);
        outline.setMaterial(wire);
        outline.setDrawMode(javafx.scene.shape.DrawMode.LINE);
        modelGroup.getChildren().add(outline);

        int segments = 24;
        for (int i = 0; i < segments; i++) {
            double a1 = 2 * Math.PI * i / segments;
            double a2 = 2 * Math.PI * (i + 1) / segments;
            double yTop = -h / 2;
            double yBot = h / 2;
            addEdge(modelGroup,
                    r * Math.sin(a1), yTop, r * Math.cos(a1),
                    r * Math.sin(a2), yTop, r * Math.cos(a2),
                    wire);
            addEdge(modelGroup,
                    r * Math.sin(a1), yBot, r * Math.cos(a1),
                    r * Math.sin(a2), yBot, r * Math.cos(a2),
                    wire);
        }
    }

    private void buildBoxModel(double w, double h, double d, Color edgeColor, Color fillColor) {
        Box box = new Box(w, h, d);
        applyGlassSurface(box, glassMaterial(fillColor));
        modelGroup.getChildren().add(box);

        PhongMaterial wire = wireMaterial(edgeColor);
        addBoxWireframe(modelGroup, w, h, d, wire);
    }

    private void addAxes(Group target) {
        double len = MODEL_SIZE * 0.55;
        PhongMaterial xMat = wireMaterial(Color.web("#f7768e"));
        PhongMaterial yMat = wireMaterial(Color.web("#9ece6a"));
        PhongMaterial zMat = wireMaterial(Color.web("#7aa2f7"));
        addEdge(target, 0, 0, 0, len, 0, 0, xMat);
        addEdge(target, 0, 0, 0, 0, -len, 0, yMat);
        addEdge(target, 0, 0, 0, 0, 0, len, zMat);
    }

    private static PhongMaterial wireMaterial(Color color) {
        PhongMaterial m = new PhongMaterial(color);
        m.setSpecularColor(Color.TRANSPARENT);
        m.setSpecularPower(0);
        return m;
    }

    private static PhongMaterial glassMaterial(Color tint) {
        PhongMaterial m = new PhongMaterial(Color.color(
                tint.getRed(), tint.getGreen(), tint.getBlue(), HULL_ALPHA));
        m.setSpecularColor(Color.color(1, 1, 1, 0.25));
        m.setSpecularPower(48);
        return m;
    }

    private static void applyGlassSurface(Shape3D shape, PhongMaterial glass) {
        shape.setMaterial(glass);
        shape.setCullFace(CullFace.NONE);
        // Do not occlude the marker through alpha-tested faces (JavaFX still writes depth otherwise).
        shape.setDepthTest(DepthTest.DISABLE);
    }

    private static void addBoxWireframe(Group group, double w, double h, double d, PhongMaterial mat) {
        double hx = w / 2;
        double hy = h / 2;
        double hz = d / 2;
        double[][] c = {
                {-hx, -hy, -hz}, {hx, -hy, -hz}, {hx, hy, -hz}, {-hx, hy, -hz},
                {-hx, -hy, hz}, {hx, -hy, hz}, {hx, hy, hz}, {-hx, hy, hz}
        };
        int[][] edges = {
                {0, 1}, {1, 2}, {2, 3}, {3, 0},
                {4, 5}, {5, 6}, {6, 7}, {7, 4},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] e : edges) {
            addEdge(group, c[e[0]][0], c[e[0]][1], c[e[0]][2],
                    c[e[1]][0], c[e[1]][1], c[e[1]][2], mat);
        }
    }

    private static void addEdge(Group group,
            double x1, double y1, double z1,
            double x2, double y2, double z2,
            PhongMaterial mat) {
        Point3D start = new Point3D(x1, y1, z1);
        Point3D end = new Point3D(x2, y2, z2);
        Point3D diff = end.subtract(start);
        double len = diff.magnitude();
        if (len < 1e-4) {
            return;
        }

        Cylinder edge = new Cylinder(EDGE_RADIUS, len);
        edge.setMaterial(mat);

        Point3D mid = start.midpoint(end);
        edge.getTransforms().add(new Translate(mid.getX(), mid.getY(), mid.getZ()));

        Point3D axis = diff.crossProduct(new Point3D(0, 1, 0));
        double angle = Math.toDegrees(Math.acos(clamp(diff.normalize().dotProduct(new Point3D(0, 1, 0)), -1, 1)));
        if (axis.magnitude() > 1e-4) {
            edge.getTransforms().add(new Rotate(angle, axis));
        } else if (diff.getY() < 0) {
            edge.getTransforms().add(new Rotate(180, Rotate.X_AXIS));
        }
        group.getChildren().add(edge);
    }

    private void bindInteraction(Node node) {
        node.addEventFilter(ScrollEvent.ANY, this::handleScroll);
        node.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                dragStartX = e.getSceneX();
                dragStartY = e.getSceneY();
                angleX = rotateX.getAngle();
                angleY = rotateY.getAngle();
                e.consume();
            }
        });
        node.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_DRAGGED, e -> {
            if (e.isPrimaryButtonDown()) {
                rotateY.setAngle(angleY + (e.getSceneX() - dragStartX) * 0.45);
                rotateX.setAngle(clamp(angleX - (e.getSceneY() - dragStartY) * 0.45, -85, 85));
                e.consume();
            }
        });
    }

    private void handleScroll(ScrollEvent e) {
        double delta = e.getDeltaY();
        if (Math.abs(delta) < 1e-3) {
            delta = e.getDeltaX();
        }
        cameraZ = clamp(cameraZ + delta * 0.8, -720, -220);
        camera.setTranslateZ(cameraZ);
        e.consume();
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double clamp01(double v) {
        return clamp(v, 0, 1);
    }
}
