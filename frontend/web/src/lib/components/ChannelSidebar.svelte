<script lang="ts">
	import type { Server, Channel } from '$lib/types';
	import * as api from '$lib/api';
	import { ScrollArea } from '$lib/components/ui/scroll-area';
	import { Button } from '$lib/components/ui/button';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import * as Dialog from '$lib/components/ui/dialog';
	import * as ContextMenu from '$lib/components/ui/context-menu';
	import { Input } from '$lib/components/ui/input';
	import { Hash, Volume2, Plus, UserPlus, Trash2, Pencil } from '@lucide/svelte';
	import { getAuth } from '$lib/auth.svelte';
	import { presence } from '$lib/presence.svelte';
	import { joinVoice } from '$lib/voice.svelte';
	import type { ServerMember } from '$lib/types';

	let {
		server,
		channels,
		serverMembers,
		selectedChannel,
		onSelectChannel,
		onChannelCreated
	}: {
		server: Server;
		channels: Channel[];
		serverMembers: ServerMember[];
		selectedChannel: Channel | null;
		onSelectChannel: (ch: Channel) => void;
		onChannelCreated: () => void;
	} = $props();

	let showCreate = $state(false);
	let newName = $state('');
	let newType = $state<'TEXT' | 'VOICE'>('TEXT');
	let creating = $state(false);

	let showDelete = $state(false);
	let deletingChannel = $state<Channel | null>(null);
	let deleting = $state(false);

	let showRename = $state(false);
	let renamingChannel = $state<Channel | null>(null);
	let renameName = $state('');
	let renaming = $state(false);

	const auth = getAuth();
	const isOwner = $derived(server.ownerId === auth.user?.id);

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

	async function handleDelete() {
		if (!deletingChannel) return;
		deleting = true;
		try {
			await api.deleteChannel(server.id, deletingChannel.id);
			showDelete = false;
			deletingChannel = null;
			onChannelCreated();
		} catch (err) {
			console.error(err);
		}
		deleting = false;
	}

	async function handleRename() {
		if (!renamingChannel || !renameName.trim()) return;
		renaming = true;
		try {
			await api.renameChannel(server.id, renamingChannel.id, renameName.trim());
			showRename = false;
			renamingChannel = null;
			renameName = '';
			onChannelCreated();
		} catch (err) {
			console.error(err);
		}
		renaming = false;
	}
</script>

