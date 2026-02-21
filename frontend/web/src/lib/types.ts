export interface User {
	id: string;
	username: string;
	email: string;
	displayName: string;
	avatarUrl: string | null;
	status: string;
}

export interface AuthResponse {
	token: string;
	user: User;
}

export interface Server {
	id: string;
	name: string;
	iconUrl: string | null;
	ownerId: string;
	inviteCode: string;
	memberCount: number;
	createdAt: string;
}

export interface ServerMember {
	id: string; // user id
	username: string;
	displayName: string;
	avatarUrl: string | null;
	role: 'OWNER' | 'ADMIN' | 'MEMBER';
	joinedAt: string;
	status: string;
	voiceChannelId?: string | null;
}

export interface UserSearchResult {
	id: string;
	username: string;
	displayName: string;
	avatarUrl: string | null;
	status: string;
}

export interface ServerListItem {
	id: string;
	name: string;
	iconUrl: string | null;
}

export interface Channel {
	id: string;
	serverId: string | null;
	name: string;
	type: 'TEXT' | 'VOICE' | 'DM';
	position: number;
	createdAt: string;
	members?: User[]; // For DMs
}

export interface Friendship {
	id: string;
	status: 'PENDING' | 'ACCEPTED' | 'BLOCKED';
	requesterId: string;
	addresseeId: string;
	userId: string;
	username: string;
	displayName: string;
	avatarUrl: string | null;
	userStatus: string;
}

export interface MessageAuthor {
	id: string;
	username: string;
	displayName: string;
	avatarUrl: string | null;
}

export interface Message {
	id: string;
	channelId: string;
	author: MessageAuthor;
	content: string;
	createdAt: string;
	editedAt: string | null;
}

export interface WsMessage {
	type: 'message' | 'typing' | 'presence' | 'voice-presence';
	id?: string;
	author?: MessageAuthor;
	content?: string;
	createdAt?: string;
	userId?: string;
	username?: string;
	status?: string;
	channelId?: string | null;
}

export interface VoicePeer {
	id: string;
	username: string;
}

export interface VoiceSignal {
	type:
		| 'peers'
		| 'peer-join'
		| 'peer-leave'
		| 'offer'
		| 'answer'
		| 'ice'
		| 'mute'
		| 'screen-start'
		| 'screen-stop';
	peers?: VoicePeer[];
	peerId?: string;
	username?: string;
	from?: string;
	sdp?: string;
	candidate?: string;
	sdpMid?: string | null;
	sdpMLineIndex?: number | null;
	muted?: boolean;
	hasAudio?: boolean;
}
