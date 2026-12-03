# NIO Chat - University Assignment 02

A high-performance, student-explainable desktop chat application demonstrating core **Java Network Programming (`java.net`)** concepts for LAN or localhost environments.

The networking layer is built purely with the **JDK 21+ standard library** (no Netty, no Spring). The desktop client UI uses **JavaFX 21** (OpenJFX), pulled in by Maven; the server needs nothing but the JDK.

---

## Architecture & Concept Ownership

| Member | Lecture Concept | Key Classes / Modules | Core Network Technologies |
|---|---|---|---|
| **Member 1** | **Java NIO (Non-blocking I/O)** | `server.nio.ChatServer`, `ClientSession`, `SessionRegistry`, `Protocol`, `Config`, `Log`, `ServerMain` | `ServerSocketChannel`, `SocketChannel`, `Selector`, `ByteBuffer`, non-blocking I/O loops, thread hand-off via `submit()`. |
| **Member 2** | **TCP Sockets & JavaFX GUI** | `client.ChatClient`, `ChatListener`, `ClientMain`, `NioChatApp` + JavaFX **MVC**: `client.model` (`ChatModel`, `AuthModel`, `Room`, `ChatMessage`), `client.view` (`LoginView.fxml`, `ChatView.fxml`, `JoinRoomDialog.fxml`, `niochat.css`), `client.controller` (`LoginController`, `ChatController`) | `java.net.Socket`, dedicated background reader thread, auto-reconnect with 3 retries, JavaFX Application Thread (`Platform.runLater`). |
| **Member 3** | **UDP Discovery & Addressing** | `udp.DiscoveryServer`, `DiscoveryClient`, `PresenceListener`, `addressing.LinkPreviewService`, `HostInfo` | `DatagramSocket`, `DatagramPacket`, LAN broadcast (`255.255.255.255`), SSRF protection against loopback/private IPs, `InetAddress`, `HttpURLConnection`. |
| **Member 4** | **Multithreaded File Server** | `file.FileServer`, `FileTransferTask`, `FileRegistry`, `FileInfo`, `FileClient` | `ServerSocket`, `ExecutorService` fixed thread pool with named threads (`file-worker-N`), 8KB copy buffer, exact byte streaming. |
| **Member 5** | **Secure Networking (TLS & Hashing)** | `security.SecureLoginServer`, `SecureLoginClient`, `UserStore`, `TokenStore`, `gen-keystore.sh` | `SSLServerSocket`, `SSLSocket`, TLS 1.3 / 1.2 handshake, PKCS12 keystore/truststore, PBKDF2 password hashing with per-user salt. |

---

## Quick Start Guide

### 1. Requirements
- JDK 21 or higher.
- Apache Maven 3.8+ (the first build downloads JavaFX into your local Maven repository).
- Bash (Linux/macOS) or Command Prompt (Windows).

### 2. Generate Keystores
Before first run, generate the self-signed TLS certificates and truststore:
- **Linux/macOS**:
  ```bash
  ./scripts/gen-keystore.sh
  ```
- **Windows**:
  ```cmd
  scripts\gen-keystore.bat
  ```

### 3. Build Project
Compile all sources into `target/classes` (JavaFX jars are copied to `target/lib`):
- **Linux/macOS**:
  ```bash
  ./scripts/build.sh
  ```
- **Windows**:
  ```cmd
  scripts\build.bat
  ```

### 4. Run Server
Start the 4 server services in a single JVM:
- **Linux/macOS**:
  ```bash
  ./scripts/run-server.sh
  ```
- **Windows**:
  ```cmd
  scripts\run-server.bat
  ```
The server displays its detected LAN IP and all open ports:
- Chat (NIO): `5000`
- TLS Login: `5001`
- UDP Discovery/Presence: `5002`
- File Server: `5003`

### 5. Run GUI Clients
Start one or more GUI clients:
- **Linux/macOS**:
  ```bash
  ./scripts/run-client.sh
  ```
- **Windows**:
  ```cmd
  scripts\run-client.bat
  ```

**Pre-seeded Demo Accounts:**
- `alice` / `alice123`
- `bob` / `bob123`
- `carol` / `carol123`
*(Or check the "Register new account" box to create a new user dynamically!)*

### 6. Run Headless Load Test (50 Concurrent Clients)
Demonstrate how the single-threaded NIO selector handles 50 concurrent connections:
- **Linux/macOS**:
  ```bash
  ./scripts/run-loadtest.sh 50 127.0.0.1
  ```
- **Windows**:
  ```cmd
  scripts\run-loadtest.bat 50 127.0.0.1
  ```

---

## Network & Firewall Configuration (LAN Demo)
If testing across multiple machines on a local Wi-Fi / LAN:
1. Ensure the following ports are open on the server host firewall:
   - TCP `5000` (NIO Chat)
   - TCP `5001` (TLS Login)
   - UDP `5002` (Discovery & Presence)
   - TCP `5003` (File Server)
2. Discovery requests broadcast to `255.255.255.255`. If client and server are on the same Wi-Fi subnet, the client finds the server automatically.
3. If the router blocks UDP broadcast, enter the server's LAN IP directly into the client's host field.
