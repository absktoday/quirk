import type { Channel, VoiceSignal } from './types';
import * as api from './api';
import { getAuth } from './auth.svelte';
import { playVoiceSound } from './audio';
import type { DeepFilterNet3Core } from 'deepfilternet3-noise-filter';

// --- Stream Quality Options ---

export interface StreamResolution {
	label: string;
	width: number;
	height: number;
}

export interface StreamFps {
	label: string;
	value: number;
}

export const STREAM_RESOLUTIONS: StreamResolution[] = [
	{ label: '720p', width: 1280, height: 720 },
	{ label: '1080p', width: 1920, height: 1080 },
	{ label: '1440p', width: 2560, height: 1440 }
];

export const STREAM_FPS_OPTIONS: StreamFps[] = [
	{ label: '15 FPS', value: 15 },
	{ label: '30 FPS', value: 30 },
	{ label: '60 FPS', value: 60 }
];

function computeBitrate(width: number, height: number, fps: number): number {
	// Scale bitrate by pixel count × fps, with 1080p30 = 6 Mbps as baseline
	const baseline = 1920 * 1080 * 30;
	const pixels = width * height * fps;
	return Math.round((pixels / baseline) * 6_000_000);
}

// --- State ---

export interface VoiceState {
	currentChannel: Channel | null;
	connected: boolean;
	connecting: boolean;
	muted: boolean;
	deafened: boolean;
	error: string;
	peers: Map<string, { username: string; muted: boolean }>;
	streaming: boolean;
	streamResolution: StreamResolution;
	streamFps: StreamFps;
	textMode: boolean;
	screenPeerId: string | null;
	screenUsername: string | null;
	screenStream: MediaStream | null;
	watchingStream: boolean;
	streamHasAudio: boolean;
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
let streamResolution = $state<StreamResolution>(STREAM_RESOLUTIONS[1]); // default 1080p
let streamFps = $state<StreamFps>(STREAM_FPS_OPTIONS[2]); // default 60fps
let textMode = $state(false);
let screenPeerId = $state<string | null>(null);
let screenUsername = $state<string | null>(null);
let screenStream = $state<MediaStream | null>(null);
let watchingStream = $state(false);
let streamHasAudio = $state(false);

let ws: WebSocket | null = null;
let originalLocalStream: MediaStream | null = null;
let localStream: MediaStream | null = null;
let localScreenStream: MediaStream | null = null;
let peerConnections: Map<string, RTCPeerConnection> = new Map();

let activeAudioContext: AudioContext | null = null;
let activeDeepFilterProc: DeepFilterNet3Core | null = null;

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
		get streamResolution() {
			return streamResolution;
		},
		get streamFps() {
			return streamFps;
		},
		get textMode() {
			return textMode;
		},
		get screenPeerId() {
			return screenPeerId;
		},
		get screenUsername() {
			return screenUsername;
		},
		get screenStream() {
			return screenStream;
		},
		get watchingStream() {
			return watchingStream;
		},
		get streamHasAudio() {
			return streamHasAudio;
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
		originalLocalStream = await navigator.mediaDevices.getUserMedia({
			audio: {
				echoCancellation: false,
				noiseSuppression: false,
				autoGainControl: true,
				channelCount: { ideal: 1 },
				sampleRate: { ideal: 48000 }
			},
			video: false
		});
		localStream = originalLocalStream;
	} catch (err: any) {
		error = 'Microphone access denied. Please allow microphone access and try again.';
		connecting = false;
		currentChannel = null;
		return;
	}

