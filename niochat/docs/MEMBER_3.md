# Member 3: UDP Discovery & Presence, Addressing & URLs

**Owner**: Member 3  
**Lecture Concept**: UDP Datagrams (`DatagramSocket`, `DatagramPacket`), Broadcast Addressing & URL/DNS Security (`InetAddress`, SSRF Guard)

---

## 1. Lecture Concept Summary (5 Simple Sentences)
1. Unlike TCP, UDP is a connectionless, unreliable transport protocol that transmits independent datagram packets without handshake or acknowledgement overhead.
2. UDP broadcast allows a client to transmit to `255.255.255.255`, enabling automatic server discovery across local subnets without hardcoded IP addresses.
3. User online presence is well-suited for UDP because status updates are periodic and loss-tolerant; missing one heartbeat is immediately corrected by the next.
4. Hostname resolution is performed using `InetAddress.getByName()` and reverse DNS lookups using `InetAddress.getHostName()`.
5. When retrieving web resources via `URL` and `HttpURLConnection`, applications must inspect resolved IP addresses to block private and loopback subnets, preventing Server-Side Request Forgery (SSRF).

---

## 2. Key Classes & Code Blocks to Show

**Classes Owned**:
- `com.niochat.udp.DiscoveryServer`
- `com.niochat.udp.DiscoveryClient`
- `com.niochat.udp.PresenceListener`
- `com.niochat.udp.ServerInfo`
- `com.niochat.addressing.LinkPreviewService`
- `com.niochat.addressing.HostInfo`

### Key Line 1: UDP Broadcast & Local Probe in DiscoveryClient
```java
DatagramSocket socket = new DatagramSocket();
socket.setBroadcast(true);
socket.setSoTimeout(2000); // 2s timeout
DatagramPacket broadcastPacket = new DatagramPacket(
    requestData, requestData.length, InetAddress.getByName("255.255.255.255"), udpPort);
socket.send(broadcastPacket);
```

### Key Line 2: Handling UDP Datagrams in DiscoveryServer
```java
DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
socket.receive(packet); // Blocks until datagram arrives
// Respond with server ports unicast to packet.getAddress():packet.getPort()
```

### Key Line 3: Periodic Presence Broadcast & Stale Subscriber Pruning
```java
presenceScheduler.scheduleAtFixedRate(this::broadcastPresence, 3, 3, TimeUnit.SECONDS);
// Drops subscribers whose lastSeen timestamp exceeds 15 seconds
```

### Key Line 4: SSRF Addressing Guard in LinkPreviewService
```java
InetAddress address = InetAddress.getByName(url.getHost());
if (!allowPrivate) {
    if (address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress()) {
        Log.info("LinkPreview", "SSRF protection blocked private address: " + address);
        return; // Refuse connection to internal intranet/loopback
    }
}
```

### Key Line 5: Reverse DNS Hostname Resolution on Dedicated Worker Pool
```java
dnsThreadPool.submit(() -> {
    InetAddress address = socketAddress.getAddress();
    String hostName = address.getHostName(); // Performs reverse lookup
    callback.accept(hostName);
});
```

---

## 3. 2-Minute Demo Script (Word-for-Word)

- **[0:00 - 0:30]**: *"Hello, I am Member 3. I implemented UDP Server Discovery, UDP Presence, and URL Link Previews with SSRF protection. In `DiscoveryClient.java`, we utilize `DatagramSocket` and broadcast to `255.255.255.255`. When you open the client, notice how the server IP is automatically discovered without typing anything."*
- **[0:30 - 1:00]**: *"For online presence, clients send a lightweight `PRESENCE_SUB` UDP packet every 5 seconds. In `DiscoveryServer.java`, a scheduled task pushes the online user list every 3 seconds to all subscribers. If a client disconnects or loses network for 15 seconds, the server automatically purges them from the list."*
- **[1:00 - 1:30]**: *"Why UDP for presence? Presence is loss-tolerant and periodic. If a packet is dropped by Wi-Fi congestion, we do not need TCP retransmissions because the next packet in 3 seconds will overwrite the state."*
- **[1:30 - 2:00]**: *"Finally, in `LinkPreviewService.java`, when a user sends an HTTP link, our service resolves the host using `InetAddress.getByName()`. To demonstrate network security, our SSRF filter inspects `isLoopbackAddress()` and `isSiteLocalAddress()` to block access to private internal services before fetching page titles."*

---

## 4. 8 Likely Viva Questions & Concise Answers

1. **Q: Why is UDP preferable to TCP for presence updates?**  
   *A*: Presence information is lossy-tolerant, frequent, and ephemeral. Using TCP would create unnecessary connection state, acknowledgements, and retransmissions for data that is refreshed every 3 seconds anyway.

2. **Q: What is a UDP broadcast address and how does it work?**  
   *A*: `255.255.255.255` is the limited broadcast address. Routers do not forward it beyond the local subnet, but all network interface cards on the LAN receive the packet.

3. **Q: Why must `socket.setBroadcast(true)` be called?**  
   *A*: By default, operating system sockets restrict broadcast transmission to prevent accidental network flooding. The flag explicitly enables broadcast privileges.

4. **Q: What is SSRF and how does your code prevent it?**  
   *A*: Server-Side Request Forgery occurs when an attacker tricks a server into making requests to internal private addresses (e.g., `127.0.0.1` or `192.168.1.1`). We resolve the IP using `InetAddress` and refuse connections to loopback or private ranges.

5. **Q: Why is reverse DNS performed on a background thread instead of the NIO thread?**  
   *A*: `InetAddress.getHostName()` may query DNS servers across the internet. If the DNS server is slow or unresponsive, it can block for several seconds. Running it in NIO would halt all chat traffic.

6. **Q: What happens if a UDP packet exceeds MTU (Maximum Transmission Unit)?**  
   *A*: The IP layer fragments the packet into multiple frames. If any single fragment is dropped in transit, the entire UDP datagram is lost. This is why our datagrams stay well under 1,500 bytes.

7. **Q: How does the server track which clients to send presence packets to?**  
   *A*: When a client sends `PRESENCE_SUB`, the server records `packet.getAddress()` and `packet.getPort()`. It unicasts presence packets back to those coordinates.

8. **Q: How does `HttpURLConnection` handle redirects?**  
   *A*: We configure `conn.setInstanceFollowRedirects(true)` so the standard HTTP stack automatically follows 301/302 redirects.

---

## 5. Report Contribution Paragraph (150 Words)
The UDP subsystem and web addressing components were developed to provide zero-configuration LAN discovery, connectionless presence tracking, and secure URL preview extraction. Automatic server location utilizes `DatagramSocket` broadcast frames dispatched to the limited broadcast address (`255.255.255.255`), resolving connection parameters without user intervention. The presence service implements an ephemeral pub/sub model where clients emit periodic UDP heartbeats; a scheduled server task transmits delta presence datagrams and automatically purges inactive nodes after 15-second timeouts. To enrich the chat experience, an asynchronous HTTP preview service inspects message payloads, resolves targets via `InetAddress.getByName`, and enforces Server-Side Request Forgery (SSRF) filters by denying connections to private and loopback address ranges. Reverse DNS hostname lookups are delegated to an isolated thread pool to ensure DNS resolution latencies never degrade the responsiveness of the non-blocking NIO core.
