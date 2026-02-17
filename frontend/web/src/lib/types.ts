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
