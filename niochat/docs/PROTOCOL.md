# Wire Protocol Specification: NIO Chat

All chat, login, and file control traffic uses **UTF-8 plain text lines** terminated by `\n` (CRLF stripped if present). Max line length is 8192 bytes. Fields are delimited by `|`. Trailing free-text fields preserve unescaped `|` characters by using limited splits.

---

## 1. TLS Login Service (Port 5001)

Connection lifecycle: Client connects over TLS -> sends 1 line -> receives 1 line -> connection terminates.

### Requests:
- `LOGIN|<username>|<password>`
- `REGISTER|<username>|<password>`
  *(Username: 3-16 chars `[A-Za-z0-9_]`; Password: min 6 chars)*

### Responses:
- `OK|<sessionToken>`
- `ERR|<reason>`

**Example Session:**
```
Client -> Server: REGISTER|alice|alice123\n
Server -> Client: OK|wMb5ZCSzWe9d8a...token...\n
(Connection closed)
```

---

## 2. NIO Chat Service (Port 5000)

Connection lifecycle: Client connects -> must send `AUTH` within 10s -> persistent full-duplex session.

### Client -> Server:
- `AUTH|<token>` (Mandatory first message)
- `JOIN|<roomName>` (Room name: `[A-Za-z0-9_-]{1,20}`)
- `LEAVE|<roomName>`
- `MSG|<roomName>|<messageText>`
- `ROOMS`
- `PING`
- `QUIT`

### Server -> Client:
- `OK|AUTH|<username>`
- `ERR|<reason>`
- `MSG|<roomName>|<sender>|<epochMillis>|<messageText>`
- `SYS|<roomName>|<systemNotice>`
- `ROOMS|<room1>,<room2>,...`
- `FILE|<roomName>|<fileId>|<sender>|<sizeBytes>|<fileName>`
- `PREVIEW|<roomName>|<url>|<pageTitle>`
- `PONG`

**Example Session:**
```
Client -> Server: AUTH|wMb5ZCSzWe9d8a...token...\n
Server -> Client: OK|AUTH|alice\n
Server -> Client: SYS|general|alice has joined general\n
Client -> Server: MSG|general|Hello everyone!\n
Server -> Client: MSG|general|alice|1795424616643|Hello everyone!\n
Client -> Server: MSG|general|Check out https://example.com\n
Server -> Client: MSG|general|alice|1795424617100|Check out https://example.com\n
Server -> Client: PREVIEW|general|https://example.com|Example Domain\n
```

---

## 3. UDP Discovery & Presence (Port 5002)

Unreliable, connectionless UDP datagrams.

### Discovery:
- **Client -> Server** (to `255.255.255.255:5002` and `127.0.0.1:5002`):
  `NIOCHAT_DISCOVER`
- **Server -> Client** (unicast reply to source address):
  `NIOCHAT_HERE|<chatPort>|<loginPort>|<filePort>|<serverName>`

### Presence:
- **Client -> Server** (every 5s heartbeat):
  `PRESENCE_SUB|<username>|<token>`
- **Server -> Client** (unicast push every 3s and on state changes):
  `PRESENCE|<user1@host1>,<user2@host2>,...`
  *(Subscribers are purged if no heartbeat received for >15s)*

---

## 4. File Service (Port 5003)

Dedicated TCP connection per file transfer.

### Upload:
1. Client sends: `UPLOAD|<token>|<room>|<fileName>|<sizeBytes>\n`
2. Client streams exactly `<sizeBytes>` raw binary bytes.
3. Server replies: `OK|<fileId>\n` or `ERR|<reason>\n`.
4. Server broadcasts `FILE|...` announcement to chat room over NIO selector.

### Download:
1. Client sends: `DOWNLOAD|<token>|<fileId>\n`
2. Server replies: `OK|<fileName>|<sizeBytes>\n`
3. Server streams exactly `<sizeBytes>` raw binary bytes.
