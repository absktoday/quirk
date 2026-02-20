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

export interface ServerListItem {
	id: string;
	name: string;
	iconUrl: string | null;
}

export interface Channel {
	id: string;
	serverId: string;
	name: string;
	type: 'TEXT' | 'VOICE';
	position: number;
	createdAt: string;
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
	type: 'message' | 'typing';
	id?: string;
	author?: MessageAuthor;
	content?: string;
	createdAt?: string;
	userId?: string;
	username?: string;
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
