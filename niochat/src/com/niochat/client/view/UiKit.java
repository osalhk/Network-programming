package com.niochat.client.view;

// Owner: Member 2, MVC View - shared visual helpers | Lecture topic: GUI Components & Reusable Visual Building Blocks
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/** Small factory helpers shared by the login and chat screens. */
public final class UiKit {
    private UiKit() {}

    public static final String STYLESHEET = UiKit.class.getResource("niochat.css").toExternalForm();

    /** Material-style 24x24 icon outlines, rendered as Region shapes so CSS controls their colour. */
    public static final class Icons {
        public static final String SEND = "M2.01 21L23 12 2.01 3 2 10l15 2-15 2z";
        public static final String ATTACH = "M16.5 6v11.5c0 2.21-1.79 4-4 4s-4-1.79-4-4V5c0-1.38 1.12-2.5 2.5-2.5s2.5 1.12 2.5 2.5v10.5c0 .55-.45 1-1 1s-1-.45-1-1V6H10v9.5c0 1.38 1.12 2.5 2.5 2.5s2.5-1.12 2.5-2.5V5c0-2.21-1.79-4-4-4S7 2.79 7 5v12.5c0 3.04 2.46 5.5 5.5 5.5s5.5-2.46 5.5-5.5V6h-1.5z";
        public static final String ADD = "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z";
        public static final String HASH = "M20 10V8h-4V4h-2v4h-4V4H8v4H4v2h4v4H4v2h4v4h2v-4h4v4h2v-4h4v-2h-4v-4h4zm-6 4h-4v-4h4v4z";
        public static final String FILE = "M6 2c-1.1 0-1.99.9-1.99 2L4 20c0 1.1.89 2 1.99 2H18c1.1 0 2-.9 2-2V8l-6-6H6zm7 7V3.5L18.5 9H13z";
        public static final String DOWNLOAD = "M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z";
        public static final String UPLOAD = "M9 16h6v-6h4l-7-7-7 7h4zm-4 2h14v2H5z";
        public static final String REFRESH = "M17.65 6.35A7.958 7.958 0 0012 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08A5.99 5.99 0 0112 18c-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z";
        public static final String SEARCH = "M15.5 14h-.79l-.28-.27A6.471 6.471 0 0016 9.5 6.5 6.5 0 109.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z";
        public static final String LOCK = "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z";
        public static final String PERSON = "M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z";
        public static final String SERVER = "M20 13H4c-.55 0-1 .45-1 1v6c0 .55.45 1 1 1h16c.55 0 1-.45 1-1v-6c0-.55-.45-1-1-1zM7 19c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zM20 3H4c-.55 0-1 .45-1 1v6c0 .55.45 1 1 1h16c.55 0 1-.45 1-1V4c0-.55-.45-1-1-1zM7 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z";
        public static final String BOLT = "M7 2v11h3v9l7-12h-4l4-8z";
        public static final String SHIELD = "M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4z";
        public static final String WIFI = "M1 9l2 2c4.97-4.97 13.03-4.97 18 0l2-2C16.93 2.93 7.08 2.93 1 9zm8 8l3 3 3-3a4.237 4.237 0 00-6 0zm-4-4l2 2a7.074 7.074 0 0110 0l2-2C15.14 9.14 8.87 9.14 5 13z";
        public static final String CHAT = "M20 2H4c-1.1 0-1.99.9-1.99 2L2 22l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zM6 9h12v2H6V9zm8 5H6v-2h8v2zm4-6H6V6h12v2z";
        public static final String LOGOUT = "M17 7l-1.41 1.41L18.17 11H8v2h10.17l-2.58 2.58L17 17l5-5zM4 5h8V3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h8v-2H4V5z";
        public static final String LINK = "M3.9 12c0-1.71 1.39-3.1 3.1-3.1h4V7H7c-2.76 0-5 2.24-5 5s2.24 5 5 5h4v-1.9H7c-1.71 0-3.1-1.39-3.1-3.1zM8 13h8v-2H8v2zm9-6h-4v1.9h4c1.71 0 3.1 1.39 3.1 3.1s-1.39 3.1-3.1 3.1h-4V17h4c2.76 0 5-2.24 5-5s-2.24-5-5-5z";
        public static final String PEOPLE = "M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z";
        public static final String CHECK = "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z";
        public static final String ERROR = "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z";
        public static final String CLOSE = "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z";

        private Icons() {}
    }

    /** Creates an icon from a raw SVG path (see {@link Icons}); FXML files use {@link Icon} directly. */
    public static Icon icon(String svgPath, double size, String... extraClasses) {
        Icon icon = new Icon();
        icon.setPath(svgPath);
        icon.setSize(size);
        icon.getStyleClass().addAll(extraClasses);
        return icon;
    }

    /** An icon centred inside a styled square tile (used for logos and feature bullets). */
    public static StackPane iconTile(String svgPath, double iconSize, String tileClass, String... iconClasses) {
        StackPane tile = new StackPane(icon(svgPath, iconSize, iconClasses));
        tile.getStyleClass().add(tileClass);
        return tile;
    }

    public static Button iconButton(String svgPath, double size, String tooltip) {
        Button b = new Button();
        b.setGraphic(icon(svgPath, size));
        b.getStyleClass().setAll("button", "icon-button");
        if (tooltip != null) {
            Tooltip t = new Tooltip(tooltip);
            t.setShowDelay(Duration.millis(350));
            b.setTooltip(t);
        }
        return b;
    }

