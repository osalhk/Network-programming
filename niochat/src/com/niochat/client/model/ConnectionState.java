package com.niochat.client.model;

// Owner: Member 2, MVC Model - connection lifecycle | Lecture topic: TCP Connection States & Auto-Reconnect
public enum ConnectionState {
    /** First TCP connect + AUTH in progress. */
    CONNECTING,
    /** AUTH accepted by the NIO chat server. */
    ONLINE,
    /** Socket dropped; ChatClient is retrying automatically. */
    RECONNECTING,
    /** Could not connect; the user has to press "Reconnect now". */
    OFFLINE
}
