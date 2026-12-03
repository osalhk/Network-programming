package com.niochat.client.model;

// Owner: Member 2, MVC Model - chat room | Lecture topic: Observable State for Event-Driven UIs
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** A room and its message history. Views observe these properties; only ChatModel changes them. */
public class Room {
    private final String name;
    private final ObservableList<ChatMessage> messages = FXCollections.observableArrayList();
    private final BooleanProperty joined = new SimpleBooleanProperty(false);
    private final IntegerProperty unread = new SimpleIntegerProperty(0);

    public Room(String name) {
        this.name = name;
    }

    public String getName() { return name; }

    public ObservableList<ChatMessage> getMessages() { return messages; }

    public BooleanProperty joinedProperty() { return joined; }
    public boolean isJoined() { return joined.get(); }
    void setJoined(boolean value) { joined.set(value); }

    public IntegerProperty unreadProperty() { return unread; }
    public int getUnread() { return unread.get(); }
    void setUnread(int value) { unread.set(value); }

    @Override
    public String toString() {
        return name;
    }
}
