package com.niochat.server.nio;

// Owner: Member 1, Session & Room Registry | Lecture topic: Thread-Safe State & Concurrency in Network Servers
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class SessionRegistry {
    // Maps username -> ClientSession
    private final ConcurrentHashMap<String, ClientSession> userSessions = new ConcurrentHashMap<>();
    
    // Maps roomName -> Set of ClientSessions
    private final ConcurrentHashMap<String, Set<ClientSession>> roomSessions = new ConcurrentHashMap<>();

    // Maps username -> host representation (e.g., username@hostname or username@IP)
    private final ConcurrentHashMap<String, String> userHostMap = new ConcurrentHashMap<>();

    public void registerUser(String username, ClientSession session, String hostRepresentation) {
        userSessions.put(username, session);
        userHostMap.put(username, hostRepresentation);
    }

    public ClientSession getSession(String username) {
        return userSessions.get(username);
    }

    public ClientSession removeUser(String username) {
        userHostMap.remove(username);
        ClientSession removed = userSessions.remove(username);
        if (removed != null) {
            for (Set<ClientSession> members : roomSessions.values()) {
                members.remove(removed);
            }
        }
        return removed;
    }

    public void updateUserHost(String username, String hostRepresentation) {
        userHostMap.put(username, hostRepresentation);
    }

    public void addToRoom(String room, ClientSession session) {
        roomSessions.computeIfAbsent(room, k -> Collections.synchronizedSet(new HashSet<>())).add(session);
        session.joinRoom(room);
    }

    public void removeFromRoom(String room, ClientSession session) {
        Set<ClientSession> members = roomSessions.get(room);
        if (members != null) {
            members.remove(session);
        }
        session.leaveRoom(room);
    }

    public Set<ClientSession> getRoomMembers(String room) {
        Set<ClientSession> members = roomSessions.get(room);
        if (members == null) {
            return Collections.emptySet();
        }
        synchronized (members) {
            return new HashSet<>(members);
        }
    }

    public List<String> getAllRooms() {
        return new ArrayList<>(roomSessions.keySet());
    }

    /**
     * Thread-safe snapshot of online users.
     * Used by the UDP presence thread without blocking NIO.
     */
    public List<String> onlineUsersSnapshot() {
        return new ArrayList<>(userSessions.keySet());
    }

    /**
     * Thread-safe snapshot of username -> user@host strings for presence broadcasts.
     */
    public Map<String, String> userHostsSnapshot() {
        return new HashMap<>(userHostMap);
    }
}
