package io.absk.quirk.backend.entities;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "server_members")
@IdClass(ServerMember.ServerMemberId.class)
public class ServerMember {

    public enum Role {
        OWNER, ADMIN, MEMBER
    }

    public static class ServerMemberId implements Serializable {
        private UUID server;
        private UUID user;

        public ServerMemberId() {}

        public ServerMemberId(UUID server, UUID user) {
            this.server = server;
            this.user = user;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ServerMemberId that)) return false;
            return Objects.equals(server, that.server) && Objects.equals(user, that.user);
        }

        @Override
        public int hashCode() {
            return Objects.hash(server, user);
        }
    }

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "server_id", nullable = false, columnDefinition = "uuid")
    private Server server;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, columnDefinition = "uuid")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role = Role.MEMBER;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @PrePersist
    protected void onCreate() {
        this.joinedAt = Instant.now();
    }

    // --- Getters and setters ---

    public Server getServer() { return server; }
    public void setServer(Server server) { this.server = server; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public Instant getJoinedAt() { return joinedAt; }
}
