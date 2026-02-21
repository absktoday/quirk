package io.absk.quirk.backend.resources;

import io.absk.quirk.backend.entities.Message;
import io.absk.quirk.backend.entities.Channel;
import io.absk.quirk.backend.entities.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.UUID;

@Path("channels/{channelId}/messages")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class MessageResource {

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    // --- DTOs ---

    public static class MessageDTO {
        public String id;
        public String channelId;
        public AuthorDTO author;
        public String content;
        public String createdAt;
        public String editedAt;

        public static class AuthorDTO {
            public String id;
            public String username;
            public String displayName;
            public String avatarUrl;
        }

        public static MessageDTO from(Message m) {
            MessageDTO dto = new MessageDTO();
            dto.id = m.getId().toString();
            dto.channelId = m.getChannel().getId().toString();
            dto.content = m.getContent();
            dto.createdAt = m.getCreatedAt().toString();
            dto.editedAt = m.getEditedAt() != null ? m.getEditedAt().toString() : null;

            AuthorDTO author = new AuthorDTO();
            author.id = m.getAuthor().getId().toString();
            author.username = m.getAuthor().getUsername();
            author.displayName = m.getAuthor().getDisplayName();
            author.avatarUrl = m.getAuthor().getAvatarUrl();
            dto.author = author;

            return dto;
        }
    }

    public static class SendMessageRequest {
        public String content;
    }

    // --- Endpoints ---

    /**
     * Get message history for a channel (cursor-based pagination, newest first).
     */
    @GET
    public Response getMessages(@PathParam("channelId") UUID channelId,
                                @QueryParam("before") UUID beforeId,
                                @QueryParam("limit") @DefaultValue("50") int limit,
                                @Context ContainerRequestContext ctx) {
        if (limit > 100) limit = 100;

        UUID userId = (UUID) ctx.getProperty("userId");
        Channel channel = em.find(Channel.class, channelId);
        
        if (channel == null) {
             return Response.status(Response.Status.NOT_FOUND).build();
        }

        // Security check
        if (channel.getType() == Channel.ChannelType.DM) {
             if (channel.getMembers() == null || channel.getMembers().stream().noneMatch(u -> u.getId().equals(userId))) {
                  return Response.status(Response.Status.FORBIDDEN).build();
             }
        } else {
             if (!isMember(channel.getServer().getId(), userId)) {
                 return Response.status(Response.Status.FORBIDDEN)
                         .entity("{\"error\":\"You are not a member of this server\"}")
                         .build();
             }
        }

        List<MessageDTO> messages;
        if (beforeId != null) {
            Message cursor = em.find(Message.class, beforeId);
            if (cursor == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("{\"error\":\"Invalid cursor\"}")
                        .build();
            }
            messages = em.createQuery(
                    "SELECT m FROM Message m JOIN FETCH m.author WHERE m.channel.id = :channelId AND m.createdAt < :before ORDER BY m.createdAt DESC",
                    Message.class)
                    .setParameter("channelId", channelId)
                    .setParameter("before", cursor.getCreatedAt())
                    .setMaxResults(limit)
                    .getResultList()
                    .stream()
                    .map(MessageDTO::from)
                    .toList();
        } else {
            messages = em.createQuery(
                    "SELECT m FROM Message m JOIN FETCH m.author WHERE m.channel.id = :channelId ORDER BY m.createdAt DESC",
                    Message.class)
                    .setParameter("channelId", channelId)
                    .setMaxResults(limit)
                    .getResultList()
                    .stream()
                    .map(MessageDTO::from)
                    .toList();
        }

        return Response.ok(messages).build();
    }

    /**
     * Send a message to a channel (via REST — WebSocket is the primary method).
     */
    @POST
    @Transactional
    public Response sendMessage(@PathParam("channelId") UUID channelId,
                                SendMessageRequest req,
                                @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        if (req.content == null || req.content.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Message content is required\"}")
                    .build();
        }

        Channel channel = em.find(Channel.class, channelId);
        if (channel == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        // Security Check
        if (channel.getType() == Channel.ChannelType.DM) {
             if (channel.getMembers() == null || channel.getMembers().stream().noneMatch(u -> u.getId().equals(userId))) {
                  return Response.status(Response.Status.FORBIDDEN).build();
             }
        } else {
             if (!isMember(channel.getServer().getId(), userId)) {
                 return Response.status(Response.Status.FORBIDDEN)
                         .entity("{\"error\":\"You are not a member of this server\"}")
                         .build();
             }
        }

        User user = em.find(User.class, userId);

        Message message = new Message();
        message.setChannel(channel);
        message.setAuthor(user);
        message.setContent(req.content.trim());
        em.persist(message);
        em.flush();

        return Response.status(Response.Status.CREATED)
                .entity(MessageDTO.from(message))
                .build();
    }

    private boolean isMember(UUID serverId, UUID userId) {
        try {
            return em.createQuery(
                    "SELECT sm FROM ServerMember sm WHERE sm.server.id = :serverId AND sm.user.id = :userId",
                    io.absk.quirk.backend.entities.ServerMember.class)
                    .setParameter("serverId", serverId)
                    .setParameter("userId", userId)
                    .getSingleResult() != null;
        } catch (Exception e) {
            return false;
        }
    }
}
