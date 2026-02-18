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
	import { Loader2 } from '@lucide/svelte';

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
		console.log('Loading servers...');
		loadingServers = true;
		try {
			servers = await api.getMyServers();
			console.log('Servers loaded:', servers.length);
			if (servers.length > 0 && !selectedServerId) {
				await selectServer(servers[0].id);
			}
		} catch (err) {
			console.error('Failed to load servers:', err);
		} finally {
			loadingServers = false;
			console.log('loadingServers set to false');
		}
	}

	async function selectServer(serverId: string) {
		console.log('Selecting server:', serverId);
		selectedServerId = serverId;
		selectedChannel = null;
		selectedServer = null;
		try {
			const [serverData, serverChannels] = await Promise.all([
				api.getServer(serverId),
				api.getChannels(serverId)
			]);

			console.log('Server data & channels loaded');
			selectedServer = serverData;
			channels = serverChannels;

			// Auto-select first text channel if none selected
			if (channels.length > 0) {
				const firstText = channels.find((c) => c.type === 'TEXT');
				if (firstText) {
					selectedChannel = firstText;
					console.log('Auto-selected channel:', selectedChannel.name);
				} else {
					selectedChannel = channels[0];
					console.log('No text channel, selected:', selectedChannel.name);
				}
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

<div
	class="flex h-screen overflow-hidden bg-quirk-bg-darkest text-quirk-text-primary"
	style="background-color: #0b0c0f;"
>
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
		<div class="flex w-60 shrink-0 flex-col border-r border-quirk-border bg-quirk-bg-dark">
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
				<Loader2 class="h-8 w-8 animate-spin text-quirk-accent" />
			</div>
		{:else if servers.length === 0}
			<div class="flex flex-1 flex-col items-center justify-center gap-4 px-8 text-center">
				<div
					class="flex h-20 w-20 items-center justify-center rounded-2xl bg-linear-to-br from-quirk-accent/20 to-purple-500/20"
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
