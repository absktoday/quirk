<script lang="ts">
	import type { Server, Channel } from '$lib/types';
	import * as api from '$lib/api';

	let {
		server,
		channels,
		selectedChannel,
		onSelectChannel,
		onChannelCreated
	}: {
		server: Server;
		channels: Channel[];
		selectedChannel: Channel | null;
		onSelectChannel: (ch: Channel) => void;
		onChannelCreated: () => void;
	} = $props();

	let showCreate = $state(false);
	let newName = $state('');
	let newType = $state<'TEXT' | 'VOICE'>('TEXT');
	let creating = $state(false);

	const textChannels = $derived(channels.filter((c) => c.type === 'TEXT'));
	const voiceChannels = $derived(channels.filter((c) => c.type === 'VOICE'));

	async function handleCreate() {
		if (!newName.trim()) return;
		creating = true;
		try {
			await api.createChannel(server.id, newName.trim(), newType);
			newName = '';
			showCreate = false;
			onChannelCreated();
		} catch (err) {
			console.error(err);
		}
		creating = false;
	}
</script>

<div class="flex flex-1 flex-col overflow-hidden">
	<!-- Server name header -->
	<div
		class="flex h-12 flex-shrink-0 items-center justify-between border-b border-quirk-border px-4"
	>
		<h2 class="truncate text-sm font-semibold text-quirk-text-primary">{server.name}</h2>
		<!-- Invite code tooltip area -->
		<button
			onclick={() => {
				navigator.clipboard.writeText(server.inviteCode);
			}}
			class="cursor-pointer rounded p-1 text-quirk-text-muted transition hover:bg-quirk-bg-lighter hover:text-quirk-text-secondary"
			title="Copy invite code: {server.inviteCode}"
		>
			<svg class="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
				<path
					stroke-linecap="round"
					stroke-linejoin="round"
					d="M18 9v3m0 0v3m0-3h3m-3 0h-3m-2-5a4 4 0 11-8 0 4 4 0 018 0zM3 20a6 6 0 0112 0v1H3v-1z"
				/>
			</svg>
		</button>
	</div>

	<!-- Channels -->
	<div class="flex-1 overflow-y-auto px-2 pt-4">
		<!-- Text channels -->
		<div class="mb-4">
			<div class="flex items-center justify-between px-2 pb-1">
				<span class="text-[11px] font-semibold tracking-wide text-quirk-text-muted uppercase"
					>Text Channels</span
				>
				<button
					onclick={() => {
						showCreate = true;
						newType = 'TEXT';
					}}
					class="cursor-pointer rounded p-0.5 text-quirk-text-muted transition hover:text-quirk-text-secondary"
					title="Create text channel"
				>
					<svg
						class="h-4 w-4"
						fill="none"
						viewBox="0 0 24 24"
						stroke="currentColor"
						stroke-width="2"
					>
						<path stroke-linecap="round" stroke-linejoin="round" d="M12 4v16m8-8H4" />
					</svg>
				</button>
			</div>
			{#each textChannels as channel (channel.id)}
				{@const isSelected = selectedChannel?.id === channel.id}
				<button
					onclick={() => onSelectChannel(channel)}
					class="group flex w-full cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 text-left transition
						{isSelected
						? 'bg-quirk-bg-lighter text-quirk-text-primary'
						: 'text-quirk-text-secondary hover:bg-quirk-bg-light/50 hover:text-quirk-text-primary'}"
				>
					<span class="text-lg text-quirk-text-muted">#</span>
					<span class="truncate text-sm">{channel.name}</span>
				</button>
			{/each}
		</div>

		<!-- Voice channels -->
		<div>
			<div class="flex items-center justify-between px-2 pb-1">
				<span class="text-[11px] font-semibold tracking-wide text-quirk-text-muted uppercase"
					>Voice Channels</span
				>
				<button
					onclick={() => {
						showCreate = true;
						newType = 'VOICE';
					}}
					class="cursor-pointer rounded p-0.5 text-quirk-text-muted transition hover:text-quirk-text-secondary"
					title="Create voice channel"
				>
					<svg
						class="h-4 w-4"
						fill="none"
						viewBox="0 0 24 24"
						stroke="currentColor"
						stroke-width="2"
					>
						<path stroke-linecap="round" stroke-linejoin="round" d="M12 4v16m8-8H4" />
					</svg>
				</button>
			</div>
			{#each voiceChannels as channel (channel.id)}
				{@const isSelected = selectedChannel?.id === channel.id}
				<button
					onclick={() => onSelectChannel(channel)}
					class="group flex w-full cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 text-left transition
						{isSelected
						? 'bg-quirk-bg-lighter text-quirk-text-primary'
						: 'text-quirk-text-secondary hover:bg-quirk-bg-light/50 hover:text-quirk-text-primary'}"
				>
					<svg
						class="h-5 w-5 flex-shrink-0 text-quirk-text-muted"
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
					<span class="truncate text-sm">{channel.name}</span>
				</button>
			{/each}
		</div>
	</div>
</div>

<!-- Create channel inline popover -->
{#if showCreate}
	<div
		class="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm"
		role="dialog"
	>
		<div
			class="w-full max-w-sm rounded-xl border border-quirk-border bg-quirk-bg-dark p-6 shadow-2xl"
		>
			<h3 class="mb-4 text-lg font-bold text-quirk-text-primary">
				Create {newType === 'TEXT' ? 'text' : 'voice'} channel
			</h3>
			<form
				onsubmit={(e) => {
					e.preventDefault();
					handleCreate();
				}}
			>
				<input
					type="text"
					bind:value={newName}
					placeholder={newType === 'TEXT' ? 'new-channel' : 'Voice Room'}
					class="mb-4 w-full rounded-lg border border-quirk-border bg-quirk-bg-medium px-4 py-2.5 text-quirk-text-primary placeholder-quirk-text-muted transition focus:border-quirk-accent focus:ring-1 focus:ring-quirk-accent focus:outline-none"
				/>
				<div class="flex justify-end gap-3">
					<button
						type="button"
						onclick={() => (showCreate = false)}
						class="cursor-pointer rounded-lg px-4 py-2 text-sm text-quirk-text-secondary hover:text-quirk-text-primary"
						>Cancel</button
					>
					<button
						type="submit"
						disabled={creating || !newName.trim()}
						class="cursor-pointer rounded-lg bg-quirk-accent px-5 py-2 text-sm font-semibold text-white hover:bg-quirk-accent-hover disabled:opacity-50"
					>
						{creating ? 'Creating...' : 'Create'}
					</button>
				</div>
			</form>
		</div>
	</div>
{/if}
