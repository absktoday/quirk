package io.absk.quirk.backend.websocket;

import io.absk.quirk.backend.auth.JwtUtil;
import io.absk.quirk.backend.entities.Channel;
import io.absk.quirk.backend.entities.Message;
import io.absk.quirk.backend.entities.User;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.websocket.*;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import java.io.StringReader;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * WebSocket endpoint for real-time chat.
 * Connect: ws://host/ws/chat/{channelId}?token={jwt}
 *
 * Incoming message format:
 *   { "type": "message", "content": "Hello!" }
 *   { "type": "typing" }
 *
 * Outgoing message format:
 *   { "type": "message", "id": "...", "author": { "id": "...", "username": "...", "displayName": "...", "avatarUrl": "..." }, "content": "...", "createdAt": "..." }
 *   { "type": "typing", "userId": "...", "username": "..." }
 */
@ServerEndpoint(value = "/ws/chat/{channelId}")
public class ChatEndpoint {

    // channelId -> set of sessions
    private static final Map<String, Set<Session>> channelSessions = new ConcurrentHashMap<>();

    @Inject
    private JwtUtil jwtUtil;

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    @OnOpen
    public void onOpen(Session session, @PathParam("channelId") String channelId) {
        // Authenticate via query param
        String token = session.getRequestParameterMap().getOrDefault("token", java.util.List.of("")).get(0);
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

        session.getUserProperties().put("userId", userId);
        session.getUserProperties().put("username", username);
        session.getUserProperties().put("channelId", channelId);

        channelSessions.computeIfAbsent(channelId, k -> new CopyOnWriteArraySet<>()).add(session);
    }

    @OnMessage
    @Transactional
    public void onMessage(String rawMessage, Session session) {
        String channelId = (String) session.getUserProperties().get("channelId");
        String userId = (String) session.getUserProperties().get("userId");
        String username = (String) session.getUserProperties().get("username");

        if (channelId == null || userId == null) return;

        try (JsonReader reader = Json.createReader(new StringReader(rawMessage))) {
            JsonObject json = reader.readObject();
            String type = json.getString("type", "");

            switch (type) {
                case "message" -> {
                    String content = json.getString("content", "").trim();
                    if (content.isEmpty()) return;

                    // Persist message
                    Channel channel = em.find(Channel.class, UUID.fromString(channelId));
                    User author = em.find(User.class, UUID.fromString(userId));
                    if (channel == null || author == null) return;
                    
                    // Auth Check: if DM, ensure author is a member
                    if (channel.getType() == Channel.ChannelType.DM) {
                         if (channel.getMembers() == null || channel.getMembers().stream().noneMatch(u -> u.getId().equals(author.getId()))) {
                             return; // Not a member of this DM
                         }
                    }

                    Message msg = new Message();
                    msg.setChannel(channel);
                    msg.setAuthor(author);
                    msg.setContent(content);
                    em.persist(msg);
                    em.flush();

                    // Broadcast to all sessions in this channel
                    String outgoing = Json.createObjectBuilder()
                            .add("type", "message")
                            .add("id", msg.getId().toString())
                            .add("author", Json.createObjectBuilder()
                                    .add("id", author.getId().toString())
                                    .add("username", author.getUsername())
                                    .add("displayName", author.getDisplayName() != null ? author.getDisplayName() : author.getUsername())
                                    .add("avatarUrl", author.getAvatarUrl() != null ? author.getAvatarUrl() : ""))
                            .add("content", content)
                            .add("createdAt", msg.getCreatedAt().toString())
                            .build()
                            .toString();

                    broadcast(channelId, outgoing);
                }
                case "typing" -> {
                    String typingMsg = Json.createObjectBuilder()
                            .add("type", "typing")
                            .add("userId", userId)
                            .add("username", username)
                            .build()
                            .toString();

                    // Broadcast to others (not self)
                    broadcastExcept(channelId, typingMsg, session);
                }
            }
        }
    }

    @OnClose
    public void onClose(Session session) {
        String channelId = (String) session.getUserProperties().get("channelId");

        if (channelId != null) {
            Set<Session> sessions = channelSessions.get(channelId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    channelSessions.remove(channelId);
                }
            }
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        onClose(session);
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
