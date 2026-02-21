package io.absk.quirk.backend.websocket;

import io.absk.quirk.backend.auth.JwtUtil;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.websocket.*;
import jakarta.websocket.server.ServerEndpoint;
import java.util.UUID;

/**
 * Global WebSocket gateway for presence, notifications, and other real-time events.
 * Connect: ws://host/ws/gateway?token={jwt}
 */
@ServerEndpoint(value = "/ws/gateway")
public class GatewayEndpoint {

    @Inject
    private JwtUtil jwtUtil;

    @Inject
    private PresenceManager presenceManager;

    @OnOpen
    public void onOpen(Session session) {
        String token = session.getRequestParameterMap().getOrDefault("token", java.util.List.of("")).get(0);
        var claims = jwtUtil.validateToken(token);
        if (claims == null) {
            try {
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Invalid token"));
            } catch (Exception e) { /* ignore */ }
            return;
        }

        String userId = claims.getSubject();
        session.getUserProperties().put("userId", userId);

        // Mark online and broadcast globally
        if (presenceManager.addSession(UUID.fromString(userId), session)) {
            broadcastPresence(userId, "ONLINE");
        }
    }

    @OnClose
    public void onClose(Session session) {
        String userId = (String) session.getUserProperties().get("userId");
        if (userId != null) {
            if (presenceManager.removeSession(UUID.fromString(userId), session)) {
                broadcastPresence(userId, "OFFLINE");
            }
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        onClose(session);
    }

    private void broadcastPresence(String userId, String status) {
        String msg = Json.createObjectBuilder()
                .add("type", "presence")
                .add("userId", userId)
                .add("status", status)
                .build()
                .toString();
        
        // Targeted broadcasting could be added here by filtering sessions
        // For now, we broadcast to all gateway sessions for simplicity
        for (Session s : presenceManager.getAllSessions()) {
            if (s.isOpen()) {
                s.getAsyncRemote().sendText(msg);
            }
        }
    }

    public void broadcastVoicePresence(String userId, String channelId) {
        var builder = Json.createObjectBuilder()
                .add("type", "voice-presence")
                .add("userId", userId);
        
        if (channelId != null) {
            builder.add("channelId", channelId);
        } else {
            builder.addNull("channelId");
        }
        
        String msg = builder.build().toString();

        for (Session s : presenceManager.getAllSessions()) {
            if (s.isOpen()) {
                s.getAsyncRemote().sendText(msg);
            }
        }
    }
}
