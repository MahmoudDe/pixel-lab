package com.pixellab.ui;

import com.pixellab.i18n.I18n;
import com.pixellab.model.ChannelAdjustment;
import com.pixellab.model.ColorSpaceType;
import com.pixellab.model.ImageMetadata;
import com.pixellab.model.ImageRaster;
import com.pixellab.model.ImageSession;
import com.pixellab.service.ChannelPreviewService;
import com.pixellab.service.ColorValueFormatter;
import com.pixellab.service.ImageExportService;
import com.pixellab.service.ImageProcessingService;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ChangeListener;
import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Main window: image I/O, color-space editing, 2D/3D views, and color picking.
 */
public class MainController {

    private static final List<String> IMAGE_EXTENSIONS = List.of(
            ".png", ".jpg", ".jpeg", ".bmp", ".gif", ".webp");

    @FXML private BorderPane root;
    @FXML private Label appLogoLabel;
    @FXML private Label appTaglineLabel;
    @FXML private Button btnOpen;
    @FXML private Button btnSave;
    @FXML private Button btnReset;
    @FXML private Button btnOpenEmpty;
    @FXML private Label workspaceTitleLabel;
    @FXML private Label workspaceHintLabel;
    @FXML private Menu menuFile;
    @FXML private MenuItem menuOpen;
    @FXML private MenuItem menuSave;
    @FXML private MenuItem menuReset;
    @FXML private MenuItem menuExit;
    @FXML private ScrollPane workspaceScroll;
    @FXML private StackPane workspacePane;
    @FXML private ScrollPane sidebarScroll;
    @FXML private VBox sidebarContent;
    @FXML private ImageView workspaceImageView;
    @FXML private VBox workspaceEmpty;
    @FXML private Label emptyTitleLabel;
    @FXML private Label emptySubtitleLabel;
    @FXML private Label emptyHintLabel;
    @FXML private Region statusDot;
    @FXML private ProgressIndicator statusProgress;
    @FXML private Label statusLabel;
    @FXML private Label shortcutsLabel;
    @FXML private Label sidebarTitleLabel;
    @FXML private Label sidebarSubtitleLabel;
    @FXML private Label sidebarSectionImage;
    @FXML private Label metaKeyName;
    @FXML private Label metaKeyFormat;
    @FXML private Label metaKeySize;
    @FXML private Label metaKeyDimensions;
    @FXML private Label metaNameLabel;
    @FXML private Label metaFormatLabel;
    @FXML private Label metaSizeLabel;
    @FXML private Label metaDimensionsLabel;
    @FXML private VBox optionsPlaceholder;
    @FXML private Label optionsPlaceholderTitle;
    @FXML private Label optionsPlaceholderText;
    @FXML private VBox optionsPanel;
    @FXML private Label sidebarSectionColor;
    @FXML private Label colorSpaceLabel;
    @FXML private ComboBox<ColorSpaceType> colorSpaceCombo;
    @FXML private Label sidebarSectionPicker;
    @FXML private Region colorSwatch;
    @FXML private Label colorValuesLabel;
    @FXML private Label sidebarSectionView2d;
    @FXML private StackPane colorSpace2DHost;
    @FXML private Label sidebarSectionView3d;
    @FXML private StackPane colorSpace3DHost;
    @FXML private Label view3dHintLabel;
    @FXML private Label sidebarSectionChannels;
    @FXML private VBox channelControlsBox;
    @FXML private Label sidebarSectionChannelViews;
    @FXML private HBox channelPreviewsBox;
    @FXML private Label sidebarSectionPalette;
    @FXML private Label paletteLabel;
    @FXML private Spinner<Integer> paletteSizeSpinner;
    @FXML private Label sidebarHint;

