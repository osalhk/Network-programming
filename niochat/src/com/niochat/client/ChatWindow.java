package com.niochat.client;

// Owner: Member 2, Swing Main Chat Window | Lecture topic: GUI Event Dispatch Thread (EDT) & Swing Components
import com.niochat.common.Config;
import com.niochat.common.Protocol;
import com.niochat.file.FileClient;
import com.niochat.udp.PresenceListener;
import com.niochat.udp.ServerInfo;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

public class ChatWindow extends JFrame implements ChatListener {
    private final String host;
    private final ServerInfo serverInfo;
    private final String username;
    private final String token;

    private ChatClient chatClient;
    private FileClient fileClient;
    private PresenceListener presenceListener;

    private String currentRoom = Protocol.DEFAULT_ROOM;

    // GUI Components
    private final DefaultListModel<String> roomListModel = new DefaultListModel<>();
    private final JList<String> roomList = new JList<>(roomListModel);

    private final DefaultListModel<String> userListModel = new DefaultListModel<>();
    private final JList<String> userList = new JList<>(userListModel);

    private final JTextPane chatPane = new JTextPane();
    private final JTextField messageField = new JTextField();
    private final JButton sendBtn = new JButton("Send");
    private final JButton sendFileBtn = new JButton("Send File");
    private final JButton reconnectBtn = new JButton("Reconnect");
    private final JProgressBar transferBar = new JProgressBar(0, 100);
    private final JLabel statusLabel = new JLabel("Connecting...");

    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss");

    public ChatWindow(String host, ServerInfo serverInfo, String username, String token) {
        super("NIO Chat - " + username + " (" + host + ")");
        this.host = host;
        this.serverInfo = serverInfo;
        this.username = username;
        this.token = token;

        int filePort = (serverInfo != null) ? serverInfo.getFilePort() : Config.getInt("file.port", 5003);
        this.fileClient = new FileClient(host, filePort);

        setupUI();
        initNetworking();
    }

