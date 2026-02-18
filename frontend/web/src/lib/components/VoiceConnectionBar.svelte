<script lang="ts">
	import { getVoiceState, leaveVoice, toggleMute, toggleDeafen } from '$lib/voice.svelte';

	const voice = getVoiceState();
</script>

{#if voice.connected || voice.connecting}
	<div class="flex flex-col border-t border-quirk-border bg-quirk-bg-darker px-3 py-2">
		<div class="flex items-center justify-between mb-2">
			<div class="flex flex-col min-w-0">
				<div class="flex items-center gap-1.5 text-quirk-success">
					<div class="h-2.5 w-2.5 rounded-full bg-quirk-success animate-pulse"></div>
					<span class="text-[12px] font-bold uppercase tracking-tight">Voice Connected</span>
				</div>
				<div class="truncate text-[13px] text-quirk-text-muted">
					{voice.currentChannel?.name}
				</div>
			</div>
			<button
				onclick={leaveVoice}
				title="Disconnect"
				class="group flex h-8 w-8 items-center justify-center rounded-lg text-quirk-text-muted transition hover:bg-quirk-danger/10 hover:text-quirk-danger"
			>
				<svg class="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
					<path stroke-linecap="round" stroke-linejoin="round" d="M15.536 8.464a5 5 0 010 7.072m2.828-9.9m-11.314 0a9 9 0 010 12.728M5.586 15H4a1 1 0 01-1-1v-4a1 1 0 011-1h1.586l4.707-4.707C10.923 3.663 12 4.109 12 5v14c0 .891-1.077 1.337-1.707.707L5.586 15z" />
				</svg>
			</button>
		</div>

		<div class="flex items-center gap-1">
			<button
				onclick={toggleMute}
				class="flex flex-1 items-center justify-center rounded-md py-1.5 text-quirk-text-secondary transition hover:bg-quirk-bg-hover {voice.muted ? 'text-quirk-danger' : ''}"
				title={voice.muted ? 'Unmute' : 'Mute'}
			>
				{#if voice.muted}
					<svg class="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
						<path stroke-linecap="round" stroke-linejoin="round" d="M19 19L17.591 17.591L5.409 5.409L4 4" />
						<path stroke-linecap="round" stroke-linejoin="round" d="M12 18.75C8.83 18.75 6.25 16.17 6.25 13V12M17.75 12v1c0 .768-.152 1.5-.427 2.169M12 14.25a2.25 2.25 0 002.25-2.25V7.5a2.25 2.25 0 00-4.5 0v1" />
					</svg>
				{:else}
					<svg class="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
						<path stroke-linecap="round" stroke-linejoin="round" d="M12 18.75a6 6 0 006-6v-1.5m-6 7.5a6 6 0 01-6-6v-1.5m6 7.5v3.75m-3.75 0h7.5M12 15.75a3 3 0 01-3-3V4.5a3 3 0 116 0v8.25a3 3 0 01-3 3z" />
					</svg>
				{/if}
			</button>
			<button
				onclick={toggleDeafen}
				class="flex flex-1 items-center justify-center rounded-md py-1.5 text-quirk-text-secondary transition hover:bg-quirk-bg-hover {voice.deafened ? 'text-quirk-danger' : ''}"
				title={voice.deafened ? 'Undeafen' : 'Deafen'}
			>
				{#if voice.deafened}
					<svg class="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
						<path stroke-linecap="round" stroke-linejoin="round" d="M5.586 15H4a1 1 0 01-1-1v-4a1 1 0 011-1h1.586l4.707-4.707C10.923 3.663 12 4.109 12 5v14c0 .891-1.077 1.337-1.707.707L5.586 15z" />
						<path stroke-linecap="round" stroke-linejoin="round" d="M17 14l2-2m0 0l2-2m-2 2l-2-2m2 2l2 2" />
					</svg>
				{:else}
					<svg class="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
						<path stroke-linecap="round" stroke-linejoin="round" d="M19.114 5.636a9 9 0 010 12.728M16.463 8.288a5.25 5.25 0 010 7.424M6.75 8.25l4.72-4.72a.75.75 0 011.28.53v15.88a.75.75 0 01-1.28.53l-4.72-4.72H4.51c-.88 0-1.704-.507-1.938-1.354A9.01 9.01 0 012.25 12c0-.83.112-1.633.322-2.396C2.806 8.756 3.63 8.25 4.51 8.25H6.75z" />
					</svg>
				{/if}
			</button>
		</div>
	</div>
{/if}
