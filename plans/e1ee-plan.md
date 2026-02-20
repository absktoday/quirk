# Implementing End-to-End Encryption

Adding End-to-End Encryption (E2EE) to a group chat application like Quirk is a major architectural upgrade. Since Quirk uses channels within servers (which act like group chats), we will need a key distribution mechanism.

> [!WARNING]
> E2EE for group chats is inherently complex. When a new user joins a server, they cannot read past messages unless someone who already has the keys explicitly shares them. Are you looking for true E2EE, or TLS Client-Server encryption?
> Assuming you want **True E2EE**, below is the proposed architecture.

## User Review Required
Implementing this will require fundamental changes to how messages and channels work. We will use the browser's native `WebCrypto API` for cryptographic operations.
- **Is this strictly for DMs or for all Server Channels?** (The plan below covers Server Channels via shared symmetric keys).
- **Security vs UX trade-off:** If a user logs in on a new device, they won't be able to read old messages unless they export/import their Private Key, or we store the Private Key on the backend encrypted with their password. For V1, we will store the Private Key locally in the browser (`IndexedDB`).

## Proposed Architecture

1. **Key Generation (Client-Side)**:
   - Upon registration or first login, generate an `RSA-OAEP` KeyPair.
   - Store the Private Key in the browser's `IndexedDB` (not extractable if possible, but accessible to the app).
   - Upload the Public Key to the backend (`User` table).

2. **Channel Keys (Group Encryption)**:
   - When a channel is created, the creator's client generates a random `AES-GCM` symmetric key.
   - The creator encrypts this AES key individually for every member of the server using their respective Public Keys.
   - These encrypted channel keys are sent to the backend (`ChannelKeys` table: `channel_id`, `user_id`, `encrypted_key`).

3. **When a New User Joins**:
   - They won't have the channel keys yet.
   - The next time any existing member opens the app, their client detects the new user and encrypts the channel keys for them, uploading them to the backend.

4. **Sending a Message**:
   - The frontend fetches the Channel's `AES-GCM` key (decrypting it with the user's Private Key).
   - The plaintext message `content` is encrypted using the `AES-GCM` key to produce ciphertext.
   - The ciphertext (along with the IV/Nonce) is encoded (e.g., Base64) and sent in the [sendMessage](file:///c:/Users/Abhi/Documents/Projects/quirk/frontend/web/src/lib/api.ts#193-201) API call. The backend stores this blindly.

5. **Receiving a Message**:
   - The frontend fetches the messages/receives a WebSocket event.
   - It decodes the Base64 ciphertext and IV.
   - It uses the Channel's `AES-GCM` key to decrypt the text back to plaintext for rendering.

---

## Proposed Changes

### Backend (Java / Jakarta)
- Add `publicKey` to `User` entity.
- Create new endpoints to store and retrieve public keys.
- Create a `ChannelKey` entity to store the encrypted AES keys mapping [(channel_id, user_id)](file:///c:/Users/Abhi/Documents/Projects/quirk/frontend/web/src/lib/api.ts#82-90) -> `encrypted_key`.
- Create endpoints: `POST /channels/{id}/keys` and `GET /channels/{id}/keys/{userId}`.

### Frontend (SvelteKit / TypeScript)
#### [NEW] `frontend/web/src/lib/crypto.ts`
- Implement wrapper functions around `window.crypto.subtle`.
- Functions: `generateKeyPair()`, `exportPublicKey()`, `encryptChannelKey()`, `decryptChannelKey()`, `encryptMessage()`, `decryptMessage()`.
- Add an IndexedDB wrapper to store the user's Private Key securely.

#### [MODIFY] [frontend/web/src/lib/api.ts](file:///c:/Users/Abhi/Documents/Projects/quirk/frontend/web/src/lib/api.ts)
- Modify [sendMessage](file:///c:/Users/Abhi/Documents/Projects/quirk/frontend/web/src/lib/api.ts#193-201) to encrypt the `content` payload before calling the backend.
- Modify [getMessages](file:///c:/Users/Abhi/Documents/Projects/quirk/frontend/web/src/lib/api.ts#180-192) to map over the returned messages and decrypt their content.

#### [MODIFY] `frontend/web/src/lib/components/ui/ServerSidebar.svelte` (or similar)
- Hook into channel creation to generate the AES key and encrypt it for all server members.

## Verification Plan

### Automated Tests
Currently, we will rely on manual testing and browser checks, as WebCrypto API testing requires a secure context (like `localhost`) or a headless browser setup supporting WebCrypto.

### Manual Verification
1. Register two new users (User A, User B).
2. User A creates a Server and a Channel.
3. User B joins the server. User A shares the channel key.
4. User A sends a message. User B receives it and decrypts it successfully.
5. Inspect the backend database directly (or network tab) to verify the stored `content` is unreadable ciphertext.
