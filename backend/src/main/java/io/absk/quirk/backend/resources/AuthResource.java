package io.absk.quirk.backend.resources;

import io.absk.quirk.backend.auth.JwtUtil;
import io.absk.quirk.backend.auth.PasswordUtil;
import io.absk.quirk.backend.entities.User;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.util.UUID;

@Path("auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    @Inject
    private JwtUtil jwtUtil;

    // --- DTOs ---

    public static class RegisterRequest {
        public String username;
        public String email;
        public String password;
    }

    public static class LoginRequest {
        public String email;
        public String password;
    }

    public static class AuthResponse {
        public String token;
        public UserDTO user;

        public AuthResponse(String token, UserDTO user) {
            this.token = token;
            this.user = user;
        }
    }

    public static class UserDTO {
        public String id;
        public String username;
        public String email;
        public String displayName;
        public String avatarUrl;
        public String status;

        public static UserDTO from(User u) {
            UserDTO dto = new UserDTO();
            dto.id = u.getId().toString();
            dto.username = u.getUsername();
            dto.email = u.getEmail();
            dto.displayName = u.getDisplayName();
            dto.avatarUrl = u.getAvatarUrl();
            dto.status = u.getStatus();
            return dto;
        }
    }

    // --- Endpoints ---

    @POST
    @Path("register")
    @Transactional
    public Response register(RegisterRequest req) {
        if (req.username == null || req.email == null || req.password == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"username, email, and password are required\"}")
                    .build();
        }

        if (req.username.length() < 3 || req.username.length() > 32) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Username must be 3-32 characters\"}")
                    .build();
        }

        if (req.password.length() < 6) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"Password must be at least 6 characters\"}")
                    .build();
        }

        // Check uniqueness
        Long existingCount = em.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.username = :username OR u.email = :email", Long.class)
                .setParameter("username", req.username)
                .setParameter("email", req.email)
                .getSingleResult();

        if (existingCount > 0) {
            return Response.status(Response.Status.CONFLICT)
                    .entity("{\"error\":\"Username or email already taken\"}")
                    .build();
        }

        User user = new User();
        user.setUsername(req.username);
        user.setEmail(req.email);
        user.setPasswordHash(PasswordUtil.hash(req.password));
        em.persist(user);
        em.flush();

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());
        return Response.status(Response.Status.CREATED)
                .entity(new AuthResponse(token, UserDTO.from(user)))
                .build();
    }

    @POST
    @Path("login")
    public Response login(LoginRequest req) {
        if (req.email == null || req.password == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"email and password are required\"}")
                    .build();
        }

        User user;
        try {
            user = em.createQuery("SELECT u FROM User u WHERE u.email = :email", User.class)
                    .setParameter("email", req.email)
                    .getSingleResult();
        } catch (NoResultException e) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity("{\"error\":\"Invalid credentials\"}")
                    .build();
        }

        if (!PasswordUtil.verify(req.password, user.getPasswordHash())) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity("{\"error\":\"Invalid credentials\"}")
                    .build();
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());
        return Response.ok(new AuthResponse(token, UserDTO.from(user))).build();
    }

    @GET
    @Path("me")
    public Response me(@Context SecurityContext sc) {
        if (sc.getUserPrincipal() == null) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }

        UUID userId = UUID.fromString(sc.getUserPrincipal().getName());
        User user = em.find(User.class, userId);
        if (user == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        return Response.ok(UserDTO.from(user)).build();
    }
}
