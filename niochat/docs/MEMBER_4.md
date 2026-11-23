# Member 4: Multithreaded File Server

**Owner**: Member 4  
**Lecture Concept**: Multithreading, Thread Pools (`ExecutorService`, `ThreadFactory`), Concurrent State & Streaming I/O

---

## 1. Lecture Concept Summary (5 Simple Sentences)
1. Transferring large binary files over a single-threaded selector would block all real-time chat messages during large I/O transfers.
2. A multithreaded server uses a `ServerSocket` accept loop and offloads each active client transfer to an `ExecutorService` thread pool.
3. Thread pools prevent resource exhaustion by reusing a fixed number of threads rather than creating an unbounded number of threads.
4. Using an 8KB streaming buffer and exact byte counting ensures files are uploaded and downloaded without loading full files into JVM memory.
5. Shared metadata is safely coordinated across concurrent threads using atomic variables (`AtomicLong`) and thread-safe collections (`ConcurrentHashMap`).

---

## 2. Key Classes & Code Blocks to Show

**Classes Owned**:
- `com.niochat.file.FileServer`
- `com.niochat.file.FileTransferTask`
- `com.niochat.file.FileRegistry`
- `com.niochat.file.FileInfo`
- `com.niochat.file.FileClient`

### Key Line 1: Fixed Thread Pool with Named ThreadFactory
```java
AtomicInteger threadCounter = new AtomicInteger(1);
ThreadFactory namedFactory = r -> new Thread(r, "file-worker-" + threadCounter.getAndIncrement());
threadPool = Executors.newFixedThreadPool(4, namedFactory);
```

### Key Line 2: Server Socket Accept Loop Delegating to Thread Pool
```java
while (running && !serverSocket.isClosed()) {
    Socket socket = serverSocket.accept();
    threadPool.submit(new FileTransferTask(socket, tokenStore, fileRegistry, chatServer, uploadDir));
}
```

### Key Line 3: Exact Byte Streaming with 8KB Buffer
```java
byte[] buffer = new byte[8192];
long remaining = size;
while (remaining > 0) {
    int toRead = (int) Math.min(buffer.length, remaining);
    int read = in.read(buffer, 0, toRead);
    if (read == -1) throw new EOFException();
    bos.write(buffer, 0, read);
    remaining -= read;
}
```

### Key Line 4: Path Traversal Sanitization
```java
String safeFileName = Protocol.sanitizeFileName(rawFileName);
File targetFile = new File(uploadDir, fileId + "_" + safeFileName);
```

### Key Line 5: Thread-Safe State Management in FileRegistry
```java
private final ConcurrentHashMap<String, FileInfo> files = new ConcurrentHashMap<>();
private final AtomicLong idCounter = new AtomicLong(1000);
```

---

## 3. 2-Minute Demo Script (Word-for-Word)

- **[0:00 - 0:30]**: *"Hello, I am Member 4. I developed the Multithreaded File Server. In `FileServer.java`, we operate a dedicated `ServerSocket` on port 5003. Why a separate file server? Because streaming multi-megabyte files on Member 1's single NIO thread would cause network lag in the chat."*
- **[0:30 - 1:00]**: *"When a file connection is accepted, we do not spawn an uncontrolled new Thread. Instead, we submit a `FileTransferTask` to an `ExecutorService` fixed thread pool of 4 workers. We used a custom `ThreadFactory` that names each thread `file-worker-1` through `file-worker-4`."*
- **[1:00 - 1:30]**: *"Now I will demonstrate two simultaneous file uploads from two different clients. Look at the terminal logs: you can see `[file-worker-1]` and `[file-worker-2]` executing simultaneously, writing incoming streams concurrently to disk."*
- **[1:30 - 2:00]**: *"For security and efficiency, we stream using an 8KB buffer so memory usage remains constant, validate session tokens via `TokenStore`, sanitize file names against directory traversal, and store file metadata in a thread-safe `ConcurrentHashMap` with atomic IDs."*

---

## 4. 8 Likely Viva Questions & Concise Answers

1. **Q: Why use a fixed thread pool rather than creating a new thread per connection?**  
   *A*: An unbounded number of threads can exhaust JVM memory (Out of Memory Error) and overwhelm the OS with context switches under heavy loads. A fixed pool caps resource usage.

2. **Q: Why did you use `ConcurrentHashMap` and `AtomicLong` in `FileRegistry`?**  
   *A*: Multiple worker threads register and query files concurrently. `ConcurrentHashMap` and `AtomicLong` provide lock-free thread safety, avoiding thread contention and deadlocks.

3. **Q: What is path traversal and how did you prevent it?**  
   *A*: Attackers could send filenames like `../../etc/passwd` to overwrite sensitive server files. `Protocol.sanitizeFileName()` strips directory paths and `..` tokens.

4. **Q: Why use an 8KB buffer instead of `readAllBytes()`?**  
   *A*: Reading entire 50MB files into a byte array consumes massive heap memory and triggers garbage collection pauses. Streaming chunks of 8KB keeps memory usage negligible.

5. **Q: How does the file server notify users in the chat room that a file was uploaded?**  
   *A*: The file worker invokes `chatServer.submit(...)` to safely hand off a `FILE|...` announcement to Member 1's NIO selector thread.

6. **Q: What happens if a client disconnects halfway through an upload?**  
   *A*: The socket read throws an `IOException` or returns `-1` before the expected byte count is reached. The server catches this, logs the transfer failure, and cleans up the partial file.

7. **Q: How is graceful shutdown implemented?**  
   *A*: The server registers a shutdown hook that calls `threadPool.shutdownNow()` and closes the `ServerSocket`, ensuring lingering sockets are cleanly terminated.

8. **Q: Why is socket read timeout (`setSoTimeout`) critical in file transfers?**  
   *A*: If a malicious client sends an upload header and then stops transmitting data, the worker thread would remain stuck blocking indefinitely. A 30-second timeout frees the worker thread.

---

## 5. Report Contribution Paragraph (150 Words)
The multithreaded file transfer subsystem was designed to isolate high-bandwidth binary data streams from interactive chat messaging. Operating on a dedicated TCP `ServerSocket`, the subsystem utilizes an `ExecutorService` configured with a fixed thread pool of 4 workers and a custom `ThreadFactory` for thread identification and concurrency tracing. Incoming streams are processed chunk-by-chunk using 8KB memory buffers and strict byte-accounting loops to prevent heap exhaustion and handle incomplete network streams gracefully. Concurrency control over file metadata is maintained via lock-free primitives, including `ConcurrentHashMap` and `AtomicLong`. Security protections include session token verification, upload file size limits of 50MB, socket read timeouts (30s), and path traversal sanitation to thwart unauthorized directory writes. Upon completion of an upload, inter-thread notification is dispatched to the NIO chat selector, broadcasting interactive download links across room participants.
