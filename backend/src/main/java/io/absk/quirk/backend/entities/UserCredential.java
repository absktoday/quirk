package io.absk.quirk.backend.entities;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "user_credentials")
public class UserCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "uuid")
    private UUID id;

    @Column(name = "credential_id", nullable = false, unique = true, length = 2000)
    private byte[] credentialId;

    @Column(name = "public_key_cose", nullable = false, length = 2000)
    private byte[] publicKeyCose;

    @Column(name = "user_handle", nullable = false)
    private byte[] userHandle;

    @Column(name = "signature_count", nullable = false)
    private long signatureCount = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public byte[] getCredentialId() { return credentialId; }
    public void setCredentialId(byte[] credentialId) { this.credentialId = credentialId; }

    public byte[] getPublicKeyCose() { return publicKeyCose; }
    public void setPublicKeyCose(byte[] publicKeyCose) { this.publicKeyCose = publicKeyCose; }

    public byte[] getUserHandle() { return userHandle; }
    public void setUserHandle(byte[] userHandle) { this.userHandle = userHandle; }

    public long getSignatureCount() { return signatureCount; }
    public void setSignatureCount(long signatureCount) { this.signatureCount = signatureCount; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
}
