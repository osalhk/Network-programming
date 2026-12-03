# Member 2: TCP Client and JavaFX GUI

**Owner**: Member 2  
**Lecture Concept**: TCP Sockets (`java.net.Socket`), Dedicated Reader Threads & the JavaFX Application Thread

---

## 1. Lecture Concept Summary (5 Simple Sentences)
1. TCP is a connection-oriented, reliable transport protocol that guarantees ordered and error-free byte stream delivery.
2. The client establishes a TCP connection to the server using `new Socket(host, port)`.
3. Because network socket read operations are blocking, reading from a socket on the GUI thread would freeze the entire application.
4. A dedicated background thread must continuously read incoming socket lines and forward events to a listener.
5. All graphical updates in JavaFX must execute on the JavaFX Application Thread using `Platform.runLater()`.

---

## 2. Key Classes & Code Blocks to Show

**Classes Owned**:
- `com.niochat.client.ChatClient`
- `com.niochat.client.ChatListener`
- `com.niochat.client.NioChatApp` (loads FXML, switches screens)
- MVC **model** `com.niochat.client.model`: `ChatModel` (implements `ChatListener`), `AuthModel`, `Room`, `ChatMessage`, `FileTransfer`, `Session`, `ConnectionState`, `AccountRules`
- MVC **view** `com.niochat.client.view`: `LoginView.fxml`, `ChatView.fxml`, `JoinRoomDialog.fxml`, `niochat.css`, `MessageListView`, `RoomCell`, `MemberCell`, `TransferCard`, `Icon`, `UiKit`
- MVC **controller** `com.niochat.client.controller`: `LoginController`, `ChatController`, `JoinRoomController`
- `com.niochat.client.ClientMain`

### Key Line 1: TCP Socket Creation & Reader Thread Initiation
```java
socket = new Socket(host, port);
reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

readerThread = new Thread(this::readLoop, "tcp-chat-reader");
readerThread.setDaemon(true);
readerThread.start();
```

### Key Line 2: Dedicated Blocking Read Loop
```java
private void readLoop() {
    try {
        String line;
        while (running && (line = reader.readLine()) != null) {
            handleServerLine(line);
        }
    } catch (IOException e) {
        // Handle disconnect...
    }
}
```

### Key Line 3: FX-Thread-Safe GUI Updates
```java
@Override
public void onMessageReceived(String room, String sender, long timestamp, String text) {
    // Called on the tcp-chat-reader thread -> hop onto the JavaFX Application Thread
    Platform.runLater(() -> addToRoom(ChatMessage.text(room, sender, timestamp, text), true));
}
```

### Key Line 4: Automatic Reconnect Logic
```java
public void triggerAutoReconnect() {
    for (int attempt = 1; attempt <= 3; attempt++) {
        Thread.sleep(2000);
        connect(); // Re-establish TCP socket and re-send AUTH token
    }
}
```

### Key Line 5: Synchronized Outgoing Socket Writes
```java
public synchronized void sendLine(String line) {
    writer.write(line);
    writer.newLine();
    writer.flush();
}
```

---

## 3. 2-Minute Demo Script (Word-for-Word)

- **[0:00 - 0:30]**: *"Hello, I am Member 2. I implemented the TCP Client and the JavaFX GUI. In `ChatClient.java`, we connect using `java.net.Socket`. I want to emphasize the standard TCP connection lifecycle: socket instantiation, connection handshake, streaming I/O, and graceful closure."*
- **[0:30 - 1:00]**: *"To prevent the user interface from freezing during network delays, our client launches a dedicated background thread named `tcp-chat-reader`. It blocks on `BufferedReader.readLine()` until server packets arrive. When a message is parsed, it triggers our `ChatListener` interface."*
- **[1:00 - 1:30]**: *"In `ChatModel.java`, you can see that every network callback is wrapped in `Platform.runLater()` before it changes the observable model that the FXML views are bound to. This ensures that background network events are dispatched safely onto the JavaFX Application Thread."*
- **[1:30 - 2:00]**: *"Finally, let us demonstrate fault tolerance. I will now stop the server. Notice how the client immediately catches the broken connection, updates the status bar in red, and automatically attempts reconnection 3 times with a 2-second backoff."*

---

## 4. 8 Likely Viva Questions & Concise Answers

1. **Q: Why must socket reading happen in a separate thread from the JavaFX UI?**  
   *A*: JavaFX renders and handles input on a single thread called the JavaFX Application Thread. If `readLine()` blocks waiting for network packets on that thread, the GUI cannot repaint or respond to user clicks, resulting in a frozen application.

2. **Q: Why is `sendLine()` synchronized?**  
   *A*: Multiple user interactions or background tasks could attempt to write to the socket simultaneously. Synchronizing ensures message lines do not interleave or corrupt the stream.

3. **Q: What does `socket.setSoTimeout(30000)` do?**  
   *A*: It sets a read timeout of 30 seconds on the socket. If no data is received within that duration, a `SocketTimeoutException` is thrown, preventing indefinite thread hanging.

4. **Q: How does `ChatClient` detect that the server closed the connection?**  
   *A*: When the server closes its end of the TCP connection, `BufferedReader.readLine()` returns `null` (EOF).

5. **Q: What is the purpose of `writer.flush()`?**  
   *A*: `BufferedWriter` stores characters in an internal buffer. Calling `flush()` forces the buffered bytes to be written immediately to the network channel.

6. **Q: Why use `java.net.Socket` instead of NIO for the client?**  
   *A*: A single client only handles one connection. Standard blocking sockets with a background reader thread provide a simple, robust, and clean design without the complexity of a client-side selector.

7. **Q: How does auto-reconnect preserve user session?**  
   *A*: Upon reconnecting, `ChatClient` immediately re-sends `AUTH|<savedToken>` so the server re-authenticates the user seamlessly without prompting for their password again.

8. **Q: What is a daemon thread in Java?**  
   *A*: A thread marked with `setDaemon(true)` does not prevent the JVM from exiting when all user GUI threads terminate.

---

## 5. Report Contribution Paragraph (150 Words)
The client application was implemented using standard stream-based TCP sockets (`java.net.Socket`) integrated with a multi-room JavaFX graphical user interface. The communication layer decouples network I/O from interface rendering through a dedicated `tcp-chat-reader` background daemon thread that continuously listens for newline-delimited protocol frames. Inbound protocol events are processed via the observer pattern through a `ChatListener` contract, dispatching UI updates to the JavaFX Application Thread using `Platform.runLater` to maintain thread safety. Outbound socket operations are synchronized to eliminate race conditions across interactive and programmatic calls. The client includes automated fault-recovery routines that detect dropped socket connections and initiate triple-retry reconnect attempts with fixed exponential backoffs, restoring the user's authenticated session state using cached security tokens without requiring re-authentication.
