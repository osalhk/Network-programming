package com.niochat.client.view;

// Owner: Member 2, MVC View - room list row | Lecture topic: Custom ListView Cells
import com.niochat.client.model.Room;
import com.niochat.client.view.UiKit.Icons;
import com.niochat.common.Protocol;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.beans.InvalidationListener;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.HBox;

/** Sidebar row: "# name" plus an unread badge; right-click offers "Leave #room". */
public class RoomCell extends ListCell<Room> {
    private final Supplier<Room> currentRoom;
    private final Consumer<String> onLeave;
    private final InvalidationListener redraw = obs -> draw();
    private Room bound;

    public RoomCell(Supplier<Room> currentRoom, Consumer<String> onLeave) {
        this.currentRoom = currentRoom;
        this.onLeave = onLeave;
    }

    @Override
    protected void updateItem(Room room, boolean empty) {
        super.updateItem(room, empty);
        // Re-draw whenever the room's unread count or joined state changes
        if (bound != null) {
            bound.unreadProperty().removeListener(redraw);
            bound.joinedProperty().removeListener(redraw);
        }
        bound = (empty || room == null) ? null : room;
        if (bound != null) {
            bound.unreadProperty().addListener(redraw);
            bound.joinedProperty().addListener(redraw);
        }
        draw();
    }

    private void draw() {
        setText(null);
        Room room = bound;
        if (room == null) {
            setGraphic(null);
            setContextMenu(null);
            return;
        }
        Label label = new Label(room.getName());
        label.getStyleClass().add("room-name");
        HBox box = new HBox(UiKit.icon(Icons.HASH, 14), label, UiKit.hgrow());
        box.getStyleClass().add("room-item");
        if (room == currentRoom.get()) box.getStyleClass().add("active");
        if (!room.isJoined()) box.getStyleClass().add("not-joined");
        if (room.getUnread() > 0) {
            box.getStyleClass().add("unread");
            Label badge = new Label(room.getUnread() > 99 ? "99+" : String.valueOf(room.getUnread()));
            badge.getStyleClass().add("badge");
            box.getChildren().add(badge);
        }
        setGraphic(box);

        if (!Protocol.DEFAULT_ROOM.equals(room.getName()) && room.isJoined()) {
            MenuItem leave = new MenuItem("Leave #" + room.getName());
            leave.setOnAction(e -> onLeave.accept(room.getName()));
            setContextMenu(new ContextMenu(leave));
        } else {
            setContextMenu(null);
        }
    }
}
