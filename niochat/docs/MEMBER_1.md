# Member 1: Java NIO Chat Server

**Owner**: Member 1  
**Lecture Concept**: Non-blocking I/O (`java.nio.channels.Selector`, `ServerSocketChannel`, `SocketChannel`, `ByteBuffer`)

---

## 1. Lecture Concept Summary (5 Simple Sentences)
1. Traditional I/O (`java.io`) is blocking: each client connection requires a dedicated thread, which consumes significant OS memory and context-switching overhead.
2. Java NIO allows a single thread to multiplex and monitor hundreds or thousands of open network channels concurrently using an OS-level selector.
3. Channels are registered with a `Selector` specifying interest operations such as `OP_ACCEPT`, `OP_READ`, and `OP_WRITE`.
4. When `selector.select()` unblocks, it returns only the channels that are ready for immediate non-blocking processing without stalling the thread.
5. In non-blocking network programming, data packets may arrive in partial fragments, so the application must manage byte buffers to assemble complete protocol messages.

---

## 2. Key Classes & Code Blocks to Show

**Classes Owned**:
- `com.niochat.server.nio.ChatServer`
- `com.niochat.server.nio.ClientSession`
- `com.niochat.server.nio.SessionRegistry`
- `com.niochat.common.Protocol`
- `com.niochat.tools.LoadTestClient`

### Key Line 1: Configuring Non-blocking Channels & Registering OP_ACCEPT
```java
serverChannel = ServerSocketChannel.open();
serverChannel.bind(new InetSocketAddress(port));
serverChannel.configureBlocking(false); // Enable non-blocking mode
serverChannel.register(selector, SelectionKey.OP_ACCEPT);
```

### Key Line 2: Accepting Non-blocking Client & Attaching ClientSession
```java
SocketChannel clientChannel = ssc.accept();
clientChannel.configureBlocking(false);
ClientSession session = new ClientSession(clientChannel);
clientChannel.register(selector, SelectionKey.OP_READ, session);
```

### Key Line 3: Line Framing & Compaction in ByteBuffer
```java
readBuffer.flip();
// find '\n' delimiter...
readBuffer.compact(); // Shift unparsed partial frame to the front
```

### Key Line 4: Non-blocking Outgoing Queue & Dynamic OP_WRITE Toggle
```java
while (!queue.isEmpty()) {
    ByteBuffer buf = queue.peek();
    channel.write(buf);
    if (buf.hasRemaining()) return; // Channel full; leave OP_WRITE enabled
    queue.poll();
}
key.interestOps(key.interestOps() & ~SelectionKey.OP_WRITE); // Clear OP_WRITE
```

### Key Line 5: Thread Hand-off & Selector Wakeup
```java
public void submit(Runnable action) {
    taskQueue.add(action);
    if (selector != null) {
        selector.wakeup(); // Crucial: unblock select() immediately
    }
}
```

---

## 3. 2-Minute Demo Script (Word-for-Word)

- **[0:00 - 0:30]**: *"Hello, I am Member 1. I implemented the Java NIO Chat Server. Traditional chat servers assign one operating system thread per client. In our server, a single thread named `nio-chat-selector` handles all connected clients using non-blocking channels and a `Selector`."*
- **[0:30 - 1:00]**: *"Here in `ChatServer.java`, the server registers for `OP_ACCEPT`. When a client connects, we configure the `SocketChannel` as non-blocking, attach a `ClientSession`, and register for `OP_READ`. If an incoming packet arrives split across multiple network frames, our `ClientSession` accumulates bytes into a `ByteBuffer` and calls `compact()` to preserve partial messages."*
- **[1:00 - 1:30]**: *"Now I will run our `LoadTestClient` which launches 50 concurrent client connections against the server. As you can see in the server log, all 50 clients are serviced by the exact same single thread: `[nio-chat-selector]`."*
- **[1:30 - 2:00]**: *"Lastly, when other threads like Member 4's file server need to broadcast a message, they call `chatServer.submit()`. This places the task into a thread-safe queue and calls `selector.wakeup()`, guaranteeing that our NIO thread remains completely thread-safe without locks."*

---

## 4. 8 Likely Viva Questions & Concise Answers

1. **Q: Why do you need `selector.wakeup()`?**  
   *A*: Because the selector thread is typically blocked in `selector.select()`. When another thread submits an action (e.g. broadcasting a message), `wakeup()` interrupts `select()` so the new task runs immediately.

2. **Q: What happens if `channel.write()` does not write all bytes in the buffer?**  
   *A*: Because the channel is non-blocking, the OS socket buffer might be full. We keep the remaining buffer in `writeQueue` and enable `SelectionKey.OP_WRITE`. When the channel becomes writable again, the selector notifies us.

3. **Q: Why must you call `keyIterator.remove()` in the selector loop?**  
   *A*: The selector adds ready keys to `selectedKeys()`, but does not automatically remove them. If not removed, the loop would reprocess the stale key on the next iteration.

4. **Q: What is the difference between `ByteBuffer.flip()` and `ByteBuffer.compact()`?**  
   *A*: `flip()` sets limit to position and position to 0 (switching from write mode to read mode). `compact()` copies unread bytes to the beginning of the buffer and sets position to the end of those bytes (ready for new writes).

5. **Q: How does your NIO server handle an abrupt client disconnection?**  
   *A*: When a client disconnects, `channel.read()` returns `-1` or throws an `IOException`. We catch this, cancel the `SelectionKey`, close the channel, and notify other users in the room.

6. **Q: What is the benefit of NIO over traditional thread-per-client I/O?**  
   *A*: Scalability. 10,000 idle threads in standard I/O consume gigabytes of stack memory and degrade performance through CPU context-switching. NIO handles thousands of connections on a single thread.

7. **Q: How do you enforce the 10-second authentication timeout?**  
   *A*: Every selector loop checks `System.currentTimeMillis() - session.getConnectedTime()`. If greater than 10 seconds and unauthenticated, we disconnect the channel.

8. **Q: Why don't you leave `OP_WRITE` enabled all the time?**  
   *A*: A non-blocking channel is almost always ready to accept writes. Leaving `OP_WRITE` enabled would cause `selector.select()` to return immediately continuously, spinning the CPU at 100%.

---

## 5. Report Contribution Paragraph (150 Words)
The chat server was developed using non-blocking Java NIO (`java.nio.channels`) to eliminate the overhead of traditional thread-per-connection architectures. A single event loop manages a `Selector` monitoring `ServerSocketChannel` and registered client `SocketChannels` for `OP_ACCEPT`, `OP_READ`, and `OP_WRITE` events. Message framing is handled by accumulating incoming stream fragments into per-session `ByteBuffers` and parsing delimiter-terminated UTF-8 frames using buffer compaction. Outgoing transmissions utilize non-blocking write queues that dynamically activate `OP_WRITE` interest only when output buffers saturate. Thread-safe hand-offs from asynchronous worker subsystems are coordinated through a concurrent task queue and explicit `selector.wakeup()` invocations. A custom multi-client stress test verified that 50 concurrent connections were reliably serviced within a single selector thread without blocking or data race hazards.
