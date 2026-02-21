import type { User, WsMessage } from './types';
import * as api from './api';
import { presence } from './presence.svelte';

// Reactive auth state using Svelte 5 runes
let user = $state<User | null>(null);
let token = $state<string | null>(null);
let loading = $state(true);
let gateway = $state<WebSocket | null>(null);

function setupGateway() {
	if (gateway || !token) return;

	console.log('setupGateway: Connecting...');
	const socket = api.connectGateway();
	if (!socket) return;

	gateway = socket;

	socket.onmessage = (event) => {
		try {
			const data: WsMessage = JSON.parse(event.data);
			if (data.type === 'presence' && data.userId && data.status) {
				presence.updateStatus(data.userId, data.status);
			} else if (data.type === 'voice-presence' && data.userId) {
				presence.updateVoiceChannel(data.userId, data.channelId || null);
			}
		} catch (e) {
			console.error('Gateway message error:', e);
		}
	};

	socket.onclose = () => {
		console.log('Gateway closed');
		gateway = null;
		// Reconnect after 3 seconds if still logged in
		if (token) {
			setTimeout(setupGateway, 3000);
		}
	};

	socket.onerror = (e) => {
		console.error('Gateway error:', e);
		socket.close();
	};
}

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
		setupGateway();
	} catch (e) {
		console.error('initAuth: fetch user failed', e);
		localStorage.removeItem('quirk_token');
		token = null;
	} finally {
		loading = false;
		console.log('initAuth: loading set to false');
	}
}

import {
	startRegistration,
	startAuthentication,
	browserSupportsWebAuthnAutofill
} from '@simplewebauthn/browser';

export async function loginUser(email: string) {
	// 1. Get options from server
	let options = await api.loginOptions(email);
	if (typeof options === 'string') {
		options = JSON.parse(options);
	}
	const authOptions = options.publicKey ? options.publicKey : options;

	// 2. Pass options to authenticator
	const authResp = await startAuthentication({ optionsJSON: authOptions });

	// 3. Send response back to server
	const res = await api.loginFinish(email, JSON.stringify(authResp));

	localStorage.setItem('quirk_token', res.token);
	token = res.token;
	user = res.user;
	setupGateway();
}

export async function initConditionalPasskeyLogin() {
	console.log('initConditionalPasskeyLogin: starting...');
	if (typeof window === 'undefined') return false;

	const isAvailable = await browserSupportsWebAuthnAutofill();
	if (!isAvailable) {
		console.log('initConditionalPasskeyLogin: Browser does not support WebAuthn autofill');
		return false;
	}

	try {
		console.log('initConditionalPasskeyLogin: Fetching generic login options...');
		let options = await api.loginOptions('');
		if (typeof options === 'string') {
			options = JSON.parse(options);
		}
		const authOptions = options.publicKey ? options.publicKey : options;

		console.log('initConditionalPasskeyLogin: Starting conditional UI...');
		// Pass true for useBrowserAutofill to use browser autofill (Conditional UI)
		const authResp = await startAuthentication({
			optionsJSON: authOptions,
			useBrowserAutofill: true
		});

		console.log(
			'initConditionalPasskeyLogin: Got response from authenticator. Resolving to server...'
		);
		// Using the challenge as the identifier since we didn't send an email
		const identifier = authOptions.challenge;
		const res = await api.loginFinish(identifier, JSON.stringify(authResp));

		localStorage.setItem('quirk_token', res.token);
		token = res.token;
		user = res.user;
		setupGateway();
		console.log('initConditionalPasskeyLogin: Successfully logged in via Conditional UI!');
		return true;
	} catch (err: any) {
		// If user cancels or aborts (or if conditional UI is silently cancelled by the browser), ignore the error
		if (err.name === 'AbortError' || err.name === 'NotAllowedError') {
			console.log('initConditionalPasskeyLogin: Conditional UI aborted/dismissed.');
			return false;
		} else {
			console.error('initConditionalPasskeyLogin: Failed', err);
			throw err;
		}
	}
}

export async function registerUser(username: string, email: string) {
	// 1. Get options from server
	let options = await api.registerOptions(username, email);
	if (typeof options === 'string') {
		options = JSON.parse(options);
	}
	const regOptions = options.publicKey ? options.publicKey : options;

	// 2. Pass options to authenticator
	const regResp = await startRegistration({ optionsJSON: regOptions });

	// 3. Send response back to server
	const res = await api.registerFinish(username, JSON.stringify(regResp));

	localStorage.setItem('quirk_token', res.token);
	token = res.token;
	user = res.user;
	setupGateway();
}

export function logout() {
	localStorage.removeItem('quirk_token');
	if (gateway) {
		gateway.close();
		gateway = null;
	}
	token = null;
	user = null;
}
