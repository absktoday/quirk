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

import { startRegistration, startAuthentication } from '@simplewebauthn/browser';

export async function loginUser(email: string) {
	// 1. Get options from server
	let options = await api.loginOptions(email);
	if (typeof options === 'string') {
		options = JSON.parse(options);
	}
	const authOptions = options.publicKey ? options.publicKey : options;

	// 2. Pass options to authenticator
	const authResp = await startAuthentication(authOptions);

	// 3. Send response back to server
	const res = await api.loginFinish(email, JSON.stringify(authResp));

	localStorage.setItem('quirk_token', res.token);
	token = res.token;
	user = res.user;
}

export async function registerUser(username: string, email: string) {
	// 1. Get options from server
	let options = await api.registerOptions(username, email);
	if (typeof options === 'string') {
		options = JSON.parse(options);
	}
	const regOptions = options.publicKey ? options.publicKey : options;

	// 2. Pass options to authenticator
	const regResp = await startRegistration(regOptions);

	// 3. Send response back to server
	const res = await api.registerFinish(username, JSON.stringify(regResp));

	localStorage.setItem('quirk_token', res.token);
	token = res.token;
	user = res.user;
}

export function logout() {
	localStorage.removeItem('quirk_token');
	token = null;
	user = null;
}
