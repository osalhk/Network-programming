package com.niochat.client.view;

// Owner: Member 2, MVC View - vector icon control | Lecture topic: Custom JavaFX Controls Usable from FXML
import javafx.scene.layout.Region;

/**
 * A vector icon drawn as a Region shape, so its colour comes from CSS ({@code -fx-background-color}).
 * Usable from FXML: {@code <Icon name="SEND" size="18" styleClass="icon-white"/>}, where
 * {@code name} is a constant of {@link UiKit.Icons}.
 */
public class Icon extends Region {
    private String name;
    private String path;
    private double size;

    public Icon() {
        getStyleClass().add("icon");
        setSize(16);
    }

    /** Name of a {@link UiKit.Icons} constant, e.g. "SEND". */
    public void setName(String name) {
        try {
            setPath((String) UiKit.Icons.class.getField(name).get(null));
            this.name = name;
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("Unknown icon: " + name, e);
        }
    }

    public String getName() {
        return name;
    }

    /** Raw SVG path data (24x24 view box). */
    public void setPath(String svgPath) {
        this.path = svgPath;
        setStyle("-fx-shape: \"" + svgPath + "\";");
    }

    public String getPath() {
        return path;
    }

    public void setSize(double size) {
        this.size = size;
        setMinSize(size, size);
        setPrefSize(size, size);
        setMaxSize(size, size);
    }

    public double getSize() {
        return size;
    }
}