    private Stage primaryStage;
    private final ImageSession session = new ImageSession();
    private final ImageExportService exportService = new ImageExportService();
    private final ImageProcessingService processingService = new ImageProcessingService();
    private final ChannelPreviewService channelPreviewService = new ChannelPreviewService();
    private final ExecutorService processor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "pixellab-processor");
        t.setDaemon(true);
        return t;
    });
    private final List<ChannelControl> channelControls = new ArrayList<>();
    private final PauseTransition applyDebounce = new PauseTransition(Duration.millis(40));

    private ColorSpace3DView colorSpace3DView;
    private ColorSpace2DView colorSpace2DView;
    private File pendingMetadataFile;
    private long applyGeneration;

    public void setPrimaryStage(Stage primaryStage) {
        this.primaryStage = primaryStage;
    }

    @FXML
    private void initialize() {
        applyDirection(Locale.getDefault());
        bindLocalizedTexts();
        setupToolbar();
        setupSidebarLayout();
        setupImageView();
        setupDragAndDrop();
        setupColorSpaceCombo();
        setupPaletteSpinner();
        setupColorViews();
        setupImagePick();
        setupKeyboardShortcuts();
        bindSession();
        applyDebounce.setOnFinished(e -> applyEditsNow());

        updateColorSwatch(122, 162, 247);
        setStatus(I18n.get("status.ready"), StatusMode.IDLE);
        clearMetadataLabels();
        showOptionsForImage(false);
        updateWorkspaceEmpty(true);
        btnSave.setDisable(true);
        btnReset.setDisable(true);
    }

    private void setupToolbar() {
        btnOpen.setText(I18n.get("menu.open"));
        btnSave.setText(I18n.get("menu.save"));
        btnReset.setText(I18n.get("menu.reset"));
        btnOpenEmpty.setText(I18n.get("ui.empty.action"));
    }

    private void setupKeyboardShortcuts() {
        root.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.O && event.isShortcutDown()) {
                onOpenImage();
                event.consume();
            } else if (event.getCode() == KeyCode.S && event.isShortcutDown()) {
                onSaveImage();
                event.consume();
            } else if (event.getCode() == KeyCode.R && event.isShortcutDown() && event.isShiftDown()) {
                onResetImage();
                event.consume();
            }
        });
    }

    private void setupColorViews() {
        colorSpace2DView = new ColorSpace2DView(300, 120);
        colorSpace2DView.setPickListener(this::showPickedColor);
        colorSpace2DHost.getChildren().setAll(colorSpace2DView);

        colorSpace3DView = new ColorSpace3DView(300, 180);
        colorSpace3DHost.getChildren().setAll(colorSpace3DView.getRoot());
    }

    private void setupImagePick() {
        workspaceImageView.setOnMouseClicked(e -> {
            Image img = session.displayImageProperty().get();
            if (img == null) {
                return;
            }
            int[] rgb = pickPixel(img, e.getX(), e.getY());
            if (rgb != null) {
                showPickedColor(rgb[0], rgb[1], rgb[2]);
            }
        });
    }

    private int[] pickPixel(Image image, double clickX, double clickY) {
        double imgW = image.getWidth();
        double imgH = image.getHeight();
        double viewW = workspaceImageView.getBoundsInLocal().getWidth();
        double viewH = workspaceImageView.getBoundsInLocal().getHeight();
        if (viewW <= 0 || viewH <= 0) {
            return null;
        }
        double scale = Math.min(viewW / imgW, viewH / imgH);
        double dispW = imgW * scale;
        double dispH = imgH * scale;
        double offsetX = (viewW - dispW) / 2;
        double offsetY = (viewH - dispH) / 2;
        double ix = (clickX - offsetX) / scale;
        double iy = (clickY - offsetY) / scale;
        if (ix < 0 || iy < 0 || ix >= imgW || iy >= imgH) {
            return null;
        }
        PixelReader reader = image.getPixelReader();
        if (reader == null) {
            return null;
        }
        Color color = reader.getColor((int) ix, (int) iy);
        return new int[] {
                (int) Math.round(color.getRed() * 255),
                (int) Math.round(color.getGreen() * 255),
                (int) Math.round(color.getBlue() * 255)
        };
    }

    private void showPickedColor(int r, int g, int b) {
        colorValuesLabel.setText(ColorValueFormatter.formatAll(r, g, b));
        colorSpace3DView.setRgb(r, g, b);
        colorSpace2DView.setRgb(r, g, b);
        updateColorSwatch(r, g, b);
    }

    private void updateColorSwatch(int r, int g, int b) {
        String hex = String.format(Locale.ROOT, "#%02x%02x%02x", r, g, b);
        colorSwatch.setStyle(
                "-fx-background-color: " + hex + ";"
                        + "-fx-background-radius: 8;"
                        + "-fx-border-color: #3b4261;"
                        + "-fx-border-radius: 8;"
                        + "-fx-border-width: 1;"
                        + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.4), 6, 0, 0, 2);");
    }

    private void updateWorkspaceBar(ImageMetadata meta) {
        if (meta == null) {
            workspaceTitleLabel.setText(I18n.get("ui.workspace.title"));
            workspaceHintLabel.setText(I18n.get("ui.workspace.hint.empty"));
            return;
        }
        workspaceTitleLabel.setText(I18n.get("ui.workspace.title"));
        workspaceHintLabel.setText(
                (int) meta.width() + " × " + (int) meta.height() + " · " + meta.format());
    }

    private void setupSidebarLayout() {
        sidebarScroll.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        sidebarScroll.viewportBoundsProperty().addListener((obs, oldBounds, bounds) -> {
            double w = bounds.getWidth();
            if (w > 0) {
                sidebarContent.setPrefWidth(Math.max(280, w));
            }
        });
    }

    private void setupImageView() {
        workspaceImageView.setPreserveRatio(true);
        workspaceImageView.setSmooth(true);
        workspaceImageView.fitWidthProperty().bind(
                Bindings.createDoubleBinding(
                        () -> Math.max(0, workspacePane.getWidth() - 32),
                        workspacePane.widthProperty()));
        workspaceImageView.fitHeightProperty().bind(
                Bindings.createDoubleBinding(
                        () -> Math.max(0, workspacePane.getHeight() - 32),
                        workspacePane.heightProperty()));
        workspacePane.getStyleClass().add("workspace-drop-target");
    }

    private void setupDragAndDrop() {
        workspacePane.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
                if (!workspacePane.getStyleClass().contains("workspace-drag-over")) {
                    workspacePane.getStyleClass().add("workspace-drag-over");
                }
            }
            event.consume();
        });
        workspacePane.setOnDragExited(event -> workspacePane.getStyleClass().remove("workspace-drag-over"));
        workspacePane.setOnDragDropped(event -> {
            Dragboard board = event.getDragboard();
            boolean success = false;
            if (board.hasFiles()) {
                List<File> files = board.getFiles();
                if (!files.isEmpty() && isSupportedImage(files.get(0))) {
                    loadImageFile(files.get(0));
                    success = true;
                }
            }
            event.setDropCompleted(success);
            event.consume();
        });
    }

    private void setupColorSpaceCombo() {
        colorSpaceCombo.getItems().setAll(ColorSpaceType.values());
        colorSpaceCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ColorSpaceType value) {
                return value == null ? "" : value.displayName();
            }

            @Override
            public ColorSpaceType fromString(String string) {
                return null;
            }
        });
        colorSpaceCombo.setValue(ColorSpaceType.RGB);
        colorSpaceCombo.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                session.activeColorSpaceProperty().set(newVal);
                colorSpace3DView.setColorSpace(newVal);
                colorSpace2DView.setColorSpace(newVal);
                if (session.hasImage()) {
                    rebuildChannelControls(newVal);
                    updateChannelPreviews();
                }
            }
        });
    }

    private void setupPaletteSpinner() {
        paletteSizeSpinner.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(2, 256, 256));
        paletteSizeSpinner.valueProperty().addListener((obs, o, n) -> scheduleApplyEdits());
    }

    private void bindSession() {
        workspaceImageView.imageProperty().bind(session.displayImageProperty());
        session.metadataProperty().addListener((obs, oldMeta, meta) -> updateMetadataLabels(meta));
        session.activeColorSpaceProperty().set(colorSpaceCombo.getValue());
    }

    private void bindLocalizedTexts() {
        appLogoLabel.setText(I18n.get("ui.brand"));
        appTaglineLabel.setText(I18n.get("ui.tagline"));
        sidebarTitleLabel.setText(I18n.get("ui.sidebar.title"));
        sidebarSubtitleLabel.setText(I18n.get("ui.sidebar.subtitle"));
        emptyTitleLabel.setText(I18n.get("ui.empty.title"));
        emptySubtitleLabel.setText(I18n.get("ui.empty.subtitle"));
        emptyHintLabel.setText(I18n.get("ui.empty.hint"));
        view3dHintLabel.setText(I18n.get("ui.view3d.hint"));
        menuFile.setText(I18n.get("menu.file"));
        menuOpen.setText(I18n.get("menu.open"));
        menuSave.setText(I18n.get("menu.save"));
        menuReset.setText(I18n.get("menu.reset"));
        menuExit.setText(I18n.get("menu.exit"));
        metaKeyName.setText(I18n.get("meta.name"));
        metaKeyFormat.setText(I18n.get("meta.format"));
        metaKeySize.setText(I18n.get("meta.size"));
        metaKeyDimensions.setText(I18n.get("meta.dimensions"));
        sidebarSectionImage.setText(I18n.get("sidebar.image"));
        sidebarSectionColor.setText(I18n.get("sidebar.color"));
        colorSpaceLabel.setText(I18n.get("sidebar.colorSpace"));
        optionsPlaceholderTitle.setText(I18n.get("options.placeholder.title"));
        optionsPlaceholderText.setText(I18n.get("options.placeholder"));
        workspaceTitleLabel.setText(I18n.get("ui.workspace.title"));
        workspaceHintLabel.setText(I18n.get("ui.workspace.hint.empty"));
        shortcutsLabel.setText(I18n.get("ui.shortcuts"));
        sidebarSectionPicker.setText(I18n.get("sidebar.picker"));
        sidebarSectionView2d.setText(I18n.get("sidebar.view2d"));
        sidebarSectionView3d.setText(I18n.get("sidebar.view3d"));
        sidebarSectionChannels.setText(I18n.get("sidebar.channels"));
        sidebarSectionChannelViews.setText(I18n.get("sidebar.channelViews"));
        sidebarSectionPalette.setText(I18n.get("sidebar.palette"));
        paletteLabel.setText(I18n.get("palette.colors"));
        sidebarHint.setText(I18n.get("sidebar.hint"));
        colorValuesLabel.setText(I18n.get("picker.hint"));
    }

    private void applyDirection(Locale locale) {
        if (locale != null && locale.getLanguage().toLowerCase(Locale.ROOT).startsWith("ar")) {
            root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        }
    }

    private enum StatusMode { IDLE, OK, BUSY }

    private void setStatus(String message, StatusMode mode) {
        statusLabel.setText(message);
        statusDot.getStyleClass().removeAll("status-dot-idle", "status-dot-busy");
        boolean busy = mode == StatusMode.BUSY;
        statusProgress.setVisible(busy);
        statusProgress.setManaged(busy);
        statusDot.setVisible(!busy);
        statusDot.setManaged(!busy);
        switch (mode) {
            case BUSY -> statusDot.getStyleClass().add("status-dot-busy");
            case OK -> { /* default green dot */ }
            default -> statusDot.getStyleClass().add("status-dot-idle");
        }
    }

    private void updateWorkspaceEmpty(boolean empty) {
        workspaceEmpty.setVisible(empty);
        workspaceEmpty.setManaged(empty);
        workspaceImageView.setOpacity(empty ? 0 : 1);
    }

    @FXML
    private void onOpenImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.get("dialog.open.title"));
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        I18n.get("filechooser.images"),
                        "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif", "*.webp"));
        File file = chooser.showOpenDialog(primaryStage);
        if (file != null) {
            loadImageFile(file);
        }
    }

    @FXML
    private void onSaveImage() {
        if (!session.hasImage()) {
            setStatus(I18n.get("status.noImage"), StatusMode.IDLE);
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.get("dialog.save.title"));
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("PNG", "*.png"),
                new FileChooser.ExtensionFilter("JPEG", "*.jpg", "*.jpeg"));
        File file = chooser.showSaveDialog(primaryStage);
        if (file == null) {
            return;
        }
        try {
            exportService.save(session.displayImageProperty().get(), file);
            setStatus(I18n.get("status.saved") + " · " + file.getName(), StatusMode.OK);
        } catch (Exception e) {
            setStatus(I18n.get("status.save.error"), StatusMode.IDLE);
        }
    }

    @FXML
    private void onResetImage() {
        if (session.hasImage()) {
            rebuildChannelControls(colorSpaceCombo.getValue());
            applyEditsNow();
            setStatus(I18n.get("status.reset"), StatusMode.OK);
        }
    }

    @FXML
    private void onExit() {
        processor.shutdownNow();
        Platform.exit();
    }

    private void loadImageFile(File file) {
        try {
            if (!isSupportedImage(file)) {
                setStatus(I18n.get("status.unsupported"), StatusMode.IDLE);
                return;
            }
            if (!Files.isReadable(file.toPath())) {
                setStatus(I18n.get("status.unreadable"), StatusMode.IDLE);
                return;
            }
            pendingMetadataFile = file;
            Image image = new Image(file.toURI().toString(), true);
            attachMetadataWhenReady(file, image);
            session.open(file, image);
            colorSpaceCombo.setValue(ColorSpaceType.RGB);
            showOptionsForImage(true);
            updateWorkspaceEmpty(false);
            rebuildChannelControls(ColorSpaceType.RGB);
            StackPane.setAlignment(workspaceImageView, Pos.CENTER);
            setStatus(I18n.get("status.loaded") + " · " + file.getName(), StatusMode.OK);
        } catch (Exception e) {
            setStatus(I18n.get("status.load.error"), StatusMode.IDLE);
        }
    }

    private void attachMetadataWhenReady(File file, Image image) {
        Runnable update = () -> {
            if (pendingMetadataFile != file) {
                return;
            }
            double w = image.getWidth();
            double h = image.getHeight();
            if (w > 0 && h > 0) {
                ImageMetadata meta = ImageMetadata.fromFile(file, w, h);
                session.metadataProperty().set(meta);
                try {
                    session.setSourceRaster(ImageRaster.fromImage(image));
                    Platform.runLater(() -> {
                        updateMetadataLabels(meta);
                        updateChannelPreviews();
                        applyEditsNow();
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> setStatus(I18n.get("status.load.error"), StatusMode.IDLE));
                }
            }
        };
        if (image.isBackgroundLoading()) {
            ChangeListener<Number> listener = new ChangeListener<>() {
                @Override
                public void changed(
                        javafx.beans.value.ObservableValue<? extends Number> obs,
                        Number oldVal,
                        Number progress) {
                    if (progress.doubleValue() >= 1.0 && !image.isError()) {
                        image.progressProperty().removeListener(this);
                        Platform.runLater(update);
                    }
                }
            };
            image.progressProperty().addListener(listener);
        } else {
            update.run();
        }
    }

    private void showOptionsForImage(boolean hasImage) {
        optionsPanel.setVisible(hasImage);
        optionsPanel.setManaged(hasImage);
        optionsPlaceholder.setVisible(!hasImage);
        optionsPlaceholder.setManaged(!hasImage);
        btnSave.setDisable(!hasImage);
        btnReset.setDisable(!hasImage);
    }

    private void rebuildChannelControls(ColorSpaceType space) {
        channelControlsBox.getChildren().clear();
        channelControls.clear();
        if (space == null) {
            return;
        }
        String[] labels = space.channelLabels();
        for (int i = 0; i < labels.length; i++) {
            channelControlsBox.getChildren().add(createChannelRow(labels[i], i));
        }
        scheduleApplyEdits();
    }

    private void updateChannelPreviews() {
        channelPreviewsBox.getChildren().clear();
        if (!session.hasImage() || colorSpaceCombo.getValue() == null) {
            return;
        }
        ImageRaster raster = session.sourceRaster().orElse(null);
        if (raster == null) {
            return;
        }
        ColorSpaceType space = colorSpaceCombo.getValue();
        Image[] previews = channelPreviewService.buildPreviews(raster, space);
        String[] labels = space.channelLabels();
        for (int i = 0; i < previews.length; i++) {
            VBox cell = new VBox(6);
            cell.getStyleClass().add("channel-preview-card");
            cell.setAlignment(Pos.TOP_CENTER);
            Label label = new Label(labels[i]);
            label.getStyleClass().add("channel-preview-label");
            ImageView view = new ImageView(previews[i]);
            view.getStyleClass().add("channel-preview-image");
            view.setFitWidth(76);
            view.setFitHeight(76);
            view.setPreserveRatio(true);
            cell.getChildren().addAll(label, view);
            channelPreviewsBox.getChildren().add(cell);
        }
    }

    private VBox createChannelRow(String channelName, int index) {
        Label nameLabel = new Label(channelName);
        nameLabel.getStyleClass().add("channel-badge");

        Label valueLabel = new Label("100%");
        valueLabel.getStyleClass().add("channel-value");

        Slider slider = new Slider(0, 100, 100);
        slider.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(slider, Priority.ALWAYS);

        CheckBox disableBox = new CheckBox(I18n.get("channel.disable"));

        slider.valueProperty().addListener((obs, o, v) -> {
            valueLabel.setText(String.format(Locale.ROOT, "%.0f%%", v.doubleValue()));
            scheduleApplyEdits();
        });

        disableBox.selectedProperty().addListener((obs, o, disabled) -> {
            slider.setDisable(disabled);
            if (disabled) {
                valueLabel.setText(I18n.get("channel.off"));
            } else {
                valueLabel.setText(String.format(Locale.ROOT, "%.0f%%", slider.getValue()));
            }
            scheduleApplyEdits();
        });

        HBox header = new HBox(8, nameLabel, slider, valueLabel);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setMaxWidth(Double.MAX_VALUE);

        VBox row = new VBox(4, header, disableBox);
        row.getStyleClass().add("channel-row");
        row.setMaxWidth(Double.MAX_VALUE);
        channelControls.add(new ChannelControl(index, slider, disableBox));
        return row;
    }

    private void updateMetadataLabels(ImageMetadata meta) {
        if (meta == null) {
            clearMetadataLabels();
            updateWorkspaceBar(null);
            return;
        }
        metaNameLabel.setText(meta.fileName());
        metaFormatLabel.setText(meta.format());
        metaSizeLabel.setText(meta.sizeLabel());
        metaDimensionsLabel.setText((int) meta.width() + " × " + (int) meta.height());
        updateWorkspaceBar(meta);
    }

    private void clearMetadataLabels() {
        metaNameLabel.setText("—");
        metaFormatLabel.setText("—");
        metaSizeLabel.setText("—");
        metaDimensionsLabel.setText("—");
        updateWorkspaceBar(null);
    }

    private static boolean isSupportedImage(File file) {
        if (file == null || !file.isFile()) {
            return false;
        }
        String name = file.getName().toLowerCase(Locale.ROOT);
        return IMAGE_EXTENSIONS.stream().anyMatch(name::endsWith);
    }

    private void scheduleApplyEdits() {
        applyDebounce.playFromStart();
    }

    private void applyEditsNow() {
        if (!session.hasImage() || colorSpaceCombo.getValue() == null) {
            return;
        }
        ImageRaster raster = session.sourceRaster().orElse(null);
        if (raster == null) {
            return;
        }
        ChannelAdjustment[] adjustments = collectAdjustments();
        int paletteSize = paletteSizeSpinner.getValue() != null ? paletteSizeSpinner.getValue() : 256;
        ColorSpaceType space = colorSpaceCombo.getValue();
        long generation = ++applyGeneration;
        Platform.runLater(() -> setStatus(I18n.get("status.processing"), StatusMode.BUSY));

        processor.submit(() -> {
            int[] pixels = processingService.apply(raster, space, adjustments, paletteSize);
            Platform.runLater(() -> {
                if (generation != applyGeneration) {
                    return;
                }
                session.updateDisplayPixels(pixels);
                String name = session.sourceFile().map(File::getName).orElse("");
                setStatus(I18n.get("status.loaded") + (name.isEmpty() ? "" : " · " + name), StatusMode.OK);
            });
        });
    }

    private ChannelAdjustment[] collectAdjustments() {
        ChannelAdjustment[] out = new ChannelAdjustment[channelControls.size()];
        for (int i = 0; i < channelControls.size(); i++) {
            ChannelControl cc = channelControls.get(i);
            double gain = cc.disableBox().isSelected() ? 0 : cc.slider().getValue() / 100.0;
            out[i] = new ChannelAdjustment(gain, !cc.disableBox().isSelected());
        }
        return out;
    }

    private record ChannelControl(int index, Slider slider, CheckBox disableBox) {}
}
