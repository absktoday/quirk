package io.absk.quirk.backend.websocket;

import io.absk.quirk.backend.auth.JwtUtil;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.websocket.*;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import java.io.StringReader;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * WebSocket endpoint for WebRTC voice signaling.
 * Connect: ws://host/ws/voice/{channelId}?token={jwt}
 *
 * Protocol:
 *   Client -> Server:
 *     { "type": "offer",     "to": "userId", "sdp": "..." }
 *     { "type": "answer",    "to": "userId", "sdp": "..." }
 *     { "type": "ice",       "to": "userId", "candidate": "..." }
 *     { "type": "join" }
 *     { "type": "leave" }
 *     { "type": "mute",      "muted": true/false }
 *     { "type": "screen-start", "hasAudio": true/false }
 *     { "type": "screen-stop" }
 *
 *   Server -> Client:
 *     { "type": "peers",     "peers": [ { "id": "...", "username": "..." }, ... ] }
 *     { "type": "peer-join", "peerId": "...", "username": "..." }
 *     { "type": "peer-leave","peerId": "..." }
 *     { "type": "offer",     "from": "userId", "sdp": "..." }
 *     { "type": "answer",    "from": "userId", "sdp": "..." }
 *     { "type": "ice",       "from": "userId", "candidate": "..." }
 *     { "type": "mute",      "peerId": "...", "muted": true/false }
 *     { "type": "screen-start", "peerId": "...", "username": "...", "hasAudio": true/false }
 *     { "type": "screen-stop",  "peerId": "..." }
 */
@ServerEndpoint(value = "/ws/voice/{channelId}")
public class VoiceSignalingEndpoint {

    // channelId -> set of sessions
    private static final Map<String, Set<Session>> channelSessions = new ConcurrentHashMap<>();

    // channelId -> streaming session (tracks who is currently screen-sharing)
    private static final Map<String, Session> channelStreamers = new ConcurrentHashMap<>();

    @Inject
    private JwtUtil jwtUtil;

    @Inject
    private PresenceManager presenceManager;

    @Inject
    private GatewayEndpoint gatewayEndpoint;

    @OnOpen
    public void onOpen(Session session, @PathParam("channelId") String channelId) {
        String token = session.getRequestParameterMap()
                .getOrDefault("token", List.of("")).get(0);
        var claims = jwtUtil.validateToken(token);
        if (claims == null) {
            try {
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Invalid token"));
            } catch (Exception e) { /* ignore */ }
            return;
        }

        String userId = claims.getSubject();
        String username;
        try {
            username = claims.getStringClaim("username");
        } catch (Exception e) {
            username = "unknown";
        }

        session.setMaxTextMessageBufferSize(1048576);
        session.setMaxBinaryMessageBufferSize(1048576);

        session.getUserProperties().put("userId", userId);
        session.getUserProperties().put("username", username);
        session.getUserProperties().put("channelId", channelId);

        channelSessions.computeIfAbsent(channelId, k -> new CopyOnWriteArraySet<>()).add(session);

        // Send existing peers to the new joiner
        Set<Session> sessions = channelSessions.get(channelId);
        var peersBuilder = Json.createArrayBuilder();
        for (Session s : sessions) {
            if (!s.equals(session) && s.isOpen()) {
                String peerId = (String) s.getUserProperties().get("userId");
                String peerName = (String) s.getUserProperties().get("username");
                peersBuilder.add(Json.createObjectBuilder()
                        .add("id", peerId)
                        .add("username", peerName));
            }
        }

        String peersMsg = Json.createObjectBuilder()
                .add("type", "peers")
                .add("peers", peersBuilder)
                .build()
                .toString();
        session.getAsyncRemote().sendText(peersMsg);

        // If someone is currently streaming in this channel, notify the new joiner
        Session streamer = channelStreamers.get(channelId);
        if (streamer != null && streamer.isOpen()) {
            String streamerId = (String) streamer.getUserProperties().get("userId");
            String streamerName = (String) streamer.getUserProperties().get("username");
            Boolean hasAudio = (Boolean) streamer.getUserProperties().getOrDefault("screenHasAudio", false);
            String screenMsg = Json.createObjectBuilder()
                    .add("type", "screen-start")
                    .add("peerId", streamerId != null ? streamerId : "")
                    .add("username", streamerName != null ? streamerName : "unknown")
                    .add("hasAudio", hasAudio != null && hasAudio)
                    .build()
                    .toString();
            session.getAsyncRemote().sendText(screenMsg);
        }

        // Notify others about the new peer
        String joinMsg = Json.createObjectBuilder()
                .add("type", "peer-join")
                .add("peerId", userId)
                .add("username", username)
                .build()
                .toString();
        broadcastExcept(channelId, joinMsg, session);

        // Update global presence manager and broadcast
        presenceManager.setVoiceChannel(UUID.fromString(userId), channelId);
        gatewayEndpoint.broadcastVoicePresence(userId, channelId);
    }

