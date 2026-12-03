package com.niochat.client.view;

// Owner: Member 2, MVC View - FXML loading | Lecture topic: Declarative UI with FXML
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import javafx.fxml.FXMLLoader;

/** Loads the FXML views that live next to this class (LoginView.fxml, ChatView.fxml, ...). */
public final class Views {
    public static final String LOGIN = "LoginView.fxml";
    public static final String CHAT = "ChatView.fxml";
    public static final String JOIN_ROOM_DIALOG = "JoinRoomDialog.fxml";

    private Views() {}

    /** Loads an FXML file and returns the loader, so callers can get both the root and the controller. */
    public static FXMLLoader load(String fxmlName) {
        URL url = Views.class.getResource(fxmlName);
        if (url == null) throw new IllegalStateException("FXML not found: " + fxmlName);
        FXMLLoader loader = new FXMLLoader(url);
        try {
            loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load " + fxmlName, e);
        }
        return loader;
    }
}
