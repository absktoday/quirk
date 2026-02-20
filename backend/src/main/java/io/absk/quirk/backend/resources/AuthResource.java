package io.absk.quirk.backend.resources;

import com.yubico.webauthn.*;
import com.yubico.webauthn.data.*;
import io.absk.quirk.backend.auth.JwtUtil;
import io.absk.quirk.backend.auth.WebAuthnCredentialRepository;
import io.absk.quirk.backend.entities.User;
import io.absk.quirk.backend.entities.UserCredential;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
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
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Path("auth")
@ApplicationScoped
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    @Inject
    private JwtUtil jwtUtil;

    @Inject
    private WebAuthnCredentialRepository credentialRepository;

    private RelyingParty relyingParty;

    private final Map<String, String> registerRequestCache = new ConcurrentHashMap<>();
    private final Map<String, String> loginRequestCache = new ConcurrentHashMap<>();
    private final Map<String, RegisterRequest> pendingUserDetails = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        String rpId = System.getenv("WEBAUTHN_RP_ID");
        if (rpId == null || rpId.isBlank()) {
            rpId = System.getProperty("quirk.webauthn.rp.id", "localhost");
        }

        String rpName = System.getenv("WEBAUTHN_RP_NAME");
        if (rpName == null || rpName.isBlank()) {
            rpName = System.getProperty("quirk.webauthn.rp.name", "Quirk");
        }

        String rpOrigin = System.getenv("WEBAUTHN_RP_ORIGIN");
        if (rpOrigin == null || rpOrigin.isBlank()) {
            rpOrigin = System.getProperty("quirk.webauthn.rp.origin", "http://localhost:5173");
        }

        RelyingPartyIdentity rpIdentity = RelyingPartyIdentity.builder()
                .id(rpId)
                .name(rpName)
                .build();

        this.relyingParty = RelyingParty.builder()
                .identity(rpIdentity)
                .credentialRepository(credentialRepository)
                .origins(Collections.singleton(rpOrigin))
                .build();
    }

    // --- DTOs ---
    public static class RegisterRequest {

        public String username;
        public String email;
    }

    public static class LoginRequest {

        public String email;
    }

    public static class WebAuthnClientResponse {

        public String identifier; // username or email
        public String responseJson;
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

    // --- WEBAUTHN ENDPOINTS ---
    @POST
    @Path("webauthn/register/options")
    public Response registerOptions(RegisterRequest req) {
        if (req.username == null || req.email == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\":\"username and email required\"}").build();
        }

        Long existingCount = em.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.username = :u OR u.email = :e", Long.class)
                .setParameter("u", req.username)
                .setParameter("e", req.email)
                .getSingleResult();

        if (existingCount > 0) {
            return Response.status(Response.Status.CONFLICT)
                    .entity("{\"error\":\"Username or email already taken\"}").build();
        }

        byte[] userHandle = UUID.randomUUID().toString().getBytes();

        try {
            PublicKeyCredentialCreationOptions request = relyingParty.startRegistration(StartRegistrationOptions.builder()
                    .user(UserIdentity.builder()
                            .name(req.username)
                            .displayName(req.username)
                            .id(new ByteArray(userHandle))
                            .build())
                    .authenticatorSelection(AuthenticatorSelectionCriteria.builder()
                            .residentKey(ResidentKeyRequirement.REQUIRED)
                            .build())
                    .build());

            pendingUserDetails.put(req.username, req);
            registerRequestCache.put(req.username, request.toJson());

            return Response.ok(request.toCredentialsCreateJson()).build();
        } catch (Exception e) {
            return Response.serverError().entity("{\"error\":\"Failed to generate options\"}").build();
        }
    }

    @POST
    @Path("webauthn/register")
    @Transactional
    public Response registerFinish(WebAuthnClientResponse req) {
        if (req.identifier == null || req.responseJson == null) {
            return Response.status(400).entity("{\"error\":\"Invalid request\"}").build();
        }

        String requestJson = registerRequestCache.remove(req.identifier);
        RegisterRequest userDetails = pendingUserDetails.remove(req.identifier);

        if (requestJson == null || userDetails == null) {
            return Response.status(400).entity("{\"error\":\"Session expired or invalid\"}").build();
        }

        try {
            PublicKeyCredentialCreationOptions request = PublicKeyCredentialCreationOptions.fromJson(requestJson);
            PublicKeyCredential<AuthenticatorAttestationResponse, ClientRegistrationExtensionOutputs> pkc
                    = PublicKeyCredential.parseRegistrationResponseJson(req.responseJson);

            RegistrationResult result = relyingParty.finishRegistration(FinishRegistrationOptions.builder()
                    .request(request)
                    .response(pkc)
                    .build());

            User user = new User();
            user.setId(UUID.fromString(new String(request.getUser().getId().getBytes())));
            user.setUsername(userDetails.username);
            user.setEmail(userDetails.email);
            em.persist(user);

            UserCredential cred = new UserCredential();
            cred.setCredentialId(result.getKeyId().getId().getBytes());
            cred.setPublicKeyCose(result.getPublicKeyCose().getBytes());
            cred.setUserHandle(request.getUser().getId().getBytes());
            cred.setSignatureCount(result.getSignatureCount());
            cred.setUser(user);
            em.persist(cred);

            em.flush();

            String token = jwtUtil.generateToken(user.getId(), user.getUsername());
            return Response.status(Response.Status.CREATED)
                    .entity(new AuthResponse(token, UserDTO.from(user)))
                    .build();

        } catch (Exception e) {
            e.printStackTrace();
            return Response.status(400).entity("{\"error\":\"Failed to verify registration\"}").build();
        }
    }

    @POST
    @Path("webauthn/login/options")
    public Response loginOptions(LoginRequest req) {
        try {
            AssertionRequest request;
            String cacheKey;
            
            if (req.email == null || req.email.isBlank()) {
                // Conditional UI / Discoverable Credentials - no username known yet
                request = relyingParty.startAssertion(StartAssertionOptions.builder().build());
                // Use the challenge as the cache key since we don't know the user identifier yet
                cacheKey = request.getPublicKeyCredentialRequestOptions().getChallenge().getBase64Url();
            } else {
                User user = em.createQuery("SELECT u FROM User u WHERE u.email = :e", User.class)
                        .setParameter("e", req.email)
                        .getSingleResult();

                request = relyingParty.startAssertion(StartAssertionOptions.builder()
                        .username(user.getUsername())
                        .build());
                cacheKey = req.email;
            }

            loginRequestCache.put(cacheKey, request.toJson());
            return Response.ok(request.toCredentialsGetJson()).build();

        } catch (NoResultException e) {
            return Response.status(404).entity("{\"error\":\"User not found\"}").build();
        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError().entity("{\"error\":\"Failed to generate options\"}").build();
        }
    }

    @POST
    @Path("webauthn/login")
    @Transactional
    public Response loginFinish(WebAuthnClientResponse req) {
        if (req.identifier == null || req.responseJson == null) {
            return Response.status(400).entity("{\"error\":\"Invalid request\"}").build();
        }

        String requestJson = loginRequestCache.remove(req.identifier);
        if (requestJson == null) {
            return Response.status(400).entity("{\"error\":\"Session expired or invalid\"}").build();
        }

        try {
            AssertionRequest request = AssertionRequest.fromJson(requestJson);
            PublicKeyCredential<AuthenticatorAssertionResponse, ClientAssertionExtensionOutputs> pkc
                    = PublicKeyCredential.parseAssertionResponseJson(req.responseJson);

            AssertionResult result = relyingParty.finishAssertion(FinishAssertionOptions.builder()
                    .request(request)
                    .response(pkc)
                    .build());

            if (result.isSuccess()) {
                String expectedUsername = request.getUsername().orElse(null);
                if (expectedUsername == null) {
                    expectedUsername = credentialRepository.getUsernameForUserHandle(result.getCredential().getUserHandle()).orElse(null);
                }

                User user = em.createQuery("SELECT u FROM User u WHERE u.username = :u", User.class)
                        .setParameter("u", expectedUsername)
                        .getSingleResult();

                // Update signature count
                UserCredential cred = em.createQuery("SELECT c FROM UserCredential c WHERE c.credentialId = :cid", UserCredential.class)
                        .setParameter("cid", result.getCredential().getCredentialId().getBytes())
                        .getSingleResult();
                cred.setSignatureCount(result.getSignatureCount());
                em.merge(cred);

                String token = jwtUtil.generateToken(user.getId(), user.getUsername());
                return Response.ok(new AuthResponse(token, UserDTO.from(user))).build();
            } else {
                return Response.status(401).entity("{\"error\":\"Assertion failed\"}").build();
            }

        } catch (Exception e) {
            e.printStackTrace();
            return Response.status(401).entity("{\"error\":\"Invalid assertion\"}").build();
        }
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