<div class="flex flex-1 flex-col overflow-hidden">
	<!-- Server name header -->
	<div class="flex h-12 shrink-0 items-center justify-between border-b border-border px-4">
		<h2 class="truncate text-sm font-semibold text-foreground">{server.name}</h2>
		<Tooltip.Provider>
			<Tooltip.Root>
				<Tooltip.Trigger>
					{#snippet child({ props })}
						<Button
							{...props}
							variant="ghost"
							size="icon-sm"
							onclick={() => {
								navigator.clipboard.writeText(server.inviteCode);
							}}
							class="text-muted-foreground"
						>
							<UserPlus class="h-4 w-4" />
						</Button>
					{/snippet}
				</Tooltip.Trigger>
				<Tooltip.Content>
					<p>Copy invite code: {server.inviteCode}</p>
				</Tooltip.Content>
			</Tooltip.Root>
		</Tooltip.Provider>
	</div>

	<!-- Channels -->
	<ScrollArea class="flex-1">
		<div class="px-2 pt-4">
			<!-- Text channels -->
			<div class="mb-4">
				<div class="flex items-center justify-between px-2 pb-1">
					<span class="text-[11px] font-semibold tracking-wide text-muted-foreground uppercase"
						>Text Channels</span
					>
					<Button
						variant="ghost"
						size="icon-sm"
						onclick={() => {
							showCreate = true;
							newType = 'TEXT';
						}}
						class="h-5 w-5 p-0 text-muted-foreground"
					>
						<Plus class="h-4 w-4" />
					</Button>
				</div>
				{#each textChannels as channel (channel.id)}
					{@const isSelected = selectedChannel?.id === channel.id}
					<ContextMenu.Root>
						<ContextMenu.Trigger class="w-full">
							<div class="group relative flex w-full items-center pr-1">
								<Button
									variant="ghost"
									onclick={() => onSelectChannel(channel)}
									class="flex-1 justify-start gap-2 rounded-md px-2 py-1.5 transition
										{isSelected ? 'bg-accent text-accent-foreground' : 'text-muted-foreground'}"
								>
									<Hash class="h-4 w-4 shrink-0" />
									<span class="truncate pr-6 text-sm">{channel.name}</span>
								</Button>
							</div>
						</ContextMenu.Trigger>
						{#if isOwner}
							<ContextMenu.Content class="w-48">
								<ContextMenu.Item
									onclick={() => {
										renamingChannel = channel;
										renameName = channel.name;
										showRename = true;
									}}
								>
									<Pencil class="mr-2 h-4 w-4" />
									<span>Rename Channel</span>
								</ContextMenu.Item>
								<ContextMenu.Separator />
								<ContextMenu.Item
									class="text-destructive focus:text-destructive"
									onclick={() => {
										deletingChannel = channel;
										showDelete = true;
									}}
								>
									<Trash2 class="mr-2 h-4 w-4" />
									<span>Delete Channel</span>
								</ContextMenu.Item>
							</ContextMenu.Content>
						{/if}
					</ContextMenu.Root>
				{/each}
			</div>

			<!-- Voice channels -->
			<div class="pb-4">
				<div class="flex items-center justify-between px-2 pb-1">
					<span class="text-[11px] font-semibold tracking-wide text-muted-foreground uppercase"
						>Voice Channels</span
					>
					<Button
						variant="ghost"
						size="icon-sm"
						onclick={() => {
							showCreate = true;
							newType = 'VOICE';
						}}
						class="h-5 w-5 p-0 text-muted-foreground"
					>
						<Plus class="h-4 w-4" />
					</Button>
				</div>
				{#each voiceChannels as channel (channel.id)}
					{@const isSelected = selectedChannel?.id === channel.id}
					<ContextMenu.Root>
						<ContextMenu.Trigger class="w-full">
							<div class="group relative flex w-full items-center pr-1">
								<Button
									variant="ghost"
									onclick={() => {
										joinVoice(channel);
										onSelectChannel(channel);
									}}
									class="flex-1 justify-start gap-2 rounded-md px-2 py-1.5 transition
										{isSelected ? 'bg-accent text-accent-foreground' : 'text-muted-foreground'}"
								>
									<Volume2 class="h-4 w-4 shrink-0" />
									<span class="truncate pr-6 text-sm">{channel.name}</span>
								</Button>
							</div>
						</ContextMenu.Trigger>
						{#if isOwner}
							<ContextMenu.Content class="w-48">
								<ContextMenu.Item
									onclick={() => {
										renamingChannel = channel;
										renameName = channel.name;
										showRename = true;
									}}
								>
									<Pencil class="mr-2 h-4 w-4" />
									<span>Rename Channel</span>
								</ContextMenu.Item>
								<ContextMenu.Separator />
								<ContextMenu.Item
									class="text-destructive focus:text-destructive"
									onclick={() => {
										deletingChannel = channel;
										showDelete = true;
									}}
								>
									<Trash2 class="mr-2 h-4 w-4" />
									<span>Delete Channel</span>
								</ContextMenu.Item>
							</ContextMenu.Content>
						{/if}
					</ContextMenu.Root>

					<!-- Voice Channel Participants -->
					{@const participants = serverMembers.filter(
						(m) => presence.getVoiceChannel(m.id) === channel.id
					)}
					{#if participants.length > 0}
						<div class="flex flex-col gap-1 pt-1 pr-2 pb-2 pl-6">
							{#each participants as participant}
								<div
									class="flex items-center gap-2 rounded-md px-2 py-1 transition hover:bg-white/5"
								>
									{#if participant.avatarUrl}
										<img
											src={participant.avatarUrl}
											alt={participant.username}
											class="h-5 w-5 rounded-full object-cover"
										/>
									{:else}
										<div
											class="flex h-5 w-5 items-center justify-center rounded-full bg-primary/20 text-[10px] font-bold text-primary"
										>
											{participant.username.charAt(0).toUpperCase()}
										</div>
									{/if}
									<span class="truncate text-xs text-muted-foreground"
										>{participant.displayName || participant.username}</span
									>
								</div>
							{/each}
						</div>
					{/if}
				{/each}
			</div>
		</div>
	</ScrollArea>
</div>

<!-- Create channel dialog -->
<Dialog.Root bind:open={showCreate}>
	<Dialog.Content class="w-full max-w-sm rounded-xl p-6 shadow-2xl">
		<Dialog.Header>
			<Dialog.Title class="text-lg font-bold text-foreground">
				Create {newType === 'TEXT' ? 'text' : 'voice'} channel
			</Dialog.Title>
		</Dialog.Header>
		<form
			onsubmit={(e) => {
				e.preventDefault();
				handleCreate();
			}}
		>
			<Input
				type="text"
				bind:value={newName}
				placeholder={newType === 'TEXT' ? 'new-channel' : 'Voice Room'}
				class="mb-4"
			/>
			<Dialog.Footer class="flex items-center justify-end gap-2 sm:justify-end">
				<Button variant="ghost" onclick={() => (showCreate = false)} class="text-muted-foreground">
					Cancel
				</Button>
				<Button type="submit" disabled={creating || !newName.trim()} class="min-w-24 font-semibold">
					{creating ? 'Creating...' : 'Create'}
				</Button>
			</Dialog.Footer>
		</form>
	</Dialog.Content>
</Dialog.Root>

<!-- Delete channel dialog -->
<Dialog.Root bind:open={showDelete}>
	<Dialog.Content class="w-full max-w-sm rounded-xl p-6 shadow-2xl">
		<Dialog.Header>
			<Dialog.Title class="text-lg font-bold text-foreground">Delete Channel</Dialog.Title>
		</Dialog.Header>
		<p class="mb-4 text-sm text-muted-foreground">
			Are you sure you want to delete <span class="font-semibold text-foreground"
				>#{deletingChannel?.name}</span
			>? This action cannot be undone.
		</p>
		<Dialog.Footer class="flex items-center justify-end gap-2 sm:justify-end">
			<Button variant="ghost" onclick={() => (showDelete = false)} class="text-muted-foreground">
				Cancel
			</Button>
			<Button
				variant="destructive"
				onclick={handleDelete}
				disabled={deleting}
				class="min-w-24 font-semibold"
			>
				{deleting ? 'Deleting...' : 'Delete'}
			</Button>
		</Dialog.Footer>
	</Dialog.Content>
</Dialog.Root>

<!-- Rename channel dialog -->
<Dialog.Root bind:open={showRename}>
	<Dialog.Content class="w-full max-w-sm rounded-xl p-6 shadow-2xl">
		<Dialog.Header>
			<Dialog.Title class="text-lg font-bold text-foreground">Rename Channel</Dialog.Title>
		</Dialog.Header>
		<form
			onsubmit={(e) => {
				e.preventDefault();
				handleRename();
			}}
		>
			<Input type="text" bind:value={renameName} class="mb-4" />
			<Dialog.Footer class="flex items-center justify-end gap-2 sm:justify-end">
				<Button variant="ghost" onclick={() => (showRename = false)} class="text-muted-foreground">
					Cancel
				</Button>
				<Button
					type="submit"
					disabled={renaming || !renameName.trim()}
					class="min-w-24 font-semibold"
				>
					{renaming ? 'Saving...' : 'Save'}
				</Button>
			</Dialog.Footer>
		</form>
	</Dialog.Content>
</Dialog.Root>
