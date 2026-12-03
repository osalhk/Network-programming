package com.niochat.client;

// Owner: Member 2, JavaFX Application (MVC wiring) | Lecture topic: JavaFX Application Lifecycle & MVC Navigation
import com.niochat.client.controller.ChatController;
import com.niochat.client.controller.LoginController;
import com.niochat.client.model.AuthModel;
import com.niochat.client.model.ChatModel;
import com.niochat.client.model.Session;
import com.niochat.client.view.UiKit;
import com.niochat.client.view.Views;
import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * JavaFX entry point and navigator for the MVC client.
 * <ul>
 *   <li><b>Model</b> ({@code client.model}): AuthModel, ChatModel, Room, ChatMessage, ...</li>
 *   <li><b>View</b> ({@code client.view}): LoginView.fxml, ChatView.fxml, JoinRoomDialog.fxml + niochat.css</li>
 *   <li><b>Controller</b> ({@code client.controller}): LoginController, ChatController, JoinRoomController</li>
 * </ul>
 * One window swaps between the login view and the chat view.
 */
public class NioChatApp extends Application {
    private Stage stage;
    private Scene scene;
    private ChatModel chatModel;

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        scene = new Scene(new StackPane(), 1240, 780, Color.web("#0d0f15"));
        scene.getStylesheets().add(UiKit.STYLESHEET);

        stage.setTitle("NIO Chat");
        stage.setMinWidth(1000);
        stage.setMinHeight(660);
        stage.setScene(scene);
        stage.getIcons().add(createAppIcon());
        showLogin();
        stage.show();
    }

    private void showLogin() {
        chatModel = null;
        FXMLLoader loader = Views.load(Views.LOGIN);
        LoginController controller = loader.getController();
        controller.init(new AuthModel(), this::showChat);
        stage.setTitle("NIO Chat — Sign in");
        swapRoot(loader.getRoot());
    }

    private void showChat(Session session) {
        chatModel = new ChatModel(session);
        FXMLLoader loader = Views.load(Views.CHAT);
        ChatController controller = loader.getController();
        swapRoot(loader.getRoot());
        stage.setTitle("NIO Chat — " + session.username() + " @ " + session.host());
        controller.init(chatModel, getHostServices(), this::showLogin);
    }

    private void swapRoot(Parent root) {
        root.setOpacity(0);
        scene.setRoot(root);
        FadeTransition fade = new FadeTransition(Duration.millis(320), root);
        fade.setToValue(1);
        fade.play();
    }

    /** Renders the gradient chat-bubble logo into an image for the window/taskbar icon. */
    private static WritableImage createAppIcon() {
        StackPane logo = UiKit.iconTile(UiKit.Icons.CHAT, 36, "brand-logo", "icon-white");
        logo.setStyle("-fx-min-width: 64; -fx-min-height: 64; -fx-max-width: 64; -fx-max-height: 64; -fx-background-radius: 16;");
        Scene tmp = new Scene(logo, 64, 64, Color.TRANSPARENT);
        tmp.getStylesheets().add(UiKit.STYLESHEET);
        logo.applyCss();
        logo.layout();
        SnapshotParameters params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return logo.snapshot(params, null);
    }

    @Override
    public void stop() {
        if (chatModel != null) chatModel.shutdown();
        // Make sure no lingering non-daemon network thread keeps the JVM alive
        System.exit(0);
    }
}
