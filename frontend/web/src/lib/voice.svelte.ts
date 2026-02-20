import type { Channel, VoiceSignal } from './types';
import * as api from './api';
import { getAuth } from './auth.svelte';
import { playVoiceSound } from './audio';

export interface VoiceState {
	currentChannel: Channel | null;
	connected: boolean;
	connecting: boolean;
	muted: boolean;
	deafened: boolean;
	error: string;
	peers: Map<string, { username: string; muted: boolean }>;
	streaming: boolean;
	screenPeerId: string | null;
	screenUsername: string | null;
	screenStream: MediaStream | null;
}

let currentChannel = $state<Channel | null>(null);
let connected = $state(false);
let connecting = $state(false);
let muted = $state(false);
let deafened = $state(false);
let error = $state('');
let peers = $state<Map<string, { username: string; muted: boolean }>>(new Map());

// Screen sharing state
let streaming = $state(false);
let screenPeerId = $state<string | null>(null);
let screenUsername = $state<string | null>(null);
let screenStream = $state<MediaStream | null>(null);

let ws: WebSocket | null = null;
let localStream: MediaStream | null = null;
let localScreenStream: MediaStream | null = null;
let peerConnections: Map<string, RTCPeerConnection> = new Map();

const ICE_SERVERS: RTCConfiguration = {
	iceServers: [
		{ urls: 'stun:stun.l.google.com:19302' }
		// We'll dynamically set the local TURN server below
	]
};

function getTurnHost() {
	return typeof window !== 'undefined' ? window.location.hostname : 'localhost';
}

export function getVoiceState() {
	return {
		get currentChannel() {
			return currentChannel;
		},
		get connected() {
			return connected;
		},
		get connecting() {
			return connecting;
		},
		get muted() {
			return muted;
		},
		get deafened() {
			return deafened;
		},
		get error() {
			return error;
		},
		get peers() {
			return peers;
		},
		get streaming() {
			return streaming;
		},
		get screenPeerId() {
			return screenPeerId;
		},
		get screenUsername() {
			return screenUsername;
		},
		get screenStream() {
			return screenStream;
		}
	};
}

export async function joinVoice(channel: Channel) {
	if (currentChannel?.id === channel.id) return;

	// If already in another channel, leave it first
	if (currentChannel) {
		leaveVoice();
	}

	connecting = true;
	error = '';
	currentChannel = channel;

	try {
		localStream = await navigator.mediaDevices.getUserMedia({ audio: true, video: false });
	} catch (err: any) {
		error = 'Microphone access denied. Please allow microphone access and try again.';
		connecting = false;
		currentChannel = null;
		return;
	}

	try {
		const socket = api.connectVoice(channel.id);
		if (!socket) {
			error = 'Not authenticated. Please log in again.';
			connecting = false;
			currentChannel = null;
			return;
		}

		socket.onopen = () => {
			if (ws !== socket) return;
			connected = true;
			connecting = false;
			error = '';
			playVoiceSound('join');
		};

		socket.onmessage = (event) => {
			if (ws !== socket) return;
			const signal: VoiceSignal = JSON.parse(event.data);
			handleSignal(signal);
		};

		socket.onerror = () => {
			if (ws !== socket) return;
			error = 'Failed to connect to voice server.';
			connecting = false;
		};

		socket.onclose = (event) => {
			if (ws !== socket) return;
			if (connected || connecting) {
				leaveVoice();
				if (event.code !== 1000) {
					error = `Connection closed (code: ${event.code})`;
				}
			}
		};

		ws = socket;
	} catch (err: any) {
		error = err.message || 'Failed to connect to voice server.';
		connecting = false;
		currentChannel = null;
	}
}

export function leaveVoice() {
	const wasConnected = connected;

	// Stop screen sharing first if active
	if (streaming) {
		stopScreenShare();
	}

	for (const [, pc] of peerConnections) {
		pc.close();
	}
	peerConnections.clear();
	peers.clear();
	peers = new Map(peers);

	if (localStream) {
		for (const track of localStream.getTracks()) track.stop();
		localStream = null;
	}

	document.querySelectorAll('[id^="audio-"]').forEach((el) => el.remove());

	if (ws) {
		ws.close();
		ws = null;
	}

	if (wasConnected) {
		playVoiceSound('leave');
	}

	currentChannel = null;
	connected = false;
	connecting = false;
	muted = false;
	deafened = false;

	// Clear screen state
	screenPeerId = null;
	screenUsername = null;
	screenStream = null;
}

