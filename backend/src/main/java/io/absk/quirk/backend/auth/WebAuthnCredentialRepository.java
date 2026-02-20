package io.absk.quirk.backend.auth;

import com.yubico.webauthn.CredentialRepository;
import com.yubico.webauthn.RegisteredCredential;
import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.data.PublicKeyCredentialDescriptor;
import io.absk.quirk.backend.entities.User;
import io.absk.quirk.backend.entities.UserCredential;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@ApplicationScoped
public class WebAuthnCredentialRepository implements CredentialRepository {

    @PersistenceContext(unitName = "quirkPU")
    private EntityManager em;

    @Override
    @Transactional
    public Set<PublicKeyCredentialDescriptor> getCredentialIdsForUsername(String username) {
        try {
            User user = em.createQuery("SELECT u FROM User u WHERE u.username = :username", User.class)
                    .setParameter("username", username)
                    .getSingleResult();
            return user.getCredentials().stream()
                    .map(c -> PublicKeyCredentialDescriptor.builder()
                            .id(new ByteArray(c.getCredentialId()))
                            .build())
                    .collect(Collectors.toSet());
        } catch (NoResultException e) {
            return Set.of();
        }
    }

    @Override
    @Transactional
    public Optional<ByteArray> getUserHandleForUsername(String username) {
        try {
            User user = em.createQuery("SELECT u FROM User u WHERE u.username = :username", User.class)
                    .setParameter("username", username)
                    .getSingleResult();
            
            java.util.List<byte[]> handles = em.createQuery("SELECT c.userHandle FROM UserCredential c WHERE c.user = :u", byte[].class)
                    .setParameter("u", user)
                    .setMaxResults(1)
                    .getResultList();
            
            if (!handles.isEmpty()) {
                return Optional.of(new ByteArray(handles.get(0)));
            }
            
            return Optional.of(new ByteArray(user.getId().toString().getBytes()));
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    @Override
    @Transactional
    public Optional<String> getUsernameForUserHandle(ByteArray userHandle) {
        try {
            java.util.List<String> usernames = em.createQuery("SELECT c.user.username FROM UserCredential c WHERE c.userHandle = :h", String.class)
                    .setParameter("h", userHandle.getBytes())
                    .setMaxResults(1)
                    .getResultList();
            if (!usernames.isEmpty()) {
                return Optional.of(usernames.get(0));
            }
        } catch (Exception e) {
            // ignore
        }
        return Optional.empty();
    }

    @Override
    @Transactional
    public Optional<RegisteredCredential> lookup(ByteArray credentialId, ByteArray userHandle) {
        try {
            UserCredential cred = em.createQuery("SELECT c FROM UserCredential c WHERE c.credentialId = :cid", UserCredential.class)
                    .setParameter("cid", credentialId.getBytes())
                    .getSingleResult();
            
            return Optional.of(RegisteredCredential.builder()
                    .credentialId(credentialId)
                    .userHandle(new ByteArray(cred.getUserHandle()))
                    .publicKeyCose(new ByteArray(cred.getPublicKeyCose()))
                    .signatureCount(cred.getSignatureCount())
                    .build());
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    @Override
    @Transactional
    public Set<RegisteredCredential> lookupAll(ByteArray credentialId) {
        try {
            UserCredential cred = em.createQuery("SELECT c FROM UserCredential c WHERE c.credentialId = :cid", UserCredential.class)
                    .setParameter("cid", credentialId.getBytes())
                    .getSingleResult();

            return Set.of(RegisteredCredential.builder()
                    .credentialId(credentialId)
                    .userHandle(new ByteArray(cred.getUserHandle()))
                    .publicKeyCose(new ByteArray(cred.getPublicKeyCose()))
                    .signatureCount(cred.getSignatureCount())
                    .build());
        } catch (NoResultException e) {
            return Set.of();
        }
    }
}
