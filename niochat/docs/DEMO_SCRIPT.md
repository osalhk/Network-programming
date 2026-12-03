# 10-Minute Group Live Demo Script

**Total Time**: 10 Minutes (2 minutes per team member)  
**Demo Order**: Member 3 -> Member 5 -> Member 2 -> Member 1 -> Member 4

---

## 1. Pre-Demo Setup Checklist (Do This 5 Minutes Before Evaluation)
1. Open 3 terminal tabs in the `niochat` folder.
2. Ensure keystores are generated: `./scripts/gen-keystore.sh`
3. Compile the project: `./scripts/build.sh`
4. In **Terminal 1**, start the server:
   ```bash
   ./scripts/run-server.sh
   ```
   *Verify that the banner appears with the 4 ports: 5000 (Chat), 5001 (TLS), 5002 (UDP), 5003 (File).*

---

## 2. Order of Presentation & Live Actions

### [0:00 - 2:00] Member 3: UDP Discovery & Online Presence
- **Spoken Part**: Explain UDP vs TCP, connectionless nature, broadcast addressing (`255.255.255.255`), and loss-tolerant periodic presence.
- **Action**:
  1. In **Terminal 2**, run `./scripts/run-client.sh`.
  2. Point to the Login Dialog: show that the server IP was discovered automatically via UDP broadcast without manual typing.
  3. Log in with user `alice` / `alice123`.
  4. Point to the right-hand "Online (UDP Presence)" list in the GUI showing `alice@...`.

### [2:00 - 4:00] Member 5: Secure TLS Login & Password Hashing
- **Spoken Part**: Explain the risks of plain TCP sniffing in Wireshark, demonstrate TLS 1.3/1.2 JSSE handshake, PKCS12 keystores, and PBKDF2 hashing with salt.
- **Action**:
  1. In **Terminal 3**, launch a second client: `./scripts/run-client.sh`.
  2. Attempt login with `bob` and password `wrongpass` -> Show red error: "Authentication rejected: invalid username or password".
  3. Check "Register new account", enter username `charlie` and password `secretpass` -> Show registration success.
  4. Point to the server console log: show `[SecureLoginServer] TLS handshake complete ... [Protocol: TLSv1.3, Cipher: TLS_AES_256_GCM_SHA384]`.
  5. Show `data/users.txt` to prove only salted PBKDF2 hashes are stored.

### [4:00 - 6:00] Member 2: TCP Client, Dedicated Reader Thread & JavaFX GUI
- **Spoken Part**: Explain the TCP socket connection flow (`Socket`, `BufferedReader`, `BufferedWriter`), the dedicated background reader thread, and the JavaFX Application Thread (`Platform.runLater`).
- **Action**:
  1. Type a message from `alice` in `#general`: "Hello everyone!".
  2. Show that `charlie` receives the message in real time in their JavaFX window.
  3. Click "+ Join / Create" and create room `dev-talk`.
  4. Show both clients chatting in `dev-talk`.
  5. Kill the server process in Terminal 1 -> Point to the status bar turning red ("Disconnected") and show the automatic reconnect counter in action.

### [6:00 - 8:00] Member 1: Java NIO Chat Server & Selector Stress Test
- **Spoken Part**: Explain `ServerSocketChannel`, `SocketChannel`, `Selector.select()`, `ByteBuffer` line framing with `compact()`, and thread hand-offs with `selector.wakeup()`.
- **Action**:
  1. Restart the server in Terminal 1.
  2. In Terminal 4, run the headless load test:
     ```bash
     ./scripts/run-loadtest.sh 50 127.0.0.1
     ```
  3. Show the server console log: point out that **all 50 clients are processed by the single thread `[nio-chat-selector]`**.
  4. Explain why `selector.wakeup()` is necessary when external threads call `submit()`.

### [8:00 - 10:00] Member 4: Multithreaded File Server & Link Preview
- **Spoken Part**: Explain the `ServerSocket` thread pool model (`ExecutorService`, named `ThreadFactory`), 8KB streaming buffer, path traversal protection, and concurrency handling.
- **Action**:
  1. In `alice`'s GUI, click "Send File" and choose any file or image.
  2. Show the live transfer progress bar.
  3. Show the server terminal log displaying `[file-worker-1] Uploaded <file> by alice`.
  4. In `charlie`'s GUI, click the interactive `[Click to Download]` link and save the file.
  5. Send a chat message with a URL (e.g., `https://example.com`) -> Show Member 3's asynchronous link preview appear indented under the message with the webpage title without delaying chat.

---

## 3. Contingency & Troubleshooting ("What to do if X fails during demo")

| Failure Scenario | Immediate Action to Take |
|---|---|
| UDP Discovery does not find server | Type `127.0.0.1` manually into the Server Host field; click "Login". Explain that loopback or Wi-Fi firewall blocked UDP broadcast packets. |
| Server port in use error (`Address already in use`) | Run `kill -9 $(lsof -t -i:5000 -i:5001 -i:5002 -i:5003)` to terminate lingering Java processes, then restart. |
| TLS certificate untrusted error | Re-run `./scripts/gen-keystore.sh` to refresh `certs/server.p12` and `certs/client-truststore.p12`. |
| GUI does not launch | Verify Java version with `java -version`. Ensure DISPLAY variable is set if running over SSH (`export DISPLAY=:0` or X11 forwarding). |
