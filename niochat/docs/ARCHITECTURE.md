# Architecture & Thread Model: NIO Chat

## 1. System Overview

NIO Chat combines 4 decoupled server services managed inside a single JVM via `ServerMain`. The services share in-memory state objects (`TokenStore`, `SessionRegistry`, `FileRegistry`, `UserStore`).

```
+----------------------------------------------------------------------------------------------------+
|                                             CLIENT SIDE                                            |
|                                                                                                    |
|  +--------------------+        +---------------------+        +---------------------------------+  |
|  |   DiscoveryClient  |        |  SecureLoginClient  |        |      JavaFX MVC (FXML views)    |  |
|  |     (UDP 5002)     |        |    (TLS TCP 5001)   |        +----------------+----------------+  |
|  +---------+----------+        +----------+----------+                         |                   |
|            |                              |                   +----------------+----------------+  |
|            |                              |                   |                |                |  |
|            |                              |                   v                v                v  |
|            |                              |           +---------------+ +-------------+ +-------+-+|
|            |                              |           |   ChatClient  | | PresenceLst.| | FileClnt||
|            |                              |           | (TCP NIO 5000)| |  (UDP 5002) | | (TCP5003||
+------------|------------------------------|-----------|-------+-------|-|------+------|-|---+---|-|+
             |                              |                   |                |            |   |
=============|==============================|===================|================|============|===|== (Network)
             |                              |                   |                |            |   |
+------------|------------------------------|-------------------|----------------|------------|---|-|+
|            v                              v                   v                v            v   v  |
|   +------------------+          +--------------------+ +-------------+  +------------+ +--------+-+|
|   | DiscoveryServer  |          | SecureLoginServer  | | ChatServer  |  |Presence Push| |FileServer||
|   |    (UDP 5002)    |          |    (TLS 5001)      | | (NIO 5000)  |  | (UDP Thread)| |(TCP 5003)||
|   +--------+---------+          +---------+----------+ +------+------+  +-----+------+ +----+---+-+|
|            |                              |                   |               |             |   |  |
|            |                              v                   |               |             |   |  |
|            |                       +--------------+           |               |             |   |  |
|            +---------------------->|  TokenStore  |<----------+               |             |   |  |
|            |                       +-------+------+                           |             |   |  |
|            |                               |                                  |             |   |  |
|            v                               v                                  v             |   |  |
|     +--------------+               +--------------+                    +--------------+     |   |  |
|     |  UserStore   |               |SessionRegist.|<-------------------+ FileRegistry |<----+   |  |
|     | (data/users) |               +-------+------+                    +--------------+         |  |
|     +--------------+                       |                                                    |  |
|                                            v                                                    |  |
|                                  +--------------------+                                         |  |
|                                  | LinkPreviewService |<----------------------------------------+  |
|                                  |   (HTTP Worker)    | (thread hand-off via submit())             |
|                                  +--------------------+                                            |
|                                                                                                    |
|                                             SERVER JVM                                             |
+----------------------------------------------------------------------------------------------------+
```

---

## 2. Thread Model & Concurrency

Each service adheres to a specific concurrency pattern taught in standard network programming curricula:

1. **NIO Chat Server (`nio-chat-selector`)**:
   - Runs a single-threaded selector loop (`Selector.select(1000)`).
   - Handles `OP_ACCEPT`, `OP_READ`, and non-blocking `OP_WRITE` queues for all connected clients.
   - **Thread Hand-off**: External threads (file transfers, link previews) never mutate channels or sessions directly. They call `chatServer.submit(Runnable)`, which enqueues to a `ConcurrentLinkedQueue` and calls `selector.wakeup()`. The selector drains the queue on its loop.

2. **Multithreaded File Server (`file-worker-N`)**:
   - Accept loop delegates incoming file socket connections to an `ExecutorService` fixed thread pool of 4 workers.
   - Each worker uses an 8KB streaming buffer to stream upload/download payloads without blocking other clients.

3. **Secure Login Server (`tls-login-acceptor` & cached pool)**:
   - Accepts TLS connections on port 5001. Short-lived tasks verify credentials against `UserStore` and issue tokens via `TokenStore`.

4. **UDP Discovery & Presence (`udp-discovery-listener` & scheduled thread)**:
   - Receives discovery queries and presence heartbeat datagrams.
   - A dedicated scheduler (`Executors.newSingleThreadScheduledExecutor`) runs every 3 seconds to take a thread-safe snapshot of `SessionRegistry` and unicast UDP presence packets to all active subscribers.

5. **Link Preview Service (`link-preview-worker-N`)**:
   - A 2-thread worker pool resolves DNS and fetches HTTP titles for URLs posted in chat.
   - Prevents SSRF attacks by blocking private/loopback IP addresses before opening HTTP connections.

6. **Client JavaFX GUI — MVC (FX Application Thread & Background Threads)**:
   - **Model** (`client.model`): `ChatModel` implements `ChatListener`, owns `ChatClient`, `FileClient` and `PresenceListener`, and exposes observable rooms, messages, online users, transfers and connection state. `AuthModel` wraps UDP discovery and the TLS login.
   - **View** (`client.view`): `LoginView.fxml`, `ChatView.fxml`, `JoinRoomDialog.fxml` and `niochat.css`, plus small renderers (`MessageListView`, `RoomCell`, `MemberCell`, `TransferCard`).
   - **Controller** (`client.controller`): `LoginController`, `ChatController`, `JoinRoomController` handle UI events, call the models and bind views to model properties. `NioChatApp` loads the FXML and switches screens.
   - Network reads run on a dedicated background `tcp-chat-reader` thread.
   - File uploads and downloads run in background threads with progress reporting.
   - All GUI mutations are dispatched to the JavaFX Application Thread using `Platform.runLater`.