	// Set up DeepFilterNet3 AI Audio Processing
	try {
		const { DeepFilterNet3Core } = await import('deepfilternet3-noise-filter');
		const audioTrack = originalLocalStream.getAudioTracks()[0];
		const settings = audioTrack.getSettings();
		const actualSampleRate = settings.sampleRate || 48000;

		const audioCtx = new window.AudioContext({ sampleRate: actualSampleRate });

		const proc = new DeepFilterNet3Core({
			sampleRate: audioCtx.sampleRate,
			noiseReductionLevel: 80, // High noise gating, but avoids WASM panics at 100+
			assetConfig: {
				cdnUrl: 'https://cdn.laptrinhai.id.vn/deepfilternet3'
			}
		});

		await proc.initialize();
		const procNode = await proc.createAudioWorkletNode(audioCtx);

		const source = audioCtx.createMediaStreamSource(originalLocalStream);
		const destination = audioCtx.createMediaStreamDestination();

		source.connect(procNode);
		procNode.connect(destination);

		// We replace the localStream with this new processed stream so peer connections use it
		localStream = destination.stream;

		// Save these so we can clean them up in leaveVoice
		activeAudioContext = audioCtx;
		activeDeepFilterProc = proc;
	} catch (e) {
		console.warn(
			'Failed to initialize AI Noise Cancellation. Falling back to default WebRTC audio.',
			e
		);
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

	if (originalLocalStream) {
		for (const track of originalLocalStream.getTracks()) track.stop();
		originalLocalStream = null;
	}
	if (localStream) {
		for (const track of localStream.getTracks()) track.stop();
		localStream = null;
	}

	if (activeDeepFilterProc) {
		activeDeepFilterProc.destroy();
		activeDeepFilterProc = null;
	}
	if (activeAudioContext) {
		activeAudioContext.close();
		activeAudioContext = null;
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
	watchingStream = false;
	streamHasAudio = false;
}

export function toggleMute() {
	muted = !muted;
	if (originalLocalStream) {
		for (const track of originalLocalStream.getAudioTracks()) {
			track.enabled = !muted;
		}
	}
	if (localStream && localStream !== originalLocalStream) {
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

export function setStreamResolution(res: StreamResolution) {
	streamResolution = res;
	if (textMode) textMode = false;
}

export function setStreamFps(fps: StreamFps) {
	streamFps = fps;
	if (textMode) textMode = false;
}

export function setTextMode(on: boolean) {
	textMode = on;
	if (on) {
		streamResolution = STREAM_RESOLUTIONS[1]; // 1080p
		streamFps = { label: '5 FPS', value: 5 };
	}
}

export async function startScreenShare(includeAudio: boolean = true) {
	if (streaming || !connected) return;

	const res = streamResolution;
	const fps = textMode ? 5 : streamFps.value;
	const bitrate = computeBitrate(res.width, res.height, fps);

	try {
		localScreenStream = await navigator.mediaDevices.getDisplayMedia({
			video: {
				width: { ideal: res.width },
				height: { ideal: res.height },
				frameRate: { ideal: fps },
				cursor: 'always'
			} as any,
			audio: includeAudio
				? {
						autoGainControl: false,
						echoCancellation: false,
						noiseSuppression: false
					}
				: false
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

	// Add all screen tracks (video + possibly audio) to peer connections
	for (const [peerId, pc] of peerConnections) {
		// Add video track
		const videoSender = pc.addTrack(videoTrack, localScreenStream);

		// Configure bitrate based on chosen quality
		try {
			const params = videoSender.getParameters();
			if (!params.encodings || params.encodings.length === 0) {
				params.encodings = [{}];
			}
			params.encodings[0].maxBitrate = bitrate;
			params.encodings[0].maxFramerate = fps;
			await videoSender.setParameters(params);
		} catch (e) {
			console.warn('Failed to set encoding params for peer', peerId, e);
		}

		// Add audio tracks from screen capture (system audio)
		for (const audioTrack of localScreenStream.getAudioTracks()) {
			pc.addTrack(audioTrack, localScreenStream);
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

	const hasAudio = localScreenStream.getAudioTracks().length > 0;

	streaming = true;
	streamHasAudio = hasAudio;
	const auth = getAuth();
	screenPeerId = auth.user?.id ?? null;
	screenUsername = auth.user?.displayName || auth.user?.username || 'You';
	screenStream = localScreenStream;
	watchingStream = true; // Streamer is always watching their own stream

	// Notify peers via signaling
	ws?.send(JSON.stringify({ type: 'screen-start', hasAudio }));
}

export function stopScreenShare() {
	if (!streaming && !localScreenStream) return;

	// Remove screen tracks from all peer connections
	if (localScreenStream) {
		const allTracks = localScreenStream.getTracks();
		for (const [peerId, pc] of peerConnections) {
			for (const track of allTracks) {
				const sender = pc.getSenders().find((s) => s.track === track);
				if (sender) {
					pc.removeTrack(sender);
				}
			}
			// Renegotiate
			pc.createOffer()
				.then((offer) => pc.setLocalDescription(offer))
				.then(() => {
					ws?.send(JSON.stringify({ type: 'offer', to: peerId, sdp: pc.localDescription?.sdp }));
				})
				.catch((e) => console.warn('Failed to renegotiate after screen stop:', e));
		}
		for (const track of allTracks) track.stop();
		localScreenStream = null;
	}

	streaming = false;
	screenPeerId = null;
	screenUsername = null;
	screenStream = null;
	watchingStream = false;
	streamHasAudio = false;

	// Notify peers
	ws?.send(JSON.stringify({ type: 'screen-stop' }));
}

export function toggleWatchStream() {
	watchingStream = !watchingStream;
}

export function setWatchStream(value: boolean) {
	watchingStream = value;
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
					watchingStream = false;
					streamHasAudio = false;
				}
			}
			break;
		case 'offer':
			if (signal.from && signal.sdp) {
				let pc = peerConnections.get(signal.from);
				if (!pc) {
					pc = await createPeerConnection(signal.from, false);
				}
				await pc.setRemoteDescription(
					new RTCSessionDescription({ type: 'offer', sdp: signal.sdp })
				);
				const answer = await pc.createAnswer();
				await pc.setLocalDescription(answer);
				ws?.send(JSON.stringify({ type: 'answer', to: signal.from, sdp: answer.sdp }));

				// If we're screen sharing, the joiner's offer only had audio.
				// The answer can't introduce new media — so we send a follow-up
				// offer that includes the video track.
				if (localScreenStream && localScreenStream.getVideoTracks().length > 0) {
					try {
						const reoffer = await pc.createOffer();
						await pc.setLocalDescription(reoffer);
						ws?.send(JSON.stringify({ type: 'offer', to: signal.from, sdp: reoffer.sdp }));
					} catch (e) {
						console.warn('Failed to renegotiate screen share for late joiner:', e);
					}
				}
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
				streamHasAudio = signal.hasAudio ?? false;
				// Don't auto-watch — user opts in like Discord
				watchingStream = false;
				// The actual video track will arrive via the ontrack handler
				// after the streamer renegotiates
			}
			break;
		case 'screen-stop':
			if (signal.peerId) {
				screenPeerId = null;
				screenUsername = null;
				screenStream = null;
				watchingStream = false;
				streamHasAudio = false;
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

	// If we are currently screen sharing, add all screen tracks too
	if (localScreenStream) {
		for (const track of localScreenStream.getTracks()) {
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
		const stream = event.streams[0];

		if (track.kind === 'video') {
			// This is a screen share video stream from a peer
			screenStream = stream || new MediaStream([track]);
		} else if (track.kind === 'audio') {
			// Determine if this audio belongs to the screen share or the microphone.
			// 1. If the stream has a video track, it's definitely screen share.
			// 2. If screenStream exists and matches this stream's ID, it's screen share.
			const isScreenShareAudio =
				(stream && stream.getVideoTracks().length > 0) ||
				(screenStream && stream && screenStream.id === stream.id);

			if (isScreenShareAudio) {
				// This is screen share audio — it'll play through the video element.
				// Ensure screenStream includes this audio track.
				if (screenStream && !screenStream.getAudioTracks().includes(track)) {
					screenStream.addTrack(track);
				} else if (!screenStream) {
					screenStream = stream || new MediaStream([track]);
				}
			} else {
				// Regular voice microphone audio
				const audioId = `audio-${peerId}`;
				let audio = document.getElementById(audioId) as HTMLAudioElement;

				if (!audio) {
					audio = new Audio();
					audio.id = audioId;
					audio.autoplay = true;
					document.body.appendChild(audio);
				}

				// Ensure the stream is assigned
				if (audio.srcObject !== stream) {
					audio.srcObject = stream || new MediaStream([track]);
				}

				audio.muted = deafened;
				audio.play().catch((e) => console.warn('Audio play blocked:', e));
			}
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