    private void setupUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(950, 650);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // Top Status Bar
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD));
        topPanel.add(statusLabel, BorderLayout.WEST);

        JPanel topControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        transferBar.setPreferredSize(new Dimension(140, 18));
        transferBar.setStringPainted(true);
        transferBar.setVisible(false);
        topControls.add(transferBar);
        topControls.add(reconnectBtn);
        reconnectBtn.addActionListener(e -> {
            try {
                chatClient.connect();
            } catch (Exception ex) {
                appendChatMessage("System", "Reconnect failed: " + ex.getMessage(), Color.RED);
            }
        });
        topPanel.add(topControls, BorderLayout.EAST);
        add(topPanel, BorderLayout.NORTH);

        // Left Panel: Rooms
        JPanel leftPanel = new JPanel(new BorderLayout());
        leftPanel.setPreferredSize(new Dimension(180, 0));
        leftPanel.setBorder(BorderFactory.createTitledBorder("Rooms"));
        roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roomListModel.addElement(Protocol.DEFAULT_ROOM);
        roomList.setSelectedValue(Protocol.DEFAULT_ROOM, true);
        roomList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                String selected = roomList.getSelectedValue();
                if (selected != null && !selected.equals(currentRoom)) {
                    currentRoom = selected;
                    appendChatMessage("System", "Switched view to room #" + currentRoom, Color.GRAY);
                }
            }
        });
        leftPanel.add(new JScrollPane(roomList), BorderLayout.CENTER);

        JButton addRoomBtn = new JButton("+ Join / Create");
        addRoomBtn.addActionListener(e -> {
            String newRoom = JOptionPane.showInputDialog(this, "Enter room name (letters/numbers):", "Join Room", JOptionPane.PLAIN_MESSAGE);
            if (newRoom != null && !newRoom.trim().isEmpty()) {
                newRoom = newRoom.trim();
                chatClient.joinRoom(newRoom);
                if (!roomListModel.contains(newRoom)) {
                    roomListModel.addElement(newRoom);
                }
                roomList.setSelectedValue(newRoom, true);
                currentRoom = newRoom;
            }
        });
        leftPanel.add(addRoomBtn, BorderLayout.SOUTH);

        // Right Panel: Online Presence (UDP)
        JPanel rightPanel = new JPanel(new BorderLayout());
        rightPanel.setPreferredSize(new Dimension(200, 0));
        rightPanel.setBorder(BorderFactory.createTitledBorder("Online (UDP Presence)"));
        rightPanel.add(new JScrollPane(userList), BorderLayout.CENTER);

        // Center Panel: Chat text area
        chatPane.setEditable(false);
        chatPane.setFont(new Font("SansSerif", Font.PLAIN, 13));
        JScrollPane chatScrollPane = new JScrollPane(chatPane);

        JSplitPane splitLeftCenter = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, chatScrollPane);
        splitLeftCenter.setDividerLocation(180);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, splitLeftCenter, rightPanel);
        mainSplit.setDividerLocation(720);
        add(mainSplit, BorderLayout.CENTER);

        // Bottom: Input bar
        JPanel bottomPanel = new JPanel(new BorderLayout(5, 5));
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        bottomPanel.add(messageField, BorderLayout.CENTER);

        JPanel actionBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        actionBtns.add(sendFileBtn);
        actionBtns.add(sendBtn);
        bottomPanel.add(actionBtns, BorderLayout.EAST);

        add(bottomPanel, BorderLayout.SOUTH);

        // Action Listeners
        sendBtn.addActionListener(e -> sendMessage());
        messageField.addActionListener(e -> sendMessage());
        sendFileBtn.addActionListener(e -> sendFileAction());
    }

    private void initNetworking() {
        int chatPort = (serverInfo != null) ? serverInfo.getChatPort() : Config.getInt("chat.port", 5000);
        chatClient = new ChatClient(host, chatPort, token, this);

        try {
            chatClient.connect();
        } catch (Exception e) {
            statusLabel.setText("Failed to connect to Chat Server: " + e.getMessage());
            statusLabel.setForeground(Color.RED);
        }

        // Start UDP Presence Listener (Member 3)
        int udpPort = (serverInfo != null) ? serverInfo.getUdpPort() : Config.getInt("udp.port", 5002);
        presenceListener = new PresenceListener(host, udpPort, username, token, (users) -> {
            SwingUtilities.invokeLater(() -> {
                userListModel.clear();
                for (String u : users) {
                    userListModel.addElement(u);
                }
            });
        });
        presenceListener.start();
    }

    private void sendMessage() {
        String text = messageField.getText().trim();
        if (!text.isEmpty()) {
            chatClient.sendMessage(currentRoom, text);
            messageField.setText("");
        }
    }

    private void sendFileAction() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            transferBar.setVisible(true);
            transferBar.setValue(0);
            transferBar.setString("Uploading " + file.getName() + "...");

            new Thread(() -> {
                try {
                    fileClient.upload(file, currentRoom, token, (percent) -> {
                        SwingUtilities.invokeLater(() -> transferBar.setValue(percent));
                    });
                    SwingUtilities.invokeLater(() -> {
                        transferBar.setVisible(false);
                        appendChatMessage("System", "Upload finished: " + file.getName(), Color.BLUE);
                    });
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> {
                        transferBar.setVisible(false);
                        JOptionPane.showMessageDialog(this, "Upload error: " + ex.getMessage(), "File Upload Error", JOptionPane.ERROR_MESSAGE);
                    });
                }
            }, "file-upload-thread").start();
        }
    }

    public void downloadFileAction(String fileId, String fileName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(fileName));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File target = chooser.getSelectedFile();
            transferBar.setVisible(true);
            transferBar.setValue(0);
            transferBar.setString("Downloading " + fileName + "...");

            new Thread(() -> {
                try {
                    fileClient.download(fileId, target, token, (percent) -> {
                        SwingUtilities.invokeLater(() -> transferBar.setValue(percent));
                    });
                    SwingUtilities.invokeLater(() -> {
                        transferBar.setVisible(false);
                        JOptionPane.showMessageDialog(this, "Downloaded file saved to: " + target.getAbsolutePath(), "Success", JOptionPane.INFORMATION_MESSAGE);
                    });
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> {
                        transferBar.setVisible(false);
                        JOptionPane.showMessageDialog(this, "Download error: " + ex.getMessage(), "Download Error", JOptionPane.ERROR_MESSAGE);
                    });
                }
            }, "file-download-thread").start();
        }
    }

    private void appendChatMessage(String sender, String message, Color color) {
        SwingUtilities.invokeLater(() -> {
            try {
                StyledDocument doc = chatPane.getStyledDocument();
                Style style = chatPane.addStyle("ChatStyle", null);
                StyleConstants.setForeground(style, color);

                String time = timeFormat.format(new Date());
                doc.insertString(doc.getLength(), String.format("[%s] %s: %s\n", time, sender, message), style);
                chatPane.setCaretPosition(doc.getLength());
            } catch (Exception ignored) {}
        });
    }

    // --- ChatListener Callbacks ---
    @Override
    public void onAuthenticated(String username) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText("Connected as " + username + " to " + host);
            statusLabel.setForeground(new Color(0, 128, 0));
            chatClient.requestRooms();
        });
    }

    @Override
    public void onMessageReceived(String room, String sender, long timestamp, String text) {
        Color color = sender.equals(username) ? new Color(0, 102, 204) : Color.BLACK;
        appendChatMessage("[" + room + "] " + sender, text, color);
    }

    @Override
    public void onSystemMessage(String room, String text) {
        appendChatMessage("[" + room + "] SYS", text, new Color(110, 110, 110));
    }

    @Override
    public void onRoomListReceived(String[] rooms) {
        SwingUtilities.invokeLater(() -> {
            for (String r : rooms) {
                if (!r.trim().isEmpty() && !roomListModel.contains(r)) {
                    roomListModel.addElement(r);
                }
            }
        });
    }

    @Override
    public void onFileAnnounced(String room, String fileId, String sender, long sizeBytes, String fileName) {
        SwingUtilities.invokeLater(() -> {
            try {
                StyledDocument doc = chatPane.getStyledDocument();
                Style style = chatPane.addStyle("FileStyle", null);
                StyleConstants.setForeground(style, new Color(180, 50, 0));
                StyleConstants.setBold(style, true);

                String time = timeFormat.format(new Date());
                int start = doc.getLength();
                String text = String.format("[%s] [%s] %s shared file: %s (%.1f KB) [Click to Download]\n",
                        time, room, sender, fileName, sizeBytes / 1024.0);
                doc.insertString(start, text, style);

                // Make file announcement clickable
                chatPane.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        int pos = chatPane.viewToModel2D(e.getPoint());
                        if (pos >= start && pos <= start + text.length()) {
                            chatPane.removeMouseListener(this);
                            downloadFileAction(fileId, fileName);
                        }
                    }
                });
            } catch (Exception ignored) {}
        });
    }

    @Override
    public void onLinkPreviewReceived(String room, String url, String title) {
        SwingUtilities.invokeLater(() -> {
            try {
                StyledDocument doc = chatPane.getStyledDocument();
                Style style = chatPane.addStyle("PreviewStyle", null);
                StyleConstants.setForeground(style, new Color(40, 140, 40));
                StyleConstants.setItalic(style, true);

                doc.insertString(doc.getLength(), String.format("    ↳ Preview: %s (%s)\n", title, url), style);
                chatPane.setCaretPosition(doc.getLength());
            } catch (Exception ignored) {}
        });
    }

    @Override
    public void onErrorReceived(String errorMessage) {
        appendChatMessage("Server Error", errorMessage, Color.RED);
    }

    @Override
    public void onDisconnected(String reason) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText("Disconnected: " + reason);
            statusLabel.setForeground(Color.RED);
        });
    }
}
