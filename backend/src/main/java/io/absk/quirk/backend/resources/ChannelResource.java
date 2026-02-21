package io.absk.quirk.backend.resources;

import io.absk.quirk.backend.entities.Channel;
import io.absk.quirk.backend.entities.ServerMember;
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

@Path("servers/{serverId}/channels")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ChannelResource {

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    // --- DTOs ---

    public static class CreateChannelRequest {
        public String name;
        public String type; // "TEXT" or "VOICE"
    }

    public static class RenameChannelRequest {
        public String name;
    }

    public static class ChannelDTO {
        public String id;
        public String serverId;
        public String name;
        public String type;
        public int position;
        public String createdAt;

        public static ChannelDTO from(Channel c) {
            ChannelDTO dto = new ChannelDTO();
            dto.id = c.getId().toString();
            dto.serverId = c.getServer() != null ? c.getServer().getId().toString() : null;
            dto.name = c.getName();
            dto.type = c.getType().name();
            dto.position = c.getPosition();
            dto.createdAt = c.getCreatedAt().toString();
            return dto;
        }
    }

    // --- Endpoints ---

    /**
     * List all channels in a server.
     */
    @GET
    public Response listChannels(@PathParam("serverId") UUID serverId, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        if (!isMember(serverId, userId)) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity("{\"error\":\"You are not a member of this server\"}")
                    .build();
        }

        List<ChannelDTO> channels = em.createQuery(
                "SELECT c FROM Channel c WHERE c.server.id = :serverId ORDER BY c.position", Channel.class)
                .setParameter("serverId", serverId)
                .getResultList()
                .stream()
                .map(ChannelDTO::from)
                .toList();

        return Response.ok(channels).build();
    }

    /**
     * Create a new channel in a server (admin/owner only).
     */
    @POST
    @Transactional
    public Response createChannel(@PathParam("serverId") UUID serverId,
                                  CreateChannelRequest req,
                                  @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        if (req.name == null || req.name.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Channel name is required\"}")
                    .build();
        }

        // Check membership and role
        ServerMember member = getMember(serverId, userId);
        if (member == null) {
            return Response.status(Response.Status.FORBIDDEN).build();
        }

        if (member.getRole() == ServerMember.Role.MEMBER) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity("{\"error\":\"Only admins and owners can create channels\"}")
                    .build();
        }

        // Get next position
        int nextPos = em.createQuery(
                "SELECT COALESCE(MAX(c.position), -1) + 1 FROM Channel c WHERE c.server.id = :serverId", Integer.class)
                .setParameter("serverId", serverId)
                .getSingleResult();

        Channel channel = new Channel();
        channel.setServer(em.getReference(io.absk.quirk.backend.entities.Server.class, serverId));
        channel.setName(req.name.trim());
        channel.setType(req.type != null && req.type.equalsIgnoreCase("VOICE")
                ? Channel.ChannelType.VOICE : Channel.ChannelType.TEXT);
        channel.setPosition(nextPos);
        em.persist(channel);
        em.flush();

        return Response.status(Response.Status.CREATED)
                .entity(ChannelDTO.from(channel))
                .build();
    }

    /**
     * Delete a channel (admin/owner only).
     */
    @DELETE
    @Path("{channelId}")
    @Transactional
    public Response deleteChannel(@PathParam("serverId") UUID serverId,
                                  @PathParam("channelId") UUID channelId,
                                  @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        ServerMember member = getMember(serverId, userId);
        if (member == null || member.getRole() == ServerMember.Role.MEMBER) {
            return Response.status(Response.Status.FORBIDDEN).build();
        }

        Channel channel = em.find(Channel.class, channelId);
        if (channel == null || !channel.getServer().getId().equals(serverId)) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        em.remove(channel);
        return Response.noContent().build();
    }

    /**
     * Rename a channel (admin/owner only).
     */
    @PUT
    @Path("{channelId}")
    @Transactional
    public Response renameChannel(@PathParam("serverId") UUID serverId,
                                  @PathParam("channelId") UUID channelId,
                                  RenameChannelRequest req,
                                  @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        if (req.name == null || req.name.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Channel name is required\"}")
                    .build();
        }

        ServerMember member = getMember(serverId, userId);
        if (member == null || member.getRole() == ServerMember.Role.MEMBER) {
            return Response.status(Response.Status.FORBIDDEN).build();
        }

        Channel channel = em.find(Channel.class, channelId);
        if (channel == null || !channel.getServer().getId().equals(serverId)) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        channel.setName(req.name.trim());
        em.merge(channel);
        em.flush();

        return Response.ok(ChannelDTO.from(channel)).build();
    }

    // --- Helpers ---

    private boolean isMember(UUID serverId, UUID userId) {
        return getMember(serverId, userId) != null;
    }

    private ServerMember getMember(UUID serverId, UUID userId) {
        try {
            return em.createQuery(
                    "SELECT sm FROM ServerMember sm WHERE sm.server.id = :serverId AND sm.user.id = :userId",
                    ServerMember.class)
                    .setParameter("serverId", serverId)
                    .setParameter("userId", userId)
                    .getSingleResult();
        } catch (Exception e) {
            return null;
        }
    }
}
