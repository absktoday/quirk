<script lang="ts">
	import type { Channel } from '$lib/types';
	import { getAuth } from '$lib/auth.svelte';
	import { getVoiceState, joinVoice, leaveVoice, toggleMute, toggleDeafen } from '$lib/voice.svelte';

	let { channel }: { channel: Channel } = $props();

	const auth = getAuth();
	const voice = getVoiceState();

	// Check if we are in THIS channel
	const isThisChannel = $derived(voice.currentChannel?.id === channel.id);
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
		{#if voice.connected && isThisChannel}
			<span
				class="ml-3 rounded-full bg-quirk-success/15 px-2 py-0.5 text-[11px] font-medium text-quirk-success"
				>Connected</span
			>
		{/if}
	</div>

	<!-- Main area -->
	<div class="flex flex-1 flex-col items-center justify-center gap-6 p-8">
		{#if (!voice.connected || !isThisChannel) && !voice.connecting}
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
					{#if voice.connected}
						You are currently in <strong>{voice.currentChannel?.name}</strong>. Joining this channel will disconnect you from your current one.
					{:else}
						Click below to join this voice channel. Your microphone will be requested.
					{/if}
				</p>
			</div>

			{#if voice.error}
				<div
					class="mb-2 w-full max-w-md rounded-lg border border-quirk-danger/30 bg-quirk-danger/10 px-4 py-3 text-center text-sm text-quirk-danger"
				>
					{voice.error}
				</div>
			{/if}

			<button
				onclick={() => joinVoice(channel)}
				class="cursor-pointer rounded-xl bg-linear-to-r from-quirk-accent to-purple-500 px-8 py-3 font-semibold text-white shadow-lg shadow-quirk-accent-glow transition hover:from-quirk-accent-hover hover:to-purple-400 hover:shadow-xl"
			>
				🎙️ {voice.connected ? 'Switch to Voice' : 'Join Voice'}
			</button>
		{:else if voice.connecting && isThisChannel}
			<!-- Connecting -->
			<div class="flex flex-col items-center gap-4">
				<div
					class="h-10 w-10 animate-spin rounded-full border-3 border-quirk-accent border-t-transparent"
				></div>
				<p class="text-quirk-text-secondary">Connecting...</p>
			</div>
		{:else if voice.connected && isThisChannel}
			<!-- Connected view -->
			<div class="flex w-full max-w-2xl flex-col items-center gap-8">
				<!-- Participants grid -->
				<div class="flex flex-wrap justify-center gap-6">
					<!-- Self -->
					<div class="flex flex-col items-center gap-2">
						<div class="relative">
							<div
								class="flex h-20 w-20 items-center justify-center rounded-full bg-linear-to-br from-quirk-accent to-purple-500 text-2xl font-bold text-white ring-3 {voice.muted
									? 'ring-quirk-danger/50'
									: 'ring-quirk-success/50'}"
							>
								{auth.user?.username?.charAt(0).toUpperCase() || '?'}
							</div>
							{#if voice.muted}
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
					{#each [...voice.peers.entries()] as [peerId, peer] (peerId)}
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
						title={voice.muted ? 'Unmute' : 'Mute'}
						class="flex h-14 w-14 cursor-pointer items-center justify-center rounded-full transition
							{voice.muted
							? 'bg-quirk-danger text-white hover:bg-quirk-danger/80'
							: 'bg-quirk-bg-lighter text-quirk-text-primary hover:bg-quirk-bg-hover'}"
					>
						{#if voice.muted}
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
						title={voice.deafened ? 'Undeafen' : 'Deafen'}
						class="flex h-14 w-14 cursor-pointer items-center justify-center rounded-full transition
							{voice.deafened
							? 'bg-quirk-danger text-white hover:bg-quirk-danger/80'
							: 'bg-quirk-bg-lighter text-quirk-text-primary hover:bg-quirk-bg-hover'}"
					>
						{#if voice.deafened}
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
						onclick={leaveVoice}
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
		{:else if voice.connected && !isThisChannel}
			<!-- Shows "In another channel" message -->
			<div class="text-center">
				<p class="text-quirk-text-secondary">
					You are in <strong>{voice.currentChannel?.name}</strong>.
				</p>
				<button
					onclick={() => joinVoice(channel)}
					class="mt-4 cursor-pointer rounded-xl bg-quirk-accent px-6 py-2 font-semibold text-white transition hover:bg-quirk-accent-hover"
				>
					Switch to this channel
				</button>
			</div>
		{/if}
	</div>
</div>
