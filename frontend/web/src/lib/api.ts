import type { AuthResponse, User, ServerListItem, Server, Channel, Message } from './types';

function getApiBase(): string {
	if (typeof window !== 'undefined') {
		const { hostname, port, origin } = window.location;
		// If testing locally (Docker or Vite) without a proxy on the same port,
		// pointing to the backend which is exposed on port 8080.
		if (
			(hostname === 'localhost' || hostname === '127.0.0.1') &&
			(port === '3000' || port === '5173')
		) {
			return `${window.location.protocol}//${hostname}:8080/backend/api`;
		}
		// In production (behind Nginx Proxy Manager), we use the same origin
		return `${origin}/backend/api`;
	}
	return 'http://localhost:8080/backend/api';
}

const API_BASE = getApiBase();
const WS_BASE = API_BASE.replace(/^http/, 'ws').replace('/api', '/ws');
console.log('API_BASE initialized:', API_BASE);
console.log('WS_BASE initialized:', WS_BASE);

function getToken(): string | null {
	if (typeof window === 'undefined') return null;
	return localStorage.getItem('quirk_token');
}

async function fetchWithTimeout(
	url: string,
	options: RequestInit = {},
	timeout = 10000
): Promise<Response> {
	const controller = new AbortController();
	const id = setTimeout(() => controller.abort(), timeout);
	try {
		const response = await fetch(url, {
			...options,
			signal: controller.signal
		});
		clearTimeout(id);
		return response;
	} catch (error) {
		clearTimeout(id);
		throw error;
	}
}

function authHeaders(): Record<string, string> {
	const token = getToken();
	const headers: Record<string, string> = { 'Content-Type': 'application/json' };
	if (token) {
		headers['Authorization'] = `Bearer ${token}`;
	} else {
		console.log('authHeaders: No token found in localStorage');
	}
	return headers;
}

async function handleResponse<T>(res: Response): Promise<T> {
	if (!res.ok) {
		const body = await res.json().catch(() => ({ error: 'Request failed' }));
		throw new Error(body.error || `HTTP ${res.status}`);
	}
	return res.json();
}

// --- Auth ---

export async function registerOptions(username: string, email: string): Promise<any> {
	const res = await fetchWithTimeout(`${API_BASE}/auth/webauthn/register/options`, {
		method: 'POST',
		headers: { 'Content-Type': 'application/json' },
		body: JSON.stringify({ username, email })
	});
	return handleResponse<any>(res);
}

export async function registerFinish(
	identifier: string,
	responseJson: string
): Promise<AuthResponse> {
	const res = await fetchWithTimeout(`${API_BASE}/auth/webauthn/register`, {
		method: 'POST',
		headers: { 'Content-Type': 'application/json' },
		body: JSON.stringify({ identifier, responseJson })
	});
	return handleResponse<AuthResponse>(res);
}

export async function loginOptions(email: string): Promise<any> {
	const res = await fetchWithTimeout(`${API_BASE}/auth/webauthn/login/options`, {
		method: 'POST',
		headers: { 'Content-Type': 'application/json' },
		body: JSON.stringify({ email })
	});
	return handleResponse<any>(res);
}

export async function loginFinish(identifier: string, responseJson: string): Promise<AuthResponse> {
	const res = await fetchWithTimeout(`${API_BASE}/auth/webauthn/login`, {
		method: 'POST',
		headers: { 'Content-Type': 'application/json' },
		body: JSON.stringify({ identifier, responseJson })
	});
	return handleResponse<AuthResponse>(res);
}

export async function getMe(): Promise<User> {
	console.log('api: getMe starting fetch...');
	try {
		const res = await fetchWithTimeout(`${API_BASE}/auth/me`, { headers: authHeaders() });
		console.log('api: getMe fetch response status:', res.status);
		return handleResponse<User>(res);
	} catch (e) {
		console.error('api: getMe fetch CRASHED:', e);
		throw e;
	}
}

// --- Servers ---

export async function getMyServers(): Promise<ServerListItem[]> {
	const res = await fetchWithTimeout(`${API_BASE}/servers`, { headers: authHeaders() });
	return handleResponse<ServerListItem[]>(res);
}

export async function createServer(name: string): Promise<Server> {
	const res = await fetchWithTimeout(`${API_BASE}/servers`, {
		method: 'POST',
		headers: authHeaders(),
		body: JSON.stringify({ name })
	});
	return handleResponse<Server>(res);
}

export async function getServer(serverId: string): Promise<Server> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/${serverId}`, { headers: authHeaders() });
	return handleResponse<Server>(res);
}

export async function getServerByInviteCode(inviteCode: string): Promise<import('./types').Server> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/invite/${inviteCode}`, {
		headers: authHeaders()
	});
	return handleResponse<import('./types').Server>(res);
}

export async function joinServer(inviteCode: string): Promise<Server> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/join/${inviteCode}`, {
		method: 'POST',
		headers: authHeaders()
	});
	return handleResponse<Server>(res);
}

export async function getServerMembers(
	serverId: string
): Promise<import('./types').ServerMember[]> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/${serverId}/members`, {
		headers: authHeaders()
	});
	return handleResponse<import('./types').ServerMember[]>(res);
}

export async function leaveServer(serverId: string): Promise<void> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/${serverId}/members/me`, {
		method: 'DELETE',
		headers: authHeaders()
	});
	if (res.status !== 204 && !res.ok) {
		const body = await res.json().catch(() => ({ error: 'Request failed' }));
		throw new Error(body.error || `HTTP ${res.status}`);
	}
}

export async function kickServerMember(serverId: string, userId: string): Promise<void> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/${serverId}/members/${userId}`, {
		method: 'DELETE',
		headers: authHeaders()
	});
	if (res.status !== 204 && !res.ok) {
		const body = await res.json().catch(() => ({ error: 'Request failed' }));
		throw new Error(body.error || `HTTP ${res.status}`);
	}
}

