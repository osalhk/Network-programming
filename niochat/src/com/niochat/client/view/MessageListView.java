package com.niochat.client.view;

// Owner: Member 2, MVC View - room timeline | Lecture topic: Rendering an Observable Model
import com.niochat.client.model.ChatMessage;
import com.niochat.client.model.Room;
import com.niochat.client.view.UiKit.Icons;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.beans.value.ObservableDoubleValue;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

/**
 * Renders one {@link Room}'s messages as chat bubbles, file cards, link previews and system
 * notes. It listens to the room's observable message list, so new messages appear as soon as
 * the model adds them. Consecutive messages from the same sender are grouped under one header.
 */
public class MessageListView {
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s]+", Pattern.CASE_INSENSITIVE);
    private static final long GROUP_WINDOW_MS = 5 * 60_000L;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("EEEE, MMMM d");

    private final Room room;
    private final String me;
    private final ObservableDoubleValue bubbleMaxWidth;
    private final Consumer<String> onOpenUrl;
    private final BiConsumer<String, String> onDownload;
    private final VBox list = new VBox();

    private String lastSender;
    private long lastTs;
    private boolean lastWasChat;
    private LocalDate lastDay;
    private boolean animate;
    private boolean stickToBottom = true;
    /**
     * @param bubbleMaxWidth max width of text bubbles (bound to a fraction of the viewport)
     * @param onOpenUrl      called with a URL when a link is clicked
     * @param onDownload     called with (fileId, fileName) when Download is clicked
     */
    public MessageListView(Room room, String me, ObservableDoubleValue bubbleMaxWidth,
                           Consumer<String> onOpenUrl, BiConsumer<String, String> onDownload) {
        this.room = room;
        this.me = me;
        this.bubbleMaxWidth = bubbleMaxWidth;
        this.onOpenUrl = onOpenUrl;
        this.onDownload = onDownload;

        list.getStyleClass().add("message-list");
        list.getChildren().add(buildIntro());
        for (ChatMessage m : room.getMessages()) render(m);
        room.getMessages().addListener((ListChangeListener<ChatMessage>) c -> {
            while (c.next()) {
                if (c.wasAdded()) c.getAddedSubList().forEach(this::render);
            }
        });
    }

    public VBox getNode() { return list; }
    public Room getRoom() { return room; }

    /** Animate new messages only while this room is on screen. */
    public void setActive(boolean active) { this.animate = active; }

    public boolean isStickToBottom() { return stickToBottom; }
    public void setStickToBottom(boolean value) { this.stickToBottom = value; }
    // ------------------------------------------------------------------ rendering

    private Node buildIntro() {
        StackPane icon = UiKit.iconTile(Icons.HASH, 30, "empty-icon", "icon-accent");
        Label title = new Label("Welcome to #" + room.getName());
        title.getStyleClass().add("empty-title");
        Label sub = new Label("This is the start of the #" + room.getName() + " room. Say hello 👋");
        sub.getStyleClass().add("empty-sub");
        VBox box = new VBox(icon, title, sub);
        box.getStyleClass().add("empty-state");
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private void render(ChatMessage m) {
        switch (m.kind()) {
            case TEXT -> renderText(m);
            case SYSTEM -> renderSystem(m);
            case FILE -> renderFile(m);
            case LINK_PREVIEW -> renderPreview(m);
        }
    }

    private void append(Node node, double topGap, boolean own) {
        if (own) stickToBottom = true; // always follow your own messages
        VBox.setMargin(node, new Insets(topGap, 0, 0, 0));
        list.getChildren().add(node);
        if (animate) UiKit.fadeSlideIn(node, 8, 200);
    }

    private boolean groupsWithPrevious(ChatMessage m) {
        return lastWasChat && m.sender().equals(lastSender) && Math.abs(m.timestamp() - lastTs) < GROUP_WINDOW_MS;
    }

    private void remember(ChatMessage m) {
        lastSender = m.sender();
        lastTs = m.timestamp();
        lastWasChat = true;
    }

    private void renderText(ChatMessage m) {
        LocalDateTime when = toLocal(m.timestamp());
        addDaySeparatorIfNeeded(when.toLocalDate());
        boolean own = m.sender().equals(me);
        boolean grouped = groupsWithPrevious(m);
        append(row(m.sender(), when, bubble(m.text(), own, grouped, when), own, grouped, false), grouped ? 3 : 14, own);
        remember(m);
    }

    private void renderSystem(ChatMessage m) {
        Label pill = new Label(m.text());
        pill.getStyleClass().add("system-pill");
        pill.setWrapText(true);
        HBox row = new HBox(pill);
        row.setAlignment(Pos.CENTER);
        append(row, 10, false);
        lastWasChat = false;
    }

    private void renderFile(ChatMessage m) {
        LocalDateTime when = toLocal(m.timestamp());
        addDaySeparatorIfNeeded(when.toLocalDate());
        boolean own = m.sender().equals(me);

        StackPane icon = UiKit.iconTile(Icons.FILE, 20, "file-icon", "icon-white");
        Label name = new Label(m.fileName());
        name.getStyleClass().add("file-name");
        name.setMaxWidth(240);
        name.setMinWidth(0);
        Label meta = new Label(UiKit.humanSize(m.fileSize()) + "  •  " + (own ? "shared by you" : "shared by " + m.sender()));
        meta.getStyleClass().add("file-meta");
        Button download = new Button("Download");
        download.setGraphic(UiKit.icon(Icons.DOWNLOAD, 14, "icon-accent"));
        download.getStyleClass().add("btn-soft");
        download.setMinWidth(Region.USE_PREF_SIZE);
        download.setOnAction(e -> onDownload.accept(m.fileId(), m.fileName()));
        HBox card = new HBox(icon, new VBox(2, name, meta), UiKit.hgrow(), download);
        card.getStyleClass().add("file-card");
        card.setMinWidth(340);
        card.setPrefWidth(400);

        boolean grouped = groupsWithPrevious(m);
        append(row(m.sender(), when, card, own, grouped, own), grouped ? 4 : 14, own);
        remember(m);
    }

    private void renderPreview(ChatMessage m) {
        Label kicker = new Label("LINK PREVIEW");
        kicker.getStyleClass().add("preview-kicker");
        Label title = new Label(m.title());
        title.getStyleClass().add("preview-title");
        title.setWrapText(true);
        Hyperlink link = new Hyperlink(m.url());
        link.getStyleClass().add("preview-url");
        link.setOnAction(e -> onOpenUrl.accept(m.url()));
        VBox card = new VBox(kicker, title, link);
        card.getStyleClass().add("preview-card");
        card.setMaxWidth(440);

        HBox row = new HBox(card);
        if (lastWasChat && me.equals(lastSender)) {
            row.setAlignment(Pos.TOP_RIGHT);
        } else {
            row.setPadding(new Insets(0, 0, 0, 46)); // line up with bubbles next to avatars
        }
        append(row, 4, false);
    }

    private void addDaySeparatorIfNeeded(LocalDate day) {
        if (day.equals(lastDay)) return;
        lastDay = day;
        LocalDate today = LocalDate.now();
        String text = day.equals(today) ? "Today" : day.equals(today.minusDays(1)) ? "Yesterday" : DAY_FMT.format(day);
        Region l1 = new Region();
        Region l2 = new Region();
        l1.getStyleClass().add("day-line");
        l2.getStyleClass().add("day-line");
        HBox.setHgrow(l1, Priority.ALWAYS);
        HBox.setHgrow(l2, Priority.ALWAYS);
        HBox sep = new HBox(12, l1, new Label(text.toUpperCase()), l2);
        sep.setAlignment(Pos.CENTER);
        sep.getStyleClass().add("day-separator");
        append(sep, 16, false);
        lastWasChat = false;
    }

    private static LocalDateTime toLocal(long epochMs) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault());
    }

    // ------------------------------------------------------------------ building blocks

    /** Wrapped message text with clickable URLs. */
    private TextFlow messageText(String text) {
        TextFlow flow = new TextFlow();
        Matcher m = URL_PATTERN.matcher(text);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) flow.getChildren().add(textNode(text.substring(last, m.start())));
            String url = m.group();
            Hyperlink link = new Hyperlink(url);
            link.getStyleClass().add("msg-link");
            link.setOnAction(e -> onOpenUrl.accept(url));
            flow.getChildren().add(link);
            last = m.end();
        }
        if (last < text.length()) flow.getChildren().add(textNode(text.substring(last)));
        return flow;
    }

    private static Text textNode(String s) {
        Text t = new Text(s);
        t.getStyleClass().add("msg-text");
        return t;
    }

    private VBox bubble(String text, boolean own, boolean grouped, LocalDateTime when) {
        VBox bubble = new VBox(3, messageText(text));
        bubble.getStyleClass().add("bubble");
        if (own) bubble.getStyleClass().add("own");
        if (grouped) bubble.getStyleClass().add("grouped");
        if (own) {
            Label time = new Label(TIME_FMT.format(when));
            time.getStyleClass().add("own-time");
            HBox meta = new HBox(time);
            meta.setAlignment(Pos.CENTER_RIGHT);
            bubble.getChildren().add(meta);
        }
        bubble.maxWidthProperty().bind(bubbleMaxWidth);

        MenuItem copy = new MenuItem("Copy message");
        copy.setOnAction(e -> {
            ClipboardContent cc = new ClipboardContent();
            cc.putString(text);
            Clipboard.getSystemClipboard().setContent(cc);
        });
        ContextMenu menu = new ContextMenu(copy);
        bubble.setOnContextMenuRequested(e -> menu.show(bubble, e.getScreenX(), e.getScreenY()));
        return bubble;
    }

    /** Avatar + name/time header for others; right-aligned without avatar for your own messages. */
    private HBox row(String sender, LocalDateTime when, Node content, boolean own, boolean grouped, boolean timeBelow) {
        if (own) {
            VBox col = new VBox(4, content);
            col.setAlignment(Pos.TOP_RIGHT);
            col.setFillWidth(false);
            if (timeBelow) {
                Label time = new Label(TIME_FMT.format(when));
                time.getStyleClass().add("msg-time");
                col.getChildren().add(time);
            }
            HBox row = new HBox(col);
            row.setAlignment(Pos.TOP_RIGHT);
            return row;
        }
        Node left;
        VBox col = new VBox(4);
        col.setFillWidth(false);
        if (grouped) {
            Region pad = new Region();
            pad.setMinWidth(36);
            pad.setPrefWidth(36);
            left = pad;
        } else {
            left = UiKit.avatar(sender, 36);
            Label name = new Label(sender);
            name.getStyleClass().add("sender-name");
            name.setTextFill(UiKit.nameColor(sender));
            Label time = new Label(TIME_FMT.format(when));
            time.getStyleClass().add("msg-time");
            HBox head = new HBox(8, name, time);
            head.setAlignment(Pos.BASELINE_LEFT);
            col.getChildren().add(head);
        }
        col.getChildren().add(content);
        HBox row = new HBox(10, left, col);
        row.setAlignment(Pos.TOP_LEFT);
        return row;
    }
}
