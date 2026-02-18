<script lang="ts">
	import ServerSidebar from '$lib/components/ServerSidebar.svelte';
	import ChannelSidebar from '$lib/components/ChannelSidebar.svelte';
	import ChatView from '$lib/components/ChatView.svelte';
	import VoiceView from '$lib/components/VoiceView.svelte';
	import VoiceConnectionBar from '$lib/components/VoiceConnectionBar.svelte';
	import UserBar from '$lib/components/UserBar.svelte';
	import * as api from '$lib/api';
	import type { ServerListItem, Server, Channel } from '$lib/types';
	import { onMount } from 'svelte';

	let servers = $state<ServerListItem[]>([]);
	let selectedServerId = $state<string | null>(null);
	let selectedServer = $state<Server | null>(null);
	let channels = $state<Channel[]>([]);
	let selectedChannel = $state<Channel | null>(null);
	let loadingServers = $state(true);

	onMount(async () => {
		await loadServers();
	});

	async function loadServers() {
		loadingServers = true;
		try {
			servers = await api.getMyServers();
			if (servers.length > 0 && !selectedServerId) {
				await selectServer(servers[0].id);
			}
		} catch (err) {
			console.error('Failed to load servers:', err);
		}
		loadingServers = false;
	}

	async function selectServer(serverId: string) {
		selectedServerId = serverId;
		selectedChannel = null;
		try {
			selectedServer = await api.getServer(serverId);
			channels = await api.getChannels(serverId);
			// Auto-select first text channel
			const firstText = channels.find((c) => c.type === 'TEXT');
			if (firstText) {
				selectedChannel = firstText;
			}
		} catch (err) {
			console.error('Failed to load server:', err);
		}
	}

	function selectChannel(channel: Channel) {
		selectedChannel = channel;
	}

	async function handleServerCreated() {
		await loadServers();
	}

	async function handleServerJoined() {
		await loadServers();
	}

	async function handleChannelCreated() {
		if (selectedServerId) {
			channels = await api.getChannels(selectedServerId);
		}
	}
</script>

<div class="flex h-screen overflow-hidden bg-quirk-bg-darkest">
	<!-- Server sidebar (icon strip) -->
	<ServerSidebar
		{servers}
		{selectedServerId}
		onSelectServer={selectServer}
		onServerCreated={handleServerCreated}
		onServerJoined={handleServerJoined}
	/>

	<!-- Channel sidebar -->
	{#if selectedServer}
		<div class="flex w-60 flex-shrink-0 flex-col border-r border-quirk-border bg-quirk-bg-dark">
			<ChannelSidebar
				server={selectedServer}
				{channels}
				{selectedChannel}
				onSelectChannel={selectChannel}
				onChannelCreated={handleChannelCreated}
			/>
			<VoiceConnectionBar />
			<UserBar />
		</div>
	{/if}

	<!-- Main content -->
	<div class="flex min-w-0 flex-1 flex-col">
		{#if selectedChannel}
			{#if selectedChannel.type === 'TEXT'}
				<ChatView channel={selectedChannel} />
			{:else}
				<VoiceView channel={selectedChannel} />
			{/if}
		{:else if loadingServers}
			<div class="flex flex-1 items-center justify-center">
				<div
					class="h-8 w-8 animate-spin rounded-full border-2 border-quirk-accent border-t-transparent"
				></div>
			</div>
		{:else if servers.length === 0}
			<div class="flex flex-1 flex-col items-center justify-center gap-4 px-8 text-center">
				<div
					class="flex h-20 w-20 items-center justify-center rounded-2xl bg-gradient-to-br from-quirk-accent/20 to-purple-500/20"
				>
					<span class="text-4xl">🚀</span>
				</div>
				<h2 class="text-2xl font-bold text-quirk-text-primary">Welcome to Quirk!</h2>
				<p class="max-w-md text-quirk-text-secondary">
					Create your first server or join one with an invite code using the buttons on the left
					sidebar.
				</p>
			</div>
		{:else}
			<div class="flex flex-1 items-center justify-center text-quirk-text-secondary">
				Select a channel to start chatting
			</div>
		{/if}
	</div>
</div>
