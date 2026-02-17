import type { User } from './types';
import * as api from './api';

// Reactive auth state using Svelte 5 runes
let user = $state<User | null>(null);
let token = $state<string | null>(null);
let loading = $state(true);

export function getAuth() {
	return {
		get user() {
			return user;
		},
		get token() {
			return token;
		},
		get loading() {
			return loading;
		},
		get isLoggedIn() {
			return !!user;
		}
	};
}

export async function initAuth() {
	const stored = localStorage.getItem('quirk_token');
	if (!stored) {
		loading = false;
		return;
	}
	token = stored;
	try {
		user = await api.getMe();
	} catch {
		localStorage.removeItem('quirk_token');
		token = null;
	}
	loading = false;
}

export async function loginUser(email: string, password: string) {
	const res = await api.login(email, password);
	localStorage.setItem('quirk_token', res.token);
	token = res.token;
	user = res.user;
}

export async function registerUser(username: string, email: string, password: string) {
	const res = await api.register(username, email, password);
	localStorage.setItem('quirk_token', res.token);
	token = res.token;
	user = res.user;
}

export function logout() {
	localStorage.removeItem('quirk_token');
	token = null;
	user = null;
}