    public static Region hgrow() {
        Region r = new Region();
        HBox.setHgrow(r, javafx.scene.layout.Priority.ALWAYS);
        return r;
    }

    public static Region vgrow() {
        Region r = new Region();
        javafx.scene.layout.VBox.setVgrow(r, javafx.scene.layout.Priority.ALWAYS);
        return r;
    }

    // ------------------------------------------------------------------ avatars

    private static final String[][] AVATAR_GRADIENTS = {
            {"#f472b6", "#db2777"}, {"#a78bfa", "#7c3aed"}, {"#60a5fa", "#2563eb"}, {"#34d399", "#059669"},
            {"#fbbf24", "#d97706"}, {"#f87171", "#dc2626"}, {"#22d3ee", "#0891b2"}, {"#fb923c", "#ea580c"},
            {"#a3e635", "#65a30d"}, {"#e879f9", "#c026d3"},
    };

    private static int paletteIndex(String name) {
        return Math.floorMod(name == null ? 0 : name.toLowerCase().hashCode(), AVATAR_GRADIENTS.length);
    }

    /** Stable accent colour for a user name (used for sender labels). */
    public static Color nameColor(String name) {
        return Color.web(AVATAR_GRADIENTS[paletteIndex(name)][0]);
    }

    public static String initials(String name) {
        if (name == null || name.isBlank()) return "?";
        String n = name.trim();
        String[] parts = n.split("[\\s._-]+");
        if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
        }
        return n.substring(0, Math.min(n.length(), 2)).toUpperCase();
    }

    public static StackPane avatar(String name, double size) {
        String[] g = AVATAR_GRADIENTS[paletteIndex(name)];
        Circle c = new Circle(size / 2);
        c.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web(g[0])), new Stop(1, Color.web(g[1]))));
        Label l = new Label(initials(name));
        l.getStyleClass().add("avatar-text");
        l.setStyle("-fx-font-size: " + Math.round(size * 0.38) + "px;");
        StackPane sp = new StackPane(c, l);
        sp.setMinSize(size, size);
        sp.setPrefSize(size, size);
        sp.setMaxSize(size, size);
        return sp;
    }

    /** Avatar with a small presence dot in the bottom-right corner. */
    public static StackPane avatarWithStatus(String name, double size, Circle statusDot) {
        StackPane av = avatar(name, size);
        statusDot.getStyleClass().add("status-ring");
        StackPane.setAlignment(statusDot, Pos.BOTTOM_RIGHT);
        statusDot.setTranslateX(2);
        statusDot.setTranslateY(2);
        av.getChildren().add(statusDot);
        return av;
    }

    // ------------------------------------------------------------------ animation helpers

    public static void fadeSlideIn(Node node, double fromY, int millis) {
        node.setOpacity(0);
        node.setTranslateY(fromY);
        FadeTransition f = new FadeTransition(Duration.millis(millis), node);
        f.setToValue(1);
        TranslateTransition t = new TranslateTransition(Duration.millis(millis), node);
        t.setToY(0);
        t.setInterpolator(Interpolator.EASE_OUT);
        new ParallelTransition(f, t).play();
    }

    public static void shake(Node node) {
        TranslateTransition t = new TranslateTransition(Duration.millis(55), node);
        t.setFromX(0);
        t.setByX(9);
        t.setCycleCount(6);
        t.setAutoReverse(true);
        t.setOnFinished(e -> node.setTranslateX(0));
        t.play();
    }

    public enum ToastKind { INFO, SUCCESS, ERROR }

    /** Shows a toast notification at the top of the given overlay pane, then fades it away. */
    public static void toast(Pane host, String message, ToastKind kind) {
        String iconPath = switch (kind) {
            case SUCCESS -> Icons.CHECK;
            case ERROR -> Icons.ERROR;
            default -> Icons.CHAT;
        };
        Region ic = icon(iconPath, 16);
        ic.setStyle(ic.getStyle() + "-fx-background-color: " + switch (kind) {
            case SUCCESS -> "#34d399";
            case ERROR -> "#f87171";
            default -> "#8f81ff";
        } + ";");
        Label text = new Label(message);
        text.setWrapText(true);
        text.setMaxWidth(460);
        HBox box = new HBox(ic, text);
        box.getStyleClass().add("toast");
        if (kind == ToastKind.ERROR) box.getStyleClass().add("error");
        if (kind == ToastKind.SUCCESS) box.getStyleClass().add("success");
        box.setMaxWidth(Region.USE_PREF_SIZE);
        box.setMaxHeight(Region.USE_PREF_SIZE);
        box.setMouseTransparent(true);
        StackPane.setAlignment(box, Pos.TOP_CENTER);
        javafx.geometry.Insets margin = new javafx.geometry.Insets(16, 0, 0, 0);
        StackPane.setMargin(box, margin);
        host.getChildren().add(box);

        fadeSlideIn(box, -12, 220);
        FadeTransition out = new FadeTransition(Duration.millis(400), box);
        out.setToValue(0);
        SequentialTransition seq = new SequentialTransition(new PauseTransition(Duration.millis(3200)), out);
        seq.setOnFinished(e -> host.getChildren().remove(box));
        seq.play();
    }

    public static String humanSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format("%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format("%.1f MB", mb);
        return String.format("%.2f GB", mb / 1024.0);
    }
}