export function toggleMute() {
	muted = !muted;
	if (localStream) {
		for (const track of localStream.getAudioTracks()) {
			track.enabled = !muted;
		}
	}
	ws?.send(JSON.stringify({ type: 'mute', muted }));
}

export function toggleDeafen() {
	deafened = !deafened;
	for (const [peerId] of peers) {
		const audio = document.getElementById(`audio-${peerId}`) as HTMLAudioElement;
		if (audio) {
			audio.muted = deafened;
		}
	}
}

// --- Screen Sharing ---

export async function startScreenShare() {
	if (streaming || !connected) return;

	try {
		localScreenStream = await navigator.mediaDevices.getDisplayMedia({
			video: {
				width: { ideal: 1920 },
				height: { ideal: 1080 },
				frameRate: { ideal: 60 },
				cursor: 'always'
			} as any,
			audio: false
		});
	} catch (err: any) {
		// User cancelled the picker
		console.log('Screen share cancelled or failed:', err);
		return;
	}

	const videoTrack = localScreenStream.getVideoTracks()[0];
	if (!videoTrack) {
		localScreenStream = null;
		return;
	}

	// Hint the encoder to prioritize sharpness for screen content
	videoTrack.contentHint = 'detail';

	// Listen for the browser's native "stop sharing" button
	videoTrack.onended = () => {
		stopScreenShare();
	};

	// Add the video track to all existing peer connections and renegotiate
	for (const [peerId, pc] of peerConnections) {
		const sender = pc.addTrack(videoTrack, localScreenStream);

		// Configure high bitrate for 1080p60 quality
		try {
			const params = sender.getParameters();
			if (!params.encodings || params.encodings.length === 0) {
				params.encodings = [{}];
			}
			params.encodings[0].maxBitrate = 8_000_000; // 8 Mbps
			params.encodings[0].maxFramerate = 60;
			await sender.setParameters(params);
		} catch (e) {
			console.warn('Failed to set encoding params for peer', peerId, e);
		}

		// Renegotiate
		try {
			const offer = await pc.createOffer();
			await pc.setLocalDescription(offer);
			ws?.send(JSON.stringify({ type: 'offer', to: peerId, sdp: offer.sdp }));
		} catch (e) {
			console.warn('Failed to renegotiate with peer', peerId, e);
		}
	}

	streaming = true;
	const auth = getAuth();
	screenPeerId = auth.user?.id ?? null;
	screenUsername = auth.user?.displayName || auth.user?.username || 'You';
	screenStream = localScreenStream;

	// Notify peers via signaling
	ws?.send(JSON.stringify({ type: 'screen-start' }));
}

export function stopScreenShare() {
	if (!streaming && !localScreenStream) return;

	// Remove screen tracks from all peer connections
	if (localScreenStream) {
		const videoTrack = localScreenStream.getVideoTracks()[0];
		if (videoTrack) {
			for (const [peerId, pc] of peerConnections) {
				const sender = pc.getSenders().find((s) => s.track === videoTrack);
				if (sender) {
					pc.removeTrack(sender);
					// Renegotiate
					pc.createOffer()
						.then((offer) => pc.setLocalDescription(offer))
						.then(() => {
							ws?.send(
								JSON.stringify({ type: 'offer', to: peerId, sdp: pc.localDescription?.sdp })
							);
						})
						.catch((e) => console.warn('Failed to renegotiate after screen stop:', e));
				}
			}
		}
		for (const track of localScreenStream.getTracks()) track.stop();
		localScreenStream = null;
	}

	streaming = false;
	screenPeerId = null;
	screenUsername = null;
	screenStream = null;

	// Notify peers
	ws?.send(JSON.stringify({ type: 'screen-stop' }));
}

