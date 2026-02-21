package io.absk.quirk.backend.resources;

import io.absk.quirk.backend.entities.Friendship;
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

@Path("friends")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class FriendResource {

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    // --- DTOs ---

    public static class FriendRequest {
        public String username; // Username of the user to send request to
    }

    public static class FriendDTO {
        public String id; // Friendship ID
        public String status;
        public String requesterId;
        public String addresseeId;
        // User details of the *other* person in the friendship
        public String userId;
        public String username;
        public String displayName;
        public String avatarUrl;
        public String userStatus;

        public static FriendDTO from(Friendship f, UUID currentUserId) {
            FriendDTO dto = new FriendDTO();
            dto.id = f.getId().toString();
            dto.status = f.getStatus().name();
            dto.requesterId = f.getRequester().getId().toString();
            dto.addresseeId = f.getAddressee().getId().toString();

            User otherUser = f.getRequester().getId().equals(currentUserId) ? f.getAddressee() : f.getRequester();
            dto.userId = otherUser.getId().toString();
            dto.username = otherUser.getUsername();
            dto.displayName = otherUser.getDisplayName() != null ? otherUser.getDisplayName() : otherUser.getUsername();
            dto.avatarUrl = otherUser.getAvatarUrl();
            dto.userStatus = otherUser.getStatus();
            return dto;
        }
    }

    // --- Endpoints ---

    /**
     * Get all friends (pending, accepted, blocked)
     */
    @GET
    public Response getFriends(@Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        List<FriendDTO> friends = em.createQuery(
                "SELECT f FROM Friendship f WHERE f.requester.id = :userId OR f.addressee.id = :userId", Friendship.class)
                .setParameter("userId", userId)
                .getResultList()
                .stream()
                .map(f -> FriendDTO.from(f, userId))
                .toList();

        return Response.ok(friends).build();
    }

    /**
     * Send a friend request
     */
    @POST
    @Path("request")
    @Transactional
    public Response sendRequest(FriendRequest req, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        if (req.username == null || req.username.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Username is required\"}")
                    .build();
        }

        User requester = em.find(User.class, userId);
        
        // Find addressee by username
        List<User> addressees = em.createQuery("SELECT u FROM User u WHERE u.username = :username", User.class)
                .setParameter("username", req.username.trim())
                .getResultList();
        
        if (addressees.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND)
                     .entity("{\"error\":\"User not found\"}")
                     .build();
        }
        User addressee = addressees.get(0);

        if (requester.getId().equals(addressee.getId())) {
             return Response.status(Response.Status.BAD_REQUEST)
                     .entity("{\"error\":\"You cannot send a friend request to yourself\"}")
                     .build();
        }

        // Check if friendship already exists
        List<Friendship> existing = em.createQuery(
            "SELECT f FROM Friendship f WHERE (f.requester.id = :rId AND f.addressee.id = :aId) OR (f.requester.id = :aId AND f.addressee.id = :rId)", Friendship.class)
            .setParameter("rId", requester.getId())
            .setParameter("aId", addressee.getId())
            .getResultList();

        if (!existing.isEmpty()) {
            Friendship current = existing.get(0);
            if (current.getStatus() == Friendship.FriendshipStatus.PENDING) {
                return Response.status(Response.Status.CONFLICT)
                     .entity("{\"error\":\"Friend request already pending\"}")
                     .build();
            } else if (current.getStatus() == Friendship.FriendshipStatus.ACCEPTED) {
                return Response.status(Response.Status.CONFLICT)
                     .entity("{\"error\":\"You are already friends\"}")
                     .build();
            } else {
                 return Response.status(Response.Status.FORBIDDEN)
                     .entity("{\"error\":\"Cannot send friend request\"}")
                     .build();
            }
        }

        Friendship friendship = new Friendship();
        friendship.setRequester(requester);
        friendship.setAddressee(addressee);
        friendship.setStatus(Friendship.FriendshipStatus.PENDING);
        em.persist(friendship);
        em.flush();

        return Response.status(Response.Status.CREATED)
                .entity(FriendDTO.from(friendship, userId))
                .build();
    }

    /**
     * Accept a friend request
     */
    @PUT
    @Path("{friendshipId}/accept")
    @Transactional
    public Response acceptRequest(@PathParam("friendshipId") UUID friendshipId, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");
        Friendship friendship = em.find(Friendship.class, friendshipId);

        if (friendship == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        // Only the addressee can accept the request
        if (!friendship.getAddressee().getId().equals(userId)) {
             return Response.status(Response.Status.FORBIDDEN)
                     .entity("{\"error\":\"You cannot accept this friend request\"}")
                     .build();
        }

        if (friendship.getStatus() != Friendship.FriendshipStatus.PENDING) {
             return Response.status(Response.Status.BAD_REQUEST)
                     .entity("{\"error\":\"Friend request is not pending\"}")
                     .build();
        }

        friendship.setStatus(Friendship.FriendshipStatus.ACCEPTED);
        em.merge(friendship);
        em.flush();

        return Response.ok(FriendDTO.from(friendship, userId)).build();
    }

    /**
     * Cancel, decline, or remove a friend
     */
    @DELETE
    @Path("{friendshipId}")
    @Transactional
    public Response removeFriend(@PathParam("friendshipId") UUID friendshipId, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");
        Friendship friendship = em.find(Friendship.class, friendshipId);

        if (friendship == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        if (!friendship.getRequester().getId().equals(userId) && !friendship.getAddressee().getId().equals(userId)) {
             return Response.status(Response.Status.FORBIDDEN).build();
        }

        em.remove(friendship);
        return Response.noContent().build();
    }
}
