package io.absk.quirk.backend.websocket;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.websocket.Session;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@ApplicationScoped
public class PresenceManager {

    // userId -> set of active sessions
    private final Map<UUID, Set<Session>> userSessions = new ConcurrentHashMap<>();

    // userId -> voiceChannelId
    private final Map<UUID, String> voiceChannels = new ConcurrentHashMap<>();

    /**
     * Records a new session for a user.
     * @return true if this is the user's first session (they just went ONLINE).
     */
    public boolean addSession(UUID userId, Session session) {
        Set<Session> sessions = userSessions.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>());
        boolean added = sessions.add(session);
        return added && sessions.size() == 1;
    }

    /**
     * Records the closing of a session for a user.
     * @return true if this was the user's last session (they just went OFFLINE).
     */
    public boolean removeSession(UUID userId, Session session) {
        Set<Session> sessions = userSessions.get(userId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) {
                userSessions.remove(userId);
                return true;
            }
        }
        return false;
    }

    public boolean isOnline(UUID userId) {
        Set<Session> sessions = userSessions.get(userId);
        return sessions != null && !sessions.isEmpty();
    }

    public String getStatus(UUID userId) {
        return isOnline(userId) ? "ONLINE" : "OFFLINE";
    }

    public Set<Session> getAllSessions() {
        Set<Session> all = new CopyOnWriteArraySet<>();
        userSessions.values().forEach(all::addAll);
        return all;
    }

    public void setVoiceChannel(UUID userId, String channelId) {
        if (channelId == null) {
            voiceChannels.remove(userId);
        } else {
            voiceChannels.put(userId, channelId);
        }
    }

    public String getVoiceChannel(UUID userId) {
        return voiceChannels.get(userId);
    }
}