// --- Channels ---

export async function getChannels(serverId: string): Promise<Channel[]> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/${serverId}/channels`, {
		headers: authHeaders()
	});
	return handleResponse<Channel[]>(res);
}

export async function createChannel(
	serverId: string,
	name: string,
	type: 'TEXT' | 'VOICE'
): Promise<Channel> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/${serverId}/channels`, {
		method: 'POST',
		headers: authHeaders(),
		body: JSON.stringify({ name, type })
	});
	return handleResponse<Channel>(res);
}

export async function deleteChannel(serverId: string, channelId: string): Promise<void> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/${serverId}/channels/${channelId}`, {
		method: 'DELETE',
		headers: authHeaders()
	});
	if (res.status !== 204 && !res.ok) {
		const body = await res.json().catch(() => ({ error: 'Request failed' }));
		throw new Error(body.error || `HTTP ${res.status}`);
	}
}

export async function renameChannel(
	serverId: string,
	channelId: string,
	newName: string
): Promise<Channel> {
	const res = await fetchWithTimeout(`${API_BASE}/servers/${serverId}/channels/${channelId}`, {
		method: 'PUT',
		headers: authHeaders(),
		body: JSON.stringify({ name: newName })
	});
	return handleResponse<Channel>(res);
}

// --- Messages ---

export async function getMessages(
	channelId: string,
	beforeId?: string,
	limit = 50
): Promise<Message[]> {
	const params = new URLSearchParams({ limit: String(limit) });
	if (beforeId) params.set('before', beforeId);
	const res = await fetchWithTimeout(`${API_BASE}/channels/${channelId}/messages?${params}`, {
		headers: authHeaders()
	});
	return handleResponse<Message[]>(res);
}

export async function sendMessage(channelId: string, content: string): Promise<Message> {
	const res = await fetchWithTimeout(`${API_BASE}/channels/${channelId}/messages`, {
		method: 'POST',
		headers: authHeaders(),
		body: JSON.stringify({ content })
	});
	return handleResponse<Message>(res);
}

// --- Friends ---

export async function updateMe(data: {
	displayName?: string;
	avatarUrl?: string;
}): Promise<import('./types').UserSearchResult> {
	const res = await fetchWithTimeout(`${API_BASE}/users/me`, {
		method: 'PUT',
		headers: authHeaders(),
		body: JSON.stringify(data)
	});
	return handleResponse<import('./types').UserSearchResult>(res);
}

export async function getFriends(): Promise<import('./types').Friendship[]> {
	const res = await fetchWithTimeout(`${API_BASE}/friends`, { headers: authHeaders() });
	return handleResponse<import('./types').Friendship[]>(res);
}

export async function sendFriendRequest(username: string): Promise<import('./types').Friendship> {
	const res = await fetchWithTimeout(`${API_BASE}/friends/request`, {
		method: 'POST',
		headers: authHeaders(),
		body: JSON.stringify({ username })
	});
	return handleResponse<import('./types').Friendship>(res);
}

export async function acceptFriendRequest(
	friendshipId: string
): Promise<import('./types').Friendship> {
	const res = await fetchWithTimeout(`${API_BASE}/friends/${friendshipId}/accept`, {
		method: 'PUT',
		headers: authHeaders()
	});
	return handleResponse<import('./types').Friendship>(res);
}

export async function removeFriend(friendshipId: string): Promise<void> {
	const res = await fetchWithTimeout(`${API_BASE}/friends/${friendshipId}`, {
		method: 'DELETE',
		headers: authHeaders()
	});
	if (res.status !== 204 && !res.ok) {
		const body = await res.json().catch(() => ({ error: 'Request failed' }));
		throw new Error(body.error || `HTTP ${res.status}`);
	}
}

// --- Users ---

export async function searchUsers(query: string): Promise<import('./types').UserSearchResult[]> {
	if (!query || query.trim().length < 2) return [];
	const res = await fetchWithTimeout(
		`${API_BASE}/users/search?q=${encodeURIComponent(query.trim())}`,
		{ headers: authHeaders() }
	);
	return handleResponse<import('./types').UserSearchResult[]>(res);
}

// --- Direct Messages ---

export async function getDMs(): Promise<Channel[]> {
	const res = await fetchWithTimeout(`${API_BASE}/dms`, { headers: authHeaders() });
	return handleResponse<Channel[]>(res);
}

export async function createDM(recipientId: string): Promise<Channel> {
	const res = await fetchWithTimeout(`${API_BASE}/dms`, {
		method: 'POST',
		headers: authHeaders(),
		body: JSON.stringify({ recipientId })
	});
	return handleResponse<Channel>(res);
}

// --- WebSocket ---

export function connectChat(channelId: string): WebSocket | null {
	const token = getToken();
	if (!token) return null;
	return new WebSocket(`${WS_BASE}/chat/${channelId}?token=${token}`);
}

export function connectGateway(): WebSocket | null {
	const token = getToken();
	if (!token) return null;
	return new WebSocket(`${WS_BASE}/gateway?token=${token}`);
}

export function connectVoice(channelId: string): WebSocket | null {
	const token = getToken();
	if (!token) return null;
	return new WebSocket(`${WS_BASE}/voice/${channelId}?token=${token}`);
}
