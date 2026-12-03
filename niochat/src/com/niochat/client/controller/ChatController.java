package com.niochat.client.controller;

// Owner: Member 2, MVC Controller - chat screen | Lecture topic: Observer Pattern between Network Model and GUI
import com.niochat.client.model.ChatModel;
import com.niochat.client.model.ConnectionState;
import com.niochat.client.model.FileTransfer;
import com.niochat.client.model.Room;
import com.niochat.client.view.MemberCell;
import com.niochat.client.view.MessageListView;
import com.niochat.client.view.RoomCell;
import com.niochat.client.view.TransferCard;
import com.niochat.client.view.UiKit;
import com.niochat.client.view.UiKit.ToastKind;
import com.niochat.client.view.Views;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;

/**
 * Controller for {@code ChatView.fxml}. Binds the view to {@link ChatModel} (rooms, messages,
 * presence, transfers, connection state) and turns user actions into model calls.
 */
public class ChatController {

    // ---- injected from ChatView.fxml
    @FXML private Label serverLabel;
    @FXML private ListView<Room> roomList;
    @FXML private StackPane selfAvatarHolder;
    @FXML private Label selfName;
    @FXML private Label selfStatus;
    @FXML private Label headerTitle;
    @FXML private Label headerSub;
    @FXML private HBox transfersBox;
    @FXML private HBox banner;
    @FXML private Label bannerText;
    @FXML private StackPane centerStack;
    @FXML private ScrollPane messageScroll;
    @FXML private StackPane dropOverlay;
    @FXML private Label dropSub;
    @FXML private TextField input;
    @FXML private Button sendBtn;
    @FXML private VBox membersPanel;
    @FXML private Label onlineHeader;
    @FXML private ListView<String> memberList;

    private ChatModel model;
    private HostServices hostServices;
    private Runnable onSignOut;

    /** One rendered timeline per room, created the first time the room is shown. */
    private final Map<Room, MessageListView> timelines = new HashMap<>();
    private MessageListView activeTimeline;
    private final Circle selfDot = new Circle(6);

