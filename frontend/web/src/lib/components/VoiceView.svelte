<script lang="ts">
	import type { Channel, VoicePeer, VoiceSignal } from '$lib/types';
	import * as api from '$lib/api';
	import { getAuth } from '$lib/auth.svelte';

	let { channel }: { channel: Channel } = $props();

	const auth = getAuth();

	// Voice state
	let connected = $state(false);
	let connecting = $state(false);
	let muted = $state(false);
	let deafened = $state(false);
	let error = $state('');
	let ws = $state<WebSocket | null>(null);
	let localStream = $state<MediaStream | null>(null);
	let peers = $state<Map<string, { username: string; muted: boolean }>>(new Map());
	let peerConnections = $state<Map<string, RTCPeerConnection>>(new Map());

	const turnHost = typeof window !== 'undefined' ? window.location.hostname : 'localhost';
	const ICE_SERVERS: RTCConfiguration = {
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

	// Cleanup when channel changes
	$effect(() => {
		const ch = channel;
		return () => {
			disconnect();
		};
	});

	async function joinVoice() {
		connecting = true;
		error = '';
		try {
			// Get microphone
			localStream = await navigator.mediaDevices.getUserMedia({ audio: true, video: false });
		} catch (err: any) {
			error = 'Microphone access denied. Please allow microphone access and try again.';
			connecting = false;
			return;
		}

		try {
			// Connect signaling
			const socket = api.connectVoice(channel.id);
			if (!socket) {
				error = 'Not authenticated. Please log in again.';
				connecting = false;
				return;
			}

			socket.onopen = () => {
				connected = true;
				connecting = false;
				error = '';
			};

			socket.onmessage = (event) => {
				const signal: VoiceSignal = JSON.parse(event.data);
				handleSignal(signal);
			};

			socket.onerror = () => {
				error =
					'Failed to connect to voice server. Make sure the backend is running and redeployed.';
				connecting = false;
			};

			socket.onclose = (event) => {
				if (connected) {
					// Was connected, now disconnected
					disconnect();
				} else if (connecting) {
					// Connection failed before establishing
					error = `Connection closed (code: ${event.code}). Is the backend deployed with VoiceSignalingEndpoint?`;
					connecting = false;
					// Clean up microphone
					if (localStream) {
						for (const track of localStream.getTracks()) track.stop();
						localStream = null;
					}
				}
			};

			ws = socket;
		} catch (err: any) {
			error = err.message || 'Failed to connect to voice server.';
			connecting = false;
		}
	}

	async function handleSignal(signal: VoiceSignal) {
		switch (signal.type) {
			case 'peers': {
				// Existing peers in the channel — create offers to each
				if (signal.peers) {
					for (const peer of signal.peers) {
						peers.set(peer.id, { username: peer.username, muted: false });
						peers = new Map(peers);
						await createPeerConnection(peer.id, true);
					}
				}
				break;
			}
			case 'peer-join': {
				if (signal.peerId && signal.username) {
					peers.set(signal.peerId, { username: signal.username, muted: false });
					peers = new Map(peers);
					// The new peer will create offers to us
				}
				break;
			}
			case 'peer-leave': {
				if (signal.peerId) {
					peers.delete(signal.peerId);
					peers = new Map(peers);
					const pc = peerConnections.get(signal.peerId);
					if (pc) {
						pc.close();
						peerConnections.delete(signal.peerId);
						peerConnections = new Map(peerConnections);
					}
				}
				break;
			}
			case 'offer': {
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
			}
			case 'answer': {
				if (signal.from && signal.sdp) {
					const pc = peerConnections.get(signal.from);
					if (pc) {
						await pc.setRemoteDescription(
							new RTCSessionDescription({ type: 'answer', sdp: signal.sdp })
						);
					}
				}
				break;
			}
			case 'ice': {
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
			}
			case 'mute': {
				if (signal.peerId !== undefined && signal.muted !== undefined) {
					const peer = peers.get(signal.peerId);
					if (peer) {
						peer.muted = signal.muted;
						peers = new Map(peers);
					}
				}
				break;
			}
		}
	}

	async function createPeerConnection(
		peerId: string,
		isInitiator: boolean
	): Promise<RTCPeerConnection> {
		// Close existing connection if any
		const existing = peerConnections.get(peerId);
		if (existing) {
			existing.close();
		}

		const pc = new RTCPeerConnection(ICE_SERVERS);

		// Add local tracks
		if (localStream) {
			for (const track of localStream.getTracks()) {
				pc.addTrack(track, localStream);
			}
		}

		// Handle ICE candidates — send full candidate object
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

		// Handle remote audio
		pc.ontrack = (event) => {
			const audio = new Audio();
			audio.srcObject = event.streams[0];
			audio.autoplay = true;
			audio.id = `audio-${peerId}`;
			const existingEl = document.getElementById(`audio-${peerId}`);
			if (existingEl) existingEl.remove();
			document.body.appendChild(audio);
			audio.play().catch((e) => console.warn('Audio play blocked:', e));
		};

		peerConnections.set(peerId, pc);
		peerConnections = new Map(peerConnections);

		// If we're the initiator, create and send an offer
		if (isInitiator) {
			const offer = await pc.createOffer();
			await pc.setLocalDescription(offer);
			ws?.send(JSON.stringify({ type: 'offer', to: peerId, sdp: offer.sdp }));
		}

		return pc;
	}

	function toggleMute() {
		muted = !muted;
		if (localStream) {
			for (const track of localStream.getAudioTracks()) {
				track.enabled = !muted;
			}
		}
		ws?.send(JSON.stringify({ type: 'mute', muted }));
	}

	function toggleDeafen() {
		deafened = !deafened;
		// Mute/unmute all remote audio elements
		for (const [peerId] of peers) {
			const audio = document.getElementById(`audio-${peerId}`) as HTMLAudioElement;
			if (audio) {
				audio.muted = deafened;
			}
		}
	}

	function disconnect() {
		// Close all peer connections
		for (const [, pc] of peerConnections) {
			pc.close();
		}
		peerConnections = new Map();
		peers = new Map();

		// Stop local stream
		if (localStream) {
			for (const track of localStream.getTracks()) {
				track.stop();
			}
			localStream = null;
		}

		// Remove all audio elements
		document.querySelectorAll('[id^="audio-"]').forEach((el) => el.remove());

		// Close websocket
		if (ws) {
			ws.close();
			ws = null;
		}

		connected = false;
		connecting = false;
		muted = false;
		deafened = false;
		error = '';
	}
</script>

<div class="flex flex-1 flex-col overflow-hidden">
	<!-- Channel header -->
	<div class="flex h-12 shrink-0 items-center border-b border-quirk-border px-4">
		<svg
			class="mr-2 h-5 w-5 text-quirk-text-muted"
			fill="none"
			viewBox="0 0 24 24"
			stroke="currentColor"
			stroke-width="1.5"
		>
			<path
				stroke-linecap="round"
				stroke-linejoin="round"
				d="M19.114 5.636a9 9 0 010 12.728M16.463 8.288a5.25 5.25 0 010 7.424M6.75 8.25l4.72-4.72a.75.75 0 011.28.53v15.88a.75.75 0 01-1.28.53l-4.72-4.72H4.51c-.88 0-1.704-.507-1.938-1.354A9.01 9.01 0 012.25 12c0-.83.112-1.633.322-2.396C2.806 8.756 3.63 8.25 4.51 8.25H6.75z"
			/>
		</svg>
		<h3 class="text-sm font-semibold text-quirk-text-primary">{channel.name}</h3>
		{#if connected}
			<span
				class="ml-3 rounded-full bg-quirk-success/15 px-2 py-0.5 text-[11px] font-medium text-quirk-success"
				>Connected</span
			>
		{/if}
	</div>

	<!-- Main area -->
	<div class="flex flex-1 flex-col items-center justify-center gap-6 p-8">
		{#if !connected && !connecting}
			<!-- Join prompt -->
			<div
				class="flex h-24 w-24 items-center justify-center rounded-3xl bg-linear-to-br from-quirk-accent/20 to-purple-500/20"
			>
				<svg
					class="h-12 w-12 text-quirk-accent"
					fill="none"
					viewBox="0 0 24 24"
					stroke="currentColor"
					stroke-width="1.5"
				>
					<path
						stroke-linecap="round"
						stroke-linejoin="round"
						d="M19.114 5.636a9 9 0 010 12.728M16.463 8.288a5.25 5.25 0 010 7.424M6.75 8.25l4.72-4.72a.75.75 0 011.28.53v15.88a.75.75 0 01-1.28.53l-4.72-4.72H4.51c-.88 0-1.704-.507-1.938-1.354A9.01 9.01 0 012.25 12c0-.83.112-1.633.322-2.396C2.806 8.756 3.63 8.25 4.51 8.25H6.75z"
					/>
				</svg>
			</div>
			<div class="text-center">
				<h2 class="mb-2 text-2xl font-bold text-quirk-text-primary">{channel.name}</h2>
				<p class="mb-6 max-w-md text-quirk-text-secondary">
					Click below to join this voice channel. Your microphone will be requested.
				</p>
			</div>

			{#if error}
				<div
					class="mb-2 w-full max-w-md rounded-lg border border-quirk-danger/30 bg-quirk-danger/10 px-4 py-3 text-center text-sm text-quirk-danger"
				>
					{error}
				</div>
			{/if}

			<button
				onclick={joinVoice}
				class="cursor-pointer rounded-xl bg-linear-to-r from-quirk-accent to-purple-500 px-8 py-3 font-semibold text-white shadow-lg shadow-quirk-accent-glow transition hover:from-quirk-accent-hover hover:to-purple-400 hover:shadow-xl"
			>
				🎙️ Join Voice
			</button>
		{:else if connecting}
			<!-- Connecting -->
			<div class="flex flex-col items-center gap-4">
				<div
					class="h-10 w-10 animate-spin rounded-full border-3 border-quirk-accent border-t-transparent"
				></div>
				<p class="text-quirk-text-secondary">Connecting...</p>
			</div>
		{:else}
			<!-- Connected view -->
			<div class="flex w-full max-w-2xl flex-col items-center gap-8">
				<!-- Participants grid -->
				<div class="flex flex-wrap justify-center gap-6">
					<!-- Self -->
					<div class="flex flex-col items-center gap-2">
						<div class="relative">
							<div
								class="flex h-20 w-20 items-center justify-center rounded-full bg-linear-to-br from-quirk-accent to-purple-500 text-2xl font-bold text-white ring-3 {muted
									? 'ring-quirk-danger/50'
									: 'ring-quirk-success/50'}"
							>
								{auth.user?.username?.charAt(0).toUpperCase() || '?'}
							</div>
							{#if muted}
								<div
									class="absolute -right-1 -bottom-1 flex h-7 w-7 items-center justify-center rounded-full bg-quirk-danger text-white"
								>
									<svg
										class="h-4 w-4"
										fill="none"
										viewBox="0 0 24 24"
										stroke="currentColor"
										stroke-width="2"
									>
										<path
											stroke-linecap="round"
											stroke-linejoin="round"
											d="M5.586 15H4a1 1 0 01-1-1v-4a1 1 0 011-1h1.586l4.707-4.707C10.923 3.663 12 4.109 12 5v14c0 .891-1.077 1.337-1.707.707L5.586 15z"
										/>
										<path
											stroke-linecap="round"
											stroke-linejoin="round"
											d="M17 14l2-2m0 0l2-2m-2 2l-2-2m2 2l2 2"
										/>
									</svg>
								</div>
							{/if}
						</div>
						<span class="text-sm font-medium text-quirk-text-primary"
							>{auth.user?.displayName || auth.user?.username}</span
						>
						<span class="text-[11px] text-quirk-text-muted">(You)</span>
					</div>

					<!-- Other peers -->
					{#each [...peers.entries()] as [peerId, peer] (peerId)}
						<div class="flex flex-col items-center gap-2">
							<div class="relative">
								<div
									class="flex h-20 w-20 items-center justify-center rounded-full bg-linear-to-br from-emerald-500 to-teal-500 text-2xl font-bold text-white ring-3 {peer.muted
										? 'ring-quirk-danger/50'
										: 'ring-quirk-success/50'}"
								>
									{peer.username.charAt(0).toUpperCase()}
								</div>
								{#if peer.muted}
									<div
										class="absolute -right-1 -bottom-1 flex h-7 w-7 items-center justify-center rounded-full bg-quirk-danger text-white"
									>
										<svg
											class="h-4 w-4"
											fill="none"
											viewBox="0 0 24 24"
											stroke="currentColor"
											stroke-width="2"
										>
											<path
												stroke-linecap="round"
												stroke-linejoin="round"
												d="M5.586 15H4a1 1 0 01-1-1v-4a1 1 0 011-1h1.586l4.707-4.707C10.923 3.663 12 4.109 12 5v14c0 .891-1.077 1.337-1.707.707L5.586 15z"
											/>
											<path
												stroke-linecap="round"
												stroke-linejoin="round"
												d="M17 14l2-2m0 0l2-2m-2 2l-2-2m2 2l2 2"
											/>
										</svg>
									</div>
								{/if}
							</div>
							<span class="text-sm font-medium text-quirk-text-primary">{peer.username}</span>
						</div>
					{/each}
				</div>

				<!-- Controls -->
				<div class="flex items-center gap-4">
					<!-- Mute -->
					<button
						onclick={toggleMute}
						title={muted ? 'Unmute' : 'Mute'}
						class="flex h-14 w-14 cursor-pointer items-center justify-center rounded-full transition
							{muted
							? 'bg-quirk-danger text-white hover:bg-quirk-danger/80'
							: 'bg-quirk-bg-lighter text-quirk-text-primary hover:bg-quirk-bg-hover'}"
					>
						{#if muted}
							<svg
								class="h-6 w-6"
								fill="none"
								viewBox="0 0 24 24"
								stroke="currentColor"
								stroke-width="2"
							>
								<path
									stroke-linecap="round"
									stroke-linejoin="round"
									d="M19 19L17.591 17.591L5.409 5.409L4 4"
								/>
								<path
									stroke-linecap="round"
									stroke-linejoin="round"
									d="M12 18.75C8.83 18.75 6.25 16.17 6.25 13V12M17.75 12v1c0 .768-.152 1.5-.427 2.169M12 14.25a2.25 2.25 0 002.25-2.25V7.5a2.25 2.25 0 00-4.5 0v1"
								/>
							</svg>
						{:else}
							<svg
								class="h-6 w-6"
								fill="none"
								viewBox="0 0 24 24"
								stroke="currentColor"
								stroke-width="2"
							>
								<path
									stroke-linecap="round"
									stroke-linejoin="round"
									d="M12 18.75a6 6 0 006-6v-1.5m-6 7.5a6 6 0 01-6-6v-1.5m6 7.5v3.75m-3.75 0h7.5M12 15.75a3 3 0 01-3-3V4.5a3 3 0 116 0v8.25a3 3 0 01-3 3z"
								/>
							</svg>
						{/if}
					</button>

					<!-- Deafen -->
					<button
						onclick={toggleDeafen}
						title={deafened ? 'Undeafen' : 'Deafen'}
						class="flex h-14 w-14 cursor-pointer items-center justify-center rounded-full transition
							{deafened
							? 'bg-quirk-danger text-white hover:bg-quirk-danger/80'
							: 'bg-quirk-bg-lighter text-quirk-text-primary hover:bg-quirk-bg-hover'}"
					>
						{#if deafened}
							<svg
								class="h-6 w-6"
								fill="none"
								viewBox="0 0 24 24"
								stroke="currentColor"
								stroke-width="2"
							>
								<path
									stroke-linecap="round"
									stroke-linejoin="round"
									d="M5.586 15H4a1 1 0 01-1-1v-4a1 1 0 011-1h1.586l4.707-4.707C10.923 3.663 12 4.109 12 5v14c0 .891-1.077 1.337-1.707.707L5.586 15z"
								/>
								<path
									stroke-linecap="round"
									stroke-linejoin="round"
									d="M17 14l2-2m0 0l2-2m-2 2l-2-2m2 2l2 2"
								/>
							</svg>
						{:else}
							<svg
								class="h-6 w-6"
								fill="none"
								viewBox="0 0 24 24"
								stroke="currentColor"
								stroke-width="2"
							>
								<path
									stroke-linecap="round"
									stroke-linejoin="round"
									d="M19.114 5.636a9 9 0 010 12.728M16.463 8.288a5.25 5.25 0 010 7.424M6.75 8.25l4.72-4.72a.75.75 0 011.28.53v15.88a.75.75 0 01-1.28.53l-4.72-4.72H4.51c-.88 0-1.704-.507-1.938-1.354A9.01 9.01 0 012.25 12c0-.83.112-1.633.322-2.396C2.806 8.756 3.63 8.25 4.51 8.25H6.75z"
								/>
							</svg>
						{/if}
					</button>

					<!-- Disconnect -->
					<button
						onclick={disconnect}
						title="Disconnect"
						class="flex h-14 w-14 cursor-pointer items-center justify-center rounded-full bg-quirk-danger text-white transition hover:bg-quirk-danger/80"
					>
						<svg
							class="h-6 w-6"
							fill="none"
							viewBox="0 0 24 24"
							stroke="currentColor"
							stroke-width="2"
						>
							<path
								stroke-linecap="round"
								stroke-linejoin="round"
								d="M15.536 8.464a5 5 0 010 7.072m2.828-9.9a9 9 0 010 12.728M5.586 15H4a1 1 0 01-1-1v-4a1 1 0 011-1h1.586l4.707-4.707C10.923 3.663 12 4.109 12 5v14c0 .891-1.077 1.337-1.707.707L5.586 15z"
							/>
						</svg>
					</button>
				</div>
			</div>
		{/if}
	</div>
</div>
