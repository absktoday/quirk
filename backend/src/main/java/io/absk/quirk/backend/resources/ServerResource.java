package io.absk.quirk.backend.resources;

import io.absk.quirk.backend.entities.Channel;
import io.absk.quirk.backend.entities.Server;
import io.absk.quirk.backend.entities.ServerMember;
import io.absk.quirk.backend.entities.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.UUID;

@Path("servers")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ServerResource {

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    // --- DTOs ---

    public static class CreateServerRequest {
        public String name;
    }

    public static class ServerDTO {
        public String id;
        public String name;
        public String iconUrl;
        public String ownerId;
        public String inviteCode;
        public int memberCount;
        public String createdAt;

        public static ServerDTO from(Server s, int memberCount) {
            ServerDTO dto = new ServerDTO();
            dto.id = s.getId().toString();
            dto.name = s.getName();
            dto.iconUrl = s.getIconUrl();
            dto.ownerId = s.getOwner().getId().toString();
            dto.inviteCode = s.getInviteCode();
            dto.memberCount = memberCount;
            dto.createdAt = s.getCreatedAt().toString();
            return dto;
        }
    }

    public static class ServerListDTO {
        public String id;
        public String name;
        public String iconUrl;

        public static ServerListDTO from(Server s) {
            ServerListDTO dto = new ServerListDTO();
            dto.id = s.getId().toString();
            dto.name = s.getName();
            dto.iconUrl = s.getIconUrl();
            return dto;
        }
    }

    // --- Endpoints ---

    /**
     * List all servers the current user is a member of.
     */
    @GET
    public Response listMyServers(@Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        List<ServerListDTO> servers = em.createQuery(
                "SELECT sm.server FROM ServerMember sm WHERE sm.user.id = :userId", Server.class)
                .setParameter("userId", userId)
                .getResultList()
                .stream()
                .map(ServerListDTO::from)
                .toList();

        return Response.ok(servers).build();
    }

    /**
     * Create a new server. The creator becomes the OWNER.
     */
    @POST
    @Transactional
    public Response createServer(CreateServerRequest req, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        if (req.name == null || req.name.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Server name is required\"}")
                    .build();
        }

        User user = em.find(User.class, userId);

        Server server = new Server();
        server.setName(req.name.trim());
        server.setOwner(user);
        em.persist(server);

        // Add creator as OWNER member
        ServerMember member = new ServerMember();
        member.setServer(server);
        member.setUser(user);
        member.setRole(ServerMember.Role.OWNER);
        em.persist(member);

        // Create default #general text channel
        Channel general = new Channel();
        general.setServer(server);
        general.setName("general");
        general.setType(Channel.ChannelType.TEXT);
        general.setPosition(0);
        em.persist(general);

        // Create default General voice channel
        Channel voice = new Channel();
        voice.setServer(server);
        voice.setName("General");
        voice.setType(Channel.ChannelType.VOICE);
        voice.setPosition(1);
        em.persist(voice);

        em.flush();

        return Response.status(Response.Status.CREATED)
                .entity(ServerDTO.from(server, 1))
                .build();
    }

    /**
     * Get a server by ID (must be a member).
     */
    @GET
    @Path("{serverId}")
    public Response getServer(@PathParam("serverId") UUID serverId, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        Server server = em.find(Server.class, serverId);
        if (server == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        // Verify membership
        if (!isMember(serverId, userId)) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity("{\"error\":\"You are not a member of this server\"}")
                    .build();
        }

        int memberCount = em.createQuery(
                "SELECT COUNT(sm) FROM ServerMember sm WHERE sm.server.id = :serverId", Long.class)
                .setParameter("serverId", serverId)
                .getSingleResult()
                .intValue();

        return Response.ok(ServerDTO.from(server, memberCount)).build();
    }

    /**
     * Join a server via invite code.
     */
    @POST
    @Path("join/{inviteCode}")
    @Transactional
    public Response joinServer(@PathParam("inviteCode") String inviteCode, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        Server server;
        try {
            server = em.createQuery("SELECT s FROM Server s WHERE s.inviteCode = :code", Server.class)
                    .setParameter("code", inviteCode)
                    .getSingleResult();
        } catch (NoResultException e) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity("{\"error\":\"Invalid invite code\"}")
                    .build();
        }

        // Check if already a member
        if (isMember(server.getId(), userId)) {
            return Response.ok(ServerDTO.from(server, 0))
                    .entity("{\"error\":\"Already a member\"}")
                    .build();
        }

        User user = em.find(User.class, userId);
        ServerMember member = new ServerMember();
        member.setServer(server);
        member.setUser(user);
        member.setRole(ServerMember.Role.MEMBER);
        em.persist(member);

        return Response.ok(ServerDTO.from(server, 0)).build();
    }

    private boolean isMember(UUID serverId, UUID userId) {
        Long count = em.createQuery(
                "SELECT COUNT(sm) FROM ServerMember sm WHERE sm.server.id = :serverId AND sm.user.id = :userId", Long.class)
                .setParameter("serverId", serverId)
                .setParameter("userId", userId)
                .getSingleResult();
        return count > 0;
    }
}