    @FXML
    private void initialize() {
        sendBtn.disableProperty().bind(Bindings.createBooleanBinding(() -> input.getText().isBlank(), input.textProperty()));
        input.setTextFormatter(new javafx.scene.control.TextFormatter<String>(
                c -> c.getControlNewText().length() <= 4000 ? c : null));
        dropSub.textProperty().bind(Bindings.concat("Files are sent to #", headerTitle.textProperty()));

        // Track whether the user is reading the latest messages, for auto-scrolling. Only real user
        // scrolling (wheel, scrollbar drag, keys) counts: the scroll pane also moves vvalue on its own
        // while content grows, and reacting to that would wrongly switch auto-scroll off.
        Runnable updateStick = () -> Platform.runLater(() -> {
            if (activeTimeline != null) activeTimeline.setStickToBottom(isAtBottom());
        });
        messageScroll.addEventFilter(javafx.scene.input.ScrollEvent.SCROLL, e -> updateStick.run());
        messageScroll.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_DRAGGED, e -> updateStick.run());
        messageScroll.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_RELEASED, e -> updateStick.run());
        messageScroll.addEventFilter(javafx.scene.input.KeyEvent.KEY_RELEASED, e -> updateStick.run());
        memberList.setPlaceholder(muted("Waiting for presence…"));
    }

    /** Supplies the model and services, binds the view to it, then starts networking. */
    public void init(ChatModel model, HostServices hostServices, Runnable onSignOut) {
        this.model = model;
        this.hostServices = hostServices;
        this.onSignOut = onSignOut;
        String me = model.getUsername();
        var session = model.getSession();

        serverLabel.setText(session.serverInfo() != null
                ? session.serverInfo().getServerName() + " • " + session.host() : session.host());
        selfName.setText(me);
        selfAvatarHolder.getChildren().setAll(UiKit.avatarWithStatus(me, 36, selfDot));

        // Rooms
        roomList.setItems(model.getRooms());
        roomList.setCellFactory(lv -> new RoomCell(model::getCurrentRoom, model::leaveRoom));
        roomList.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            if (sel != null && sel != model.getCurrentRoom()) model.selectRoom(sel.getName());
        });
        model.currentRoomProperty().addListener((obs, old, room) -> showRoom(room));

        // Members (UDP presence)
        memberList.setItems(model.getOnlineUsers());
        memberList.setCellFactory(lv -> new MemberCell(me));
        model.getOnlineUsers().addListener((ListChangeListener<String>) c -> updateHeaderSub());

        // File transfers -> progress cards
        model.getTransfers().addListener((ListChangeListener<FileTransfer>) c -> {
            while (c.next()) {
                for (FileTransfer t : c.getAddedSubList()) {
                    TransferCard card = new TransferCard(t);
                    transfersBox.getChildren().add(card);
                    UiKit.fadeSlideIn(card, -6, 180);
                }
                for (FileTransfer t : c.getRemoved()) {
                    transfersBox.getChildren().removeIf(n -> n instanceof TransferCard tc && tc.getTransfer() == t);
                }
            }
        });

        // Connection state -> banner, status dot, header
        bannerText.textProperty().bind(model.statusMessageProperty());
        model.connectionStateProperty().addListener((obs, old, state) -> applyConnectionState(state));
        applyConnectionState(model.connectionStateProperty().get());

        // Notices -> toasts
        model.setOnNotice((msg, level) -> UiKit.toast(centerStack, msg, switch (level) {
            case SUCCESS -> ToastKind.SUCCESS;
            case ERROR -> ToastKind.ERROR;
            default -> ToastKind.INFO;
        }));

        showRoom(model.getCurrentRoom());
        model.start();
    }

    // =====================================================================
    // Model -> view
    // =====================================================================

    private void showRoom(Room room) {
        if (room == null) return;
        if (activeTimeline != null) activeTimeline.setActive(false);
        MessageListView timeline = timelines.computeIfAbsent(room, this::createTimeline);
        timeline.setActive(true);
        timeline.setStickToBottom(true);
        activeTimeline = timeline;
        timelines.keySet().retainAll(model.getRooms()); // drop timelines of rooms we left

        messageScroll.setContent(timeline.getNode());
        headerTitle.setText(room.getName());
        input.setPromptText("Message #" + room.getName());
        updateHeaderSub();
        if (roomList.getSelectionModel().getSelectedItem() != room) {
            roomList.getSelectionModel().select(room);
        }
        roomList.refresh();
        UiKit.fadeSlideIn(timeline.getNode(), 6, 180);
        Platform.runLater(() -> {
            messageScroll.setVvalue(messageScroll.getVmax());
            input.requestFocus();
        });
    }

    private MessageListView createTimeline(Room room) {
        MessageListView view = new MessageListView(room, model.getUsername(),
                messageScroll.widthProperty().multiply(0.62),
                this::openUrl,
                this::downloadFile);
        // Keep the newest message in view while the user is at the bottom
        view.getNode().heightProperty().addListener((o, a, b) -> {
            if (view == activeTimeline && view.isStickToBottom()) {
                messageScroll.setVvalue(messageScroll.getVmax());
                // The scroll pane may re-layout after this pass; pin to the bottom once more afterwards
                Platform.runLater(() -> {
                    if (view == activeTimeline && view.isStickToBottom()) messageScroll.setVvalue(messageScroll.getVmax());
                });
            }
        });
        return view;
    }

    private void applyConnectionState(ConnectionState state) {
        boolean online = state == ConnectionState.ONLINE;
        boolean problem = state == ConnectionState.RECONNECTING || state == ConnectionState.OFFLINE;
        banner.setVisible(problem);
        banner.setManaged(problem);
        selfDot.getStyleClass().removeAll("warn", "bad");
        switch (state) {
            case ONLINE -> selfStatus.setText("Online");
            case CONNECTING -> {
                selfStatus.setText("Connecting…");
                selfDot.getStyleClass().add("warn");
            }
            case RECONNECTING -> {
                selfStatus.setText("Reconnecting…");
                selfDot.getStyleClass().add("warn");
            }
            case OFFLINE -> {
                selfStatus.setText("Offline");
                selfDot.getStyleClass().add("bad");
            }
        }
        if (online) roomList.refresh();
        updateHeaderSub();
    }

    private void updateHeaderSub() {
        int count = model.getOnlineUsers().size();
        onlineHeader.setText("ONLINE — " + count);
        boolean online = model.connectionStateProperty().get() == ConnectionState.ONLINE;
        headerSub.setText((online ? "Connected to " + model.getSession().host() : "Offline") + "  •  " + count + " online");
    }

    private boolean isAtBottom() {
        Node content = messageScroll.getContent();
        if (content == null) return true;
        double contentH = content.getBoundsInLocal().getHeight();
        double viewH = messageScroll.getViewportBounds().getHeight();
        return contentH <= viewH + 2 || messageScroll.getVvalue() >= messageScroll.getVmax() - 0.01;
    }

    private static Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        return l;
    }

    // =====================================================================
    // View -> model (handlers wired in FXML)
    // =====================================================================

    @FXML
    private void onSend() {
        if (model.sendMessage(input.getText())) {
            input.clear();
        }
    }

    @FXML
    private void onAttach() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Share a file in #" + model.getCurrentRoom().getName());
        File file = chooser.showOpenDialog(centerStack.getScene().getWindow());
        if (file != null) model.upload(file);
    }

    @FXML
    private void onAddRoom() {
        FXMLLoader loader = Views.load(Views.JOIN_ROOM_DIALOG);
        JoinRoomController dialogController = loader.getController();
        Dialog<String> dialog = new Dialog<>();
        dialog.setDialogPane(dialogController.getPane());
        dialog.initOwner(centerStack.getScene().getWindow());
        dialog.setTitle("Join a room");
        dialog.setResultConverter(dialogController::resultFor);
        dialog.showAndWait().ifPresent(model::joinRoom);
    }

    @FXML
    private void onSignOut() {
        model.shutdown();
        onSignOut.run();
    }

    @FXML
    private void onReconnect() {
        model.connect();
    }

    @FXML
    private void onToggleMembers() {
        boolean show = !membersPanel.isVisible();
        membersPanel.setVisible(show);
        membersPanel.setManaged(show);
    }

    @FXML
    private void onDragOver(DragEvent e) {
        if (e.getDragboard().hasFiles()) {
            e.acceptTransferModes(TransferMode.COPY);
            dropOverlay.setVisible(true);
        }
        e.consume();
    }

    @FXML
    private void onDragExited(DragEvent e) {
        dropOverlay.setVisible(false);
    }

    @FXML
    private void onDragDropped(DragEvent e) {
        Dragboard db = e.getDragboard();
        boolean ok = false;
        if (db.hasFiles()) {
            for (File f : db.getFiles()) {
                if (f.isFile()) model.upload(f);
            }
            ok = true;
        }
        dropOverlay.setVisible(false);
        e.setDropCompleted(ok);
        e.consume();
    }

    private void openUrl(String url) {
        try {
            hostServices.showDocument(url);
        } catch (Exception ex) {
            UiKit.toast(centerStack, "Couldn't open link: " + url, ToastKind.ERROR);
        }
    }

    private void downloadFile(String fileId, String fileName) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save " + fileName);
        chooser.setInitialFileName(fileName);
        File target = chooser.showSaveDialog(centerStack.getScene().getWindow());
        if (target != null) model.download(fileId, fileName, target);
    }
}
