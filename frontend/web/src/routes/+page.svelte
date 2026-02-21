<script lang="ts">
	import ServerSidebar from '$lib/components/ServerSidebar.svelte';
	import ChannelSidebar from '$lib/components/ChannelSidebar.svelte';
	import ChatView from '$lib/components/ChatView.svelte';
	import VoiceView from '$lib/components/VoiceView.svelte';
	import VoiceConnectionBar from '$lib/components/VoiceConnectionBar.svelte';
	import UserBar from '$lib/components/UserBar.svelte';
	import FriendsView from '$lib/components/FriendsView.svelte';
	import DMSidebar from '$lib/components/DMSidebar.svelte';
	import ServerMembersList from '$lib/components/ServerMembersList.svelte';
	import * as api from '$lib/api';
	import type { ServerListItem, Server, Channel, ServerMember, User } from '$lib/types';
	import { onMount } from 'svelte';
	import { Loader2 } from '@lucide/svelte';

	let servers = $state<ServerListItem[]>([]);
	let selectedServerId = $state<string | null>(null);
	let selectedServer = $state<Server | null>(null);
	let channels = $state<Channel[]>([]);
	let dms = $state<Channel[]>([]);
	let selectedChannel = $state<Channel | null>(null);
	let loadingServers = $state(true);
	let currentUser = $state<User | null>(null);
	let serverMembers = $state<ServerMember[]>([]);

	onMount(async () => {
		try {
			currentUser = await api.getMe();
		} catch (err) {
			console.error('Failed to load current user:', err);
		}
		await loadServers();
	});

	async function loadServers() {
		console.log('Loading servers...');
		loadingServers = true;
		try {
			const [loadedServers, loadedDMs] = await Promise.all([api.getMyServers(), api.getDMs()]);
			servers = loadedServers;
			dms = loadedDMs;
			console.log('Servers loaded:', servers.length);
			if (servers.length > 0 && !selectedServerId) {
				await selectServer(servers[0].id);
			}
		} catch (err) {
			console.error('Failed to load servers/DMs:', err);
		} finally {
			loadingServers = false;
			console.log('loadingServers set to false');
		}
	}

	async function selectServer(serverId: string | null) {
		console.log('Selecting server:', serverId);
		selectedServerId = serverId;
		selectedChannel = null;
		selectedServer = null;

		if (serverId === null) {
			// Home/DMs selected
			try {
				dms = await api.getDMs();
			} catch (err) {
				console.error('Failed to load DMs:', err);
			}
			return;
		}

		try {
			const [serverData, serverChannels, members] = await Promise.all([
				api.getServer(serverId),
				api.getChannels(serverId),
				api.getServerMembers(serverId)
			]);

			console.log('Server data & channels loaded');
			selectedServer = serverData;
			channels = serverChannels;
			serverMembers = members;

			// Populate initial presence and voice channel states
			for (const m of members) {
				import('$lib/presence.svelte').then(({ presence }) => {
					presence.updateStatus(m.id, m.status);
					presence.updateVoiceChannel(m.id, m.voiceChannelId || null);
				});
			}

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

	function handleStartDM(dmChannel: Channel) {
		// Ensure it's in our DM list
		if (!dms.find((d) => d.id === dmChannel.id)) {
			dms = [dmChannel, ...dms];
		}
		selectedChannel = dmChannel;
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

	async function handleServerLeft() {
		await selectServer(null);
		await loadServers();
	}
</script>

<div class="flex h-screen overflow-hidden bg-background text-foreground">
	<!-- Server sidebar (icon strip) -->
	<ServerSidebar
		{servers}
		{selectedServerId}
		onSelectServer={selectServer}
		onServerCreated={handleServerCreated}
		onServerJoined={handleServerJoined}
		onServerLeft={handleServerLeft}
	/>

	<!-- Channel sidebar -->
	{#if selectedServer}
		<div
			class="flex w-60 shrink-0 flex-col border-r border-border bg-sidebar text-sidebar-foreground"
		>
			<ChannelSidebar
				server={selectedServer}
				{channels}
				{serverMembers}
				{selectedChannel}
				onSelectChannel={selectChannel}
				onChannelCreated={handleChannelCreated}
			/>
			<VoiceConnectionBar />
			<UserBar />
		</div>
	{:else if selectedServerId === null && !loadingServers}
		<div
			class="flex w-60 shrink-0 flex-col border-r border-border bg-sidebar text-sidebar-foreground"
		>
			<DMSidebar {dms} {selectedChannel} onSelectChannel={selectChannel} />
			<VoiceConnectionBar />
			<UserBar />
		</div>
	{/if}

	<!-- Main content -->
	<div class="flex min-w-0 flex-1 flex-col">
		<div class="flex flex-1 overflow-hidden">
			<!-- Main Chat/Voice Area -->
			<div class="flex flex-1 flex-col overflow-hidden">
				{#if selectedServer}
					{#if selectedChannel}
						{#if selectedChannel.type === 'TEXT'}
							<ChatView channel={selectedChannel} />
						{:else}
							<VoiceView channel={selectedChannel} />
						{/if}
					{:else}
						<div class="flex flex-1 items-center justify-center text-muted-foreground">
							Select a channel to start chatting
						</div>
					{/if}
				{:else if !loadingServers}
					<!-- Home / DMs View -->
					{#if selectedChannel && selectedChannel.type === 'DM'}
						<ChatView channel={selectedChannel} />
					{:else}
						<FriendsView onStartDM={handleStartDM} />
					{/if}
				{:else if loadingServers}
					<div class="flex flex-1 items-center justify-center">
						<Loader2 class="h-8 w-8 animate-spin text-primary" />
					</div>
				{:else if servers.length === 0}
					<div class="flex flex-1 flex-col items-center justify-center gap-4 px-8 text-center">
						<div class="flex h-20 w-20 items-center justify-center rounded-2xl bg-primary/20">
							<span class="text-4xl">🚀</span>
						</div>
						<h2 class="text-2xl font-bold text-foreground">Welcome to Quirk!</h2>
						<p class="max-w-md text-muted-foreground">
							Create your first server or join one with an invite code using the buttons on the left
							sidebar.
						</p>
					</div>
				{/if}
			</div>

			<!-- Right Sidebar: Server Members -->
			{#if selectedServer && currentUser}
				<ServerMembersList
					members={serverMembers}
					serverId={selectedServer.id}
					{currentUser}
					onMemberKicked={(kickedId) => {
						serverMembers = serverMembers.filter((m) => m.id !== kickedId);
					}}
				/>
			{/if}
		</div>
	</div>
</div>