async function handleSignal(signal: VoiceSignal) {
	switch (signal.type) {
		case 'peers':
			if (signal.peers) {
				for (const peer of signal.peers) {
					peers.set(peer.id, { username: peer.username, muted: false });
					peers = new Map(peers);
					await createPeerConnection(peer.id, true);
				}
			}
			break;
		case 'peer-join':
			if (signal.peerId && signal.username) {
				peers.set(signal.peerId, { username: signal.username, muted: false });
				peers = new Map(peers);
				playVoiceSound('join');
			}
			break;
		case 'peer-leave':
			if (signal.peerId) {
				if (peers.has(signal.peerId)) {
					playVoiceSound('leave');
				}
				peers.delete(signal.peerId);
				peers = new Map(peers);
				const pc = peerConnections.get(signal.peerId);
				if (pc) {
					pc.close();
					peerConnections.delete(signal.peerId);
				}
				// If the leaving peer was streaming, clear screen state
				if (signal.peerId === screenPeerId) {
					screenPeerId = null;
					screenUsername = null;
					screenStream = null;
				}
			}
			break;
		case 'offer':
			if (signal.from && signal.sdp) {
				const pc = await createPeerConnection(signal.from, false);
				await pc.setRemoteDescription(
					new RTCSessionDescription({ type: 'offer', sdp: signal.sdp })
				);
				const answer = await pc.createAnswer();
				await pc.setLocalDescription(answer);
				ws?.send(JSON.stringify({ type: 'answer', to: signal.from, sdp: answer.sdp }));
			}
			break;
		case 'answer':
			if (signal.from && signal.sdp) {
				const pc = peerConnections.get(signal.from);
				if (pc) {
					await pc.setRemoteDescription(
						new RTCSessionDescription({ type: 'answer', sdp: signal.sdp })
					);
				}
			}
			break;
		case 'ice':
			if (signal.from) {
				const pc = peerConnections.get(signal.from);
				if (pc) {
					try {
						await pc.addIceCandidate(
							new RTCIceCandidate({
								candidate: signal.candidate || '',
								sdpMid: signal.sdpMid ?? null,
								sdpMLineIndex: signal.sdpMLineIndex ?? null
							})
						);
					} catch (e) {
						console.warn('Failed to add ICE candidate:', e);
					}
				}
			}
			break;
		case 'mute':
			if (signal.peerId !== undefined && signal.muted !== undefined) {
				const peer = peers.get(signal.peerId);
				if (peer) {
					peer.muted = signal.muted;
					peers = new Map(peers);
				}
			}
			break;
		case 'screen-start':
			if (signal.peerId && signal.username) {
				screenPeerId = signal.peerId;
				screenUsername = signal.username;
				// The actual video track will arrive via the ontrack handler
				// after the streamer renegotiates
			}
			break;
		case 'screen-stop':
			if (signal.peerId) {
				screenPeerId = null;
				screenUsername = null;
				screenStream = null;
				// Remove video element if it exists
				const videoEl = document.getElementById(`screen-${signal.peerId}`);
				if (videoEl) videoEl.remove();
			}
			break;
	}
}

async function createPeerConnection(
	peerId: string,
	isInitiator: boolean
): Promise<RTCPeerConnection> {
	const existing = peerConnections.get(peerId);
	if (existing) existing.close();

	const turnHost = getTurnHost();
	const config: RTCConfiguration = {
		iceServers: [
			{ urls: `stun:${turnHost}:3478` },
			{
				urls: [`turn:${turnHost}:3478?transport=udp`, `turn:${turnHost}:3478?transport=tcp`],
				username: 'quirk',
				credential: 'quirk_turn'
			},
			{ urls: 'stun:stun.l.google.com:19302' }
		]
	};

	const pc = new RTCPeerConnection(config);

	if (localStream) {
		for (const track of localStream.getTracks()) {
			pc.addTrack(track, localStream);
		}
	}

	// If we are currently screen sharing, add the video track too
	if (localScreenStream) {
		for (const track of localScreenStream.getVideoTracks()) {
			pc.addTrack(track, localScreenStream);
		}
	}

	pc.onicecandidate = (event) => {
		if (event.candidate) {
			ws?.send(
				JSON.stringify({
					type: 'ice',
					to: peerId,
					candidate: event.candidate.candidate,
					sdpMid: event.candidate.sdpMid,
					sdpMLineIndex: event.candidate.sdpMLineIndex
				})
			);
		}
	};

	pc.ontrack = (event) => {
		const track = event.track;
		if (track.kind === 'video') {
			// This is a screen share stream from a peer
			const stream = event.streams[0] || new MediaStream([track]);
			screenStream = stream;
			// screenPeerId / screenUsername should already be set via screen-start signal
		} else {
			// Audio track
			const audio = new Audio();
			audio.srcObject = event.streams[0];
			audio.autoplay = true;
			audio.id = `audio-${peerId}`;
			audio.muted = deafened;
			const existingEl = document.getElementById(`audio-${peerId}`);
			if (existingEl) existingEl.remove();
			document.body.appendChild(audio);
			audio.play().catch((e) => console.warn('Audio play blocked:', e));
		}
	};

	peerConnections.set(peerId, pc);

	if (isInitiator) {
		const offer = await pc.createOffer();
		await pc.setLocalDescription(offer);
		ws?.send(JSON.stringify({ type: 'offer', to: peerId, sdp: offer.sdp }));
	}

	return pc;
}
