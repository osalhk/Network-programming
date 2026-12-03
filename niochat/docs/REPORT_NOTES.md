# Report Notes & Project Documentation Skeleton

This document serves as a complete foundation for writing the final PDF report for Assignment 02.

---

## 1. Executive Summary & Objectives
- **Project Title**: NIO Chat - Scalable Multi-Room LAN Chat & File Sharing System
- **Module**: Network Programming (`java.net`)
- **Key Objectives**:
  - Implement a real-time multi-client chat system leveraging Java NIO non-blocking selectors (`java.nio.channels`).
  - Demonstrate transport layer diversity: reliable stream-based TCP for messaging/files and connectionless UDP for LAN discovery and presence.
  - Implement industrial transport security utilizing Transport Layer Security (TLS 1.3/1.2) via JSSE and cryptographic password hashing (PBKDF2).
  - Clean separation of concerns ensuring each of the 5 group members designs and explains an isolated networking concept.

---

## 2. System Architecture & Topology
*(Embed the Architecture Diagram from `docs/ARCHITECTURE.md`)*
- Describe the 4 server-side services running in a single JVM (`ServerMain`):
  1. **NIO Chat Server** (Port 5000, TCP Non-blocking)
  2. **Secure Login Server** (Port 5001, TCP TLS 1.3/1.2)
  3. **UDP Discovery & Presence Server** (Port 5002, UDP Datagram)
  4. **Multithreaded File Server** (Port 5003, TCP Thread Pool)

---

## 3. Section per Member

### 3.1 Member 1: Java NIO Chat Server
- **Theoretical Concept**: Non-blocking I/O multiplexing vs thread-per-connection blocking architectures.
- **Implementation**:
  - `ServerSocketChannel` and `SocketChannel` configured in non-blocking mode (`configureBlocking(false)`).
  - Single selector event loop registering `OP_ACCEPT`, `OP_READ`, and dynamic `OP_WRITE` interest.
  - Inbound byte buffer framing and compaction handling split frames.
  - Thread hand-off queue via `chatServer.submit()` and `selector.wakeup()`.
- **Testing & Verification**:
  - Execution of `LoadTestClient` simulating 50 concurrent connections verified through single-thread log traces.
- **Screenshots to Include**:
  - Screenshot of `ServerMain` startup banner.
  - Screenshot of `LoadTestClient` output showing 50 authenticated clients on thread `[nio-chat-selector]`.

### 3.2 Member 2: TCP Client & JavaFX Graphical User Interface
- **Theoretical Concept**: Stream-oriented TCP socket communication (`java.net.Socket`), event listeners, and GUI thread safety.
- **Implementation**:
  - Client socket lifecycle management with buffered streams.
  - Background `tcp-chat-reader` thread listening for protocol messages.
  - UI updates synchronized with the JavaFX Application Thread via `Platform.runLater`.
  - Fault tolerance via 3-retry auto-reconnect backoff mechanism.
- **Testing & Verification**:
  - Real-time chat verified between multiple GUI instances.
  - Server shutdown test showing graceful disconnection and automatic retry behavior.
- **Screenshots to Include**:
  - Screenshot of the login screen (`LoginView.fxml`) with UDP auto-discovery.
  - Screenshot of the chat screen (`ChatView.fxml`) multi-room interface with chat bubbles and system messages.

### 3.3 Member 3: UDP Discovery & Presence, Addressing & URLs
- **Theoretical Concept**: Connectionless UDP transport (`DatagramSocket`, `DatagramPacket`), broadcast addressing, DNS resolution, and SSRF prevention.
- **Implementation**:
  - UDP broadcast probe to `255.255.255.255:5002` for server discovery.
  - Periodic heartbeat mechanism (`PRESENCE_SUB`) and scheduled server presence distribution (every 3s).
  - Stale subscriber eviction after 15-second inactivity timeout.
  - Web title scraper using `HttpURLConnection` protected by `InetAddress` private IP filtering.
- **Testing & Verification**:
  - Zero-configuration discovery verified on localhost and LAN.
  - URL link preview verified with HTML `<title>` parsing.
- **Screenshots to Include**:
  - Screenshot of client discovering server automatically.
  - Screenshot of URL link preview appearing in chat stream.

### 3.4 Member 4: Multithreaded File Server
- **Theoretical Concept**: Server multithreading, worker thread pools (`ExecutorService`, `ThreadFactory`), and streaming binary I/O.
- **Implementation**:
  - Dedicated `ServerSocket` accepting file transfers on port 5003.
  - Fixed thread pool of 4 workers with named threads (`file-worker-N`).
  - 8KB buffer streaming without storing full files in RAM.
  - Security validation: 50MB size limit, token validation, and directory traversal sanitization.
- **Testing & Verification**:
  - Simultaneous file upload from two clients showing parallel execution across `file-worker-1` and `file-worker-2`.
  - Byte-by-byte file hash verification on download.
- **Screenshots to Include**:
  - Screenshot of server log showing concurrent `file-worker` execution.
  - Screenshot of file download link and file transfer progress bar.

### 3.5 Member 5: Secure Login & Password Cryptography
- **Theoretical Concept**: Transport Layer Security (TLS/JSSE), public-key cryptography, PKCS12 keystores, and salted password hashing.
- **Implementation**:
  - `SSLServerSocket` configured with TLS 1.3 and TLS 1.2.
  - RSA 2048-bit self-signed certificate generation via `keytool`.
  - `UserStore` implementing `PBKDF2WithHmacSHA256` with 65,536 iterations and 16-byte random salts.
  - Constant-time hash verification via `MessageDigest.isEqual` preventing timing attacks.
  - Cryptographic token generation via `SecureRandom`.
- **Testing & Verification**:
  - Negative testing: invalid passwords rejected.
  - Positive testing: valid credentials return session tokens.
  - Log verification of TLS handshake protocols and cipher suites.
- **Screenshots to Include**:
  - Terminal output of `keytool -list -v` showing keystore contents.
  - Server log showing TLS 1.3 handshake and cipher suite details.
  - `data/users.txt` showing salted hash storage.

---

## 4. Complete List of Screenshots to Capture for PDF Report
1. **Keystore Generation**: Output of `./scripts/gen-keystore.sh`.
2. **Server Startup**: Terminal showing `ServerMain` banner with LAN IP and 4 listening ports.
3. **UDP Discovery**: Client login dialog auto-populated with discovered server IP.
4. **TLS Handshake Log**: Server console displaying TLS 1.3 negotiation and cipher suite.
5. **Main Chat Window**: Three active clients chatting across `#general` and `#dev-talk`.
6. **UDP Presence List**: Right-hand panel showing online user host tags (`user@host`).
7. **File Transfer**: Progress bar in client GUI and server log showing parallel `file-worker` threads.
8. **Link Preview**: Message containing a URL followed by indented page title preview.
9. **50-Client Load Test**: Terminal showing `LoadTestClient` executing 50 concurrent sessions on single NIO thread.
10. **Auto-Reconnect**: Client detecting dropped server and displaying retry attempts.