    @OnMessage
    public void onMessage(String rawMessage, Session session) {
        String channelId = (String) session.getUserProperties().get("channelId");
        String userId = (String) session.getUserProperties().get("userId");
        if (channelId == null || userId == null) return;

        try (JsonReader reader = Json.createReader(new StringReader(rawMessage))) {
            JsonObject json = reader.readObject();
            String type = json.getString("type", "");

            switch (type) {
                case "offer", "answer" -> {
                    String to = json.getString("to", "");
                    String sdp = json.getString("sdp", "");
                    if (to.isEmpty() || sdp.isEmpty()) return;

                    String relay = Json.createObjectBuilder()
                            .add("type", type)
                            .add("from", userId)
                            .add("sdp", sdp)
                            .build()
                            .toString();
                    sendToUser(channelId, to, relay);
                }
                case "ice" -> {
                    String to = json.getString("to", "");
                    String candidate = json.getString("candidate", "");
                    String sdpMid = json.containsKey("sdpMid") && !json.isNull("sdpMid")
                            ? json.getString("sdpMid") : null;
                    int sdpMLineIndex = json.containsKey("sdpMLineIndex") && !json.isNull("sdpMLineIndex")
                            ? json.getInt("sdpMLineIndex") : -1;
                    if (to.isEmpty()) return;

                    var iceBuilder = Json.createObjectBuilder()
                            .add("type", "ice")
                            .add("from", userId)
                            .add("candidate", candidate);
                    if (sdpMid != null) {
                        iceBuilder.add("sdpMid", sdpMid);
                    }
                    if (sdpMLineIndex >= 0) {
                        iceBuilder.add("sdpMLineIndex", sdpMLineIndex);
                    }
                    sendToUser(channelId, to, iceBuilder.build().toString());
                }
                case "mute" -> {
                    boolean muted = json.getBoolean("muted", false);
                    String muteMsg = Json.createObjectBuilder()
                            .add("type", "mute")
                            .add("peerId", userId)
                            .add("muted", muted)
                            .build()
                            .toString();
                    broadcastExcept(channelId, muteMsg, session);
                }
                case "screen-start" -> {
                    String username = (String) session.getUserProperties().get("username");
                    boolean hasAudio = json.getBoolean("hasAudio", false);

                    // Track this session as the active streamer
                    session.getUserProperties().put("screenHasAudio", hasAudio);
                    channelStreamers.put(channelId, session);

                    String screenStartMsg = Json.createObjectBuilder()
                            .add("type", "screen-start")
                            .add("peerId", userId)
                            .add("username", username != null ? username : "unknown")
                            .add("hasAudio", hasAudio)
                            .build()
                            .toString();
                    broadcastExcept(channelId, screenStartMsg, session);
                }
                case "screen-stop" -> {
                    // Clear the active streamer
                    channelStreamers.remove(channelId);
                    session.getUserProperties().remove("screenHasAudio");

                    String screenStopMsg = Json.createObjectBuilder()
                            .add("type", "screen-stop")
                            .add("peerId", userId)
                            .build()
                            .toString();
                    broadcastExcept(channelId, screenStopMsg, session);
                }
                default -> { /* ignore unknown types */ }
            }
        }
    }

    @OnClose
    public void onClose(Session session) {
        String channelId = (String) session.getUserProperties().get("channelId");
        String userId = (String) session.getUserProperties().get("userId");

        if (channelId != null) {
            // If this session was the active streamer, clear it and notify peers
            Session streamer = channelStreamers.get(channelId);
            if (streamer != null && streamer.equals(session)) {
                channelStreamers.remove(channelId);
                if (userId != null) {
                    String screenStopMsg = Json.createObjectBuilder()
                            .add("type", "screen-stop")
                            .add("peerId", userId)
                            .build()
                            .toString();
                    broadcast(channelId, screenStopMsg);
                }
            }

            Set<Session> sessions = channelSessions.get(channelId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    channelSessions.remove(channelId);
                    channelStreamers.remove(channelId);
                }
            }

            if (userId != null) {
                String leaveMsg = Json.createObjectBuilder()
                        .add("type", "peer-leave")
                        .add("peerId", userId)
                        .build()
                        .toString();
                broadcast(channelId, leaveMsg);
                
                // Clear global presence and broadcast
                presenceManager.setVoiceChannel(UUID.fromString(userId), null);
                gatewayEndpoint.broadcastVoicePresence(userId, null);
            }
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        onClose(session);
    }

    private void sendToUser(String channelId, String targetUserId, String message) {
        Set<Session> sessions = channelSessions.get(channelId);
        if (sessions == null) return;
        for (Session s : sessions) {
            if (s.isOpen() && targetUserId.equals(s.getUserProperties().get("userId"))) {
                s.getAsyncRemote().sendText(message);
                break;
            }
        }
    }

    private void broadcast(String channelId, String message) {
        Set<Session> sessions = channelSessions.get(channelId);
        if (sessions == null) return;
        for (Session s : sessions) {
            if (s.isOpen()) {
                s.getAsyncRemote().sendText(message);
            }
        }
    }

    private void broadcastExcept(String channelId, String message, Session except) {
        Set<Session> sessions = channelSessions.get(channelId);
        if (sessions == null) return;
        for (Session s : sessions) {
            if (s.isOpen() && !s.equals(except)) {
                s.getAsyncRemote().sendText(message);
            }
        }
    }
}
