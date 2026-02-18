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
	console.log('initAuth: starting...');
	const stored = localStorage.getItem('quirk_token');
	if (!stored) {
		console.log('initAuth: no token found');
		loading = false;
		return;
	}
	console.log('initAuth: token found, fetching user...');
	token = stored;
	try {
		user = await api.getMe();
		console.log('initAuth: user fetched successfully');
	} catch (e) {
		console.error('initAuth: fetch user failed', e);
		localStorage.removeItem('quirk_token');
		token = null;
	} finally {
		loading = false;
		console.log('initAuth: loading set to false');
	}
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
