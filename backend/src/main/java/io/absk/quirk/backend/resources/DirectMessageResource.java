package io.absk.quirk.backend.resources;

import io.absk.quirk.backend.entities.Channel;
import io.absk.quirk.backend.entities.User;
import io.absk.quirk.backend.resources.ChannelResource.ChannelDTO;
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
import java.util.Set;
import java.util.HashSet;
import java.util.stream.Collectors;

@Path("dms")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class DirectMessageResource {

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    public static class CreateDMRequest {
        public String recipientId;
    }

    public static class DMChannelDTO extends ChannelDTO {
        // Includes the users in this DM
        public List<UserDTO> members;

        public static DMChannelDTO from(Channel c) {
            DMChannelDTO dto = new DMChannelDTO();
            dto.id = c.getId().toString();
            dto.serverId = null;
            dto.name = c.getName();
            dto.type = c.getType().name();
            dto.position = c.getPosition();
            dto.createdAt = c.getCreatedAt().toString();
            
            if (c.getMembers() != null) {
                dto.members = c.getMembers().stream().map(UserDTO::from).collect(Collectors.toList());
            }
            return dto;
        }
    }

    public static class UserDTO {
        public String id;
        public String username;
        public String displayName;
        public String avatarUrl;

        public static UserDTO from(User u) {
            UserDTO dto = new UserDTO();
            dto.id = u.getId().toString();
            dto.username = u.getUsername();
            dto.displayName = u.getDisplayName() != null ? u.getDisplayName() : u.getUsername();
            dto.avatarUrl = u.getAvatarUrl();
            return dto;
        }
    }

    /**
     * Get all DM channels for the current user
     */
    @GET
    public Response getDMs(@Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");
        User user = em.find(User.class, userId);

        if (user == null) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }

        List<Channel> channels = em.createQuery(
                "SELECT c FROM Channel c JOIN c.members m WHERE c.type = :dmType AND m.id = :userId", Channel.class)
                .setParameter("dmType", Channel.ChannelType.DM)
                .setParameter("userId", userId)
                .getResultList();
                
        List<DMChannelDTO> dms = channels.stream()
                .map(DMChannelDTO::from)
                .toList();

        return Response.ok(dms).build();
    }

    /**
     * Create or retrieve an existing DM channel with a specific user
     */
    @POST
    @Transactional
    public Response createDM(CreateDMRequest req, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        if (req.recipientId == null || req.recipientId.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Recipient ID is required\"}")
                    .build();
        }

        UUID recipientId;
        try {
             recipientId = UUID.fromString(req.recipientId);
        } catch (IllegalArgumentException e) {
             return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Invalid Recipient ID\"}")
                    .build();
        }

        if (userId.equals(recipientId)) {
             return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Cannot create a DM with yourself\"}")
                    .build();
        }

        User currentUser = em.find(User.class, userId);
        User recipient = em.find(User.class, recipientId);

        if (recipient == null) {
            return Response.status(Response.Status.NOT_FOUND)
                     .entity("{\"error\":\"Recipient not found\"}")
                     .build();
        }

        // Check if a DM already exists between these exactly two users
        // This is a slightly complex query for ManyToMany. Let's do it simply by checking all DMs the user is in.
        List<Channel> userDMs = em.createQuery(
             "SELECT c FROM Channel c JOIN c.members m WHERE c.type = :dmType AND m.id = :userId", Channel.class)
             .setParameter("dmType", Channel.ChannelType.DM)
             .setParameter("userId", userId)
             .getResultList();

        for (Channel c : userDMs) {
             Set<User> members = c.getMembers();
             if (members.size() == 2 && members.stream().anyMatch(u -> u.getId().equals(recipientId))) {
                  // Found existing DM
                  return Response.ok(DMChannelDTO.from(c)).build();
             }
        }

        // Create new DM Channel
        Channel dmChannel = new Channel();
        dmChannel.setType(Channel.ChannelType.DM);
        dmChannel.setName(recipient.getUsername() + ", " + currentUser.getUsername()); // Default logical name
        dmChannel.setServer(null);
        dmChannel.setPosition(0);
        
        Set<User> dmMemb = new HashSet<>();
        dmMemb.add(currentUser);
        dmMemb.add(recipient);
        dmChannel.setMembers(dmMemb);

        em.persist(dmChannel);
        em.flush();

        return Response.status(Response.Status.CREATED).entity(DMChannelDTO.from(dmChannel)).build();
    }
}
