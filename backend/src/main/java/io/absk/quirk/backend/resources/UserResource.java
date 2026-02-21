package io.absk.quirk.backend.resources;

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

@Path("users")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserResource {

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    public static class UserSearchDTO {
        public String id;
        public String username;
        public String displayName;
        public String avatarUrl;
        public String status;

        public static UserSearchDTO from(User u) {
            UserSearchDTO dto = new UserSearchDTO();
            dto.id = u.getId().toString();
            dto.username = u.getUsername();
            dto.displayName = u.getDisplayName() != null ? u.getDisplayName() : u.getUsername();
            dto.avatarUrl = u.getAvatarUrl();
            dto.status = u.getStatus();
            return dto;
        }
    }

    public static class UserProfileUpdateRequest {
        public String displayName;
        public String avatarUrl;
    }

    @GET
    @Path("search")
    public Response searchUsers(@QueryParam("q") String query, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");

        if (query == null || query.trim().length() < 2) {
            return Response.ok(List.of()).build(); // Require at least 2 chars
        }

        String searchPattern = "%" + query.trim().toLowerCase() + "%";

        List<UserSearchDTO> users = em.createQuery(
                "SELECT u FROM User u WHERE (LOWER(u.username) LIKE :q OR LOWER(u.displayName) LIKE :q) AND u.id != :userId ORDER BY u.username ASC", User.class)
                .setParameter("q", searchPattern)
                .setParameter("userId", userId)
                .setMaxResults(20) // Limit to top 20 matches
                .getResultList()
                .stream()
                .map(UserSearchDTO::from)
                .toList();

        return Response.ok(users).build();
    }

    @PUT
    @Path("me")
    @Transactional
    public Response updateMyProfile(UserProfileUpdateRequest req, @Context ContainerRequestContext ctx) {
        UUID userId = (UUID) ctx.getProperty("userId");
        if (userId == null) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }

        User user = em.find(User.class, userId);
        if (user == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        boolean updated = false;

        if (req.displayName != null && !req.displayName.equals(user.getDisplayName())) {
            user.setDisplayName(req.displayName);
            updated = true;
        }

        if (req.avatarUrl != null && !req.avatarUrl.equals(user.getAvatarUrl())) {
            user.setAvatarUrl(req.avatarUrl);
            updated = true;
        }

        if (updated) {
            em.persist(user); 
        }

        return Response.ok(UserSearchDTO.from(user)).build();
    }
}
