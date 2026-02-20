package io.absk.quirk.backend.auth;

import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;
import java.io.IOException;
import java.security.Principal;
import java.util.UUID;

/**
 * JAX-RS filter that validates JWT Bearer tokens on all requests.
 * Endpoints annotated with @PermitAll or under /auth/ are skipped.
 */
@Provider
@Priority(Priorities.AUTHENTICATION)
public class AuthFilter implements ContainerRequestFilter {

    @Inject
    private JwtUtil jwtUtil;

    @Override
    public void filter(ContainerRequestContext ctx) throws IOException {
        String path = ctx.getUriInfo().getPath();

        // Allow auth endpoints
        if (path.startsWith("auth/webauthn/") || path.equals("auth/register") || path.equals("auth/login")) {
            return;
        }

        // Allow the ping endpoint
        if (path.startsWith("jakartaee11")) {
            return;
        }

        String authHeader = ctx.getHeaderString("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            ctx.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                    .entity("{\"error\":\"Missing or invalid Authorization header\"}")
                    .build());
            return;
        }

        String token = authHeader.substring(7);
        JWTClaimsSet claims = jwtUtil.validateToken(token);
        if (claims == null) {
            ctx.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                    .entity("{\"error\":\"Invalid or expired token\"}")
                    .build());
            return;
        }

        // Set security context so endpoints can access the authenticated user
        final UUID userId = UUID.fromString(claims.getSubject());
        final String username;
        try {
            username = claims.getStringClaim("username");
        } catch (Exception e) {
            ctx.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                    .entity("{\"error\":\"Malformed token claims\"}")
                    .build());
            return;
        }

        ctx.setSecurityContext(new SecurityContext() {
            @Override
            public Principal getUserPrincipal() {
                return () -> userId.toString();
            }

            @Override
            public boolean isUserInRole(String role) {
                return false;
            }

            @Override
            public boolean isSecure() {
                return ctx.getSecurityContext().isSecure();
            }

            @Override
            public String getAuthenticationScheme() {
                return "Bearer";
            }
        });

        // Store userId for easy access in resources
        ctx.setProperty("userId", userId);
        ctx.setProperty("username", username);
    }
}
