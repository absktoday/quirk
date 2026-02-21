<script lang="ts">
	import type { ServerListItem, Server, UserSearchResult } from '$lib/types';
	import * as api from '$lib/api';
	import * as Avatar from '$lib/components/ui/avatar';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import * as Dialog from '$lib/components/ui/dialog';
	import * as ContextMenu from '$lib/components/ui/context-menu';
	import { Input } from '$lib/components/ui/input';
	import { Label } from '$lib/components/ui/label';
	import { ScrollArea } from '$lib/components/ui/scroll-area';
	import { Button } from '$lib/components/ui/button';
	import { Plus, UserPlus, MessageSquare } from '@lucide/svelte';
	import { toast } from 'svelte-sonner';

	let {
		servers,
		selectedServerId,
		onSelectServer,
		onServerCreated,
		onServerJoined,
		onServerLeft
	}: {
		servers: ServerListItem[];
		selectedServerId: string | null;
		onSelectServer: (id: string) => void;
		onServerCreated: () => void;
		onServerJoined: () => void;
		onServerLeft?: () => void;
	} = $props();

	let showCreateModal = $state(false);
	let showJoinModal = $state(false);
	let newServerName = $state('');
	let inviteCode = $state('');
	let creating = $state(false);
	let joining = $state(false);
	let error = $state('');

	let showInviteModal = $state(false);
	let inviteServerId = $state<string | null>(null);
	let inviteServerObj = $state<Server | null>(null);
	let loadingInvite = $state(false);
	let copySuccess = $state(false);

	let inviteSearchQuery = $state('');
	let inviteSearchResults = $state<UserSearchResult[]>([]);
	let isSearchingInvite = $state(false);
	let inviteSearchTimeout: ReturnType<typeof setTimeout>;
	let sendingInviteTo = $state<string | null>(null);
	let sentInvites = $state<Set<string>>(new Set());

	function getInitials(name: string) {
		return name
			.split(' ')
			.map((w) => w[0])
			.join('')
			.toUpperCase()
			.slice(0, 2);
	}

	async function handleCreate() {
		if (!newServerName.trim()) return;
		creating = true;
		error = '';
		try {
			await api.createServer(newServerName.trim());
			newServerName = '';
			showCreateModal = false;
			onServerCreated();
		} catch (err: any) {
			error = err.message;
		}
		creating = false;
	}

	async function handleJoin() {
		if (!inviteCode.trim()) return;
		joining = true;
		error = '';
		try {
			await api.joinServer(inviteCode.trim());
			inviteCode = '';
			showJoinModal = false;
			onServerJoined();
		} catch (err: any) {
			error = err.message;
		}
		joining = false;
	}

	async function handleLeaveServer(serverId: string) {
		try {
			await api.leaveServer(serverId);
			if (onServerLeft) onServerLeft();
		} catch (err: any) {
			toast.error('Failed to leave server', {
				description: err.message || 'An unknown error occurred.'
			});
		}
	}

	async function openInviteModal(serverId: string) {
		inviteServerId = serverId;
		showInviteModal = true;
		loadingInvite = true;
		copySuccess = false;
		try {
			inviteServerObj = await api.getServer(serverId);
		} catch (err) {
			console.error('Failed to get server for invite', err);
		} finally {
			loadingInvite = false;
		}
	}

	function copyInviteLink() {
		if (!inviteServerObj) return;
		const joinUrl = `${window.location.origin}/join/${inviteServerObj.inviteCode}`;
		navigator.clipboard.writeText(joinUrl);
		copySuccess = true;
		setTimeout(() => (copySuccess = false), 2000);
	}

	function handleInviteSearch() {
		clearTimeout(inviteSearchTimeout);
		if (inviteSearchQuery.trim().length < 2) {
			inviteSearchResults = [];
			isSearchingInvite = false;
			return;
		}

		isSearchingInvite = true;
		inviteSearchTimeout = setTimeout(async () => {
			try {
				inviteSearchResults = await api.searchUsers(inviteSearchQuery);
			} catch (err) {
				console.error('Invite search failed', err);
				inviteSearchResults = [];
			} finally {
				isSearchingInvite = false;
			}
		}, 300);
	}

	async function sendDirectInvite(user: UserSearchResult) {
		if (!inviteServerObj) return;
		sendingInviteTo = user.id;
		try {
			// First, ensure we have a DM channel
			const dmChannel = await api.createDM(user.id);

			// Second, send the invite message
			const joinUrl = `${window.location.origin}/join/${inviteServerObj.inviteCode}`;
			await api.sendMessage(dmChannel.id, `Join me on ${inviteServerObj.name}! 🚀\n${joinUrl}`);

			sentInvites.add(user.id);
			// force reactivity update
			sentInvites = new Set(sentInvites);
		} catch (err) {
			console.error('Failed to send direct invite', err);
			toast.error('Failed to send invite', {
				description: 'Something went wrong while trying to send the invite.'
			});
		} finally {
			sendingInviteTo = null;
		}
	}
</script>

<div class="flex h-full w-[72px] shrink-0 flex-col items-center gap-2 bg-background py-3">
	<Tooltip.Provider>
		<div class="group relative flex w-full items-center justify-center">
			<!-- Selection indicator for Home -->
			{#if selectedServerId === null}
				<div
					class="absolute top-1 -left-0.5 h-10 w-1 rounded-r-full bg-primary transition-all"
				></div>
			{:else}
				<div
					class="absolute top-3 -left-0.5 h-5 w-1 scale-0 rounded-r-full bg-foreground transition-all group-hover:scale-100"
				></div>
			{/if}
			<!-- Home / DM button -->
			<Tooltip.Root>
				<Tooltip.Trigger>
					{#snippet child({ props })}
						<Button
							{...props}
							variant={selectedServerId === null ? 'default' : 'secondary'}
							size="icon"
							class="group h-12 w-12 transition-all duration-200 {selectedServerId === null
								? ' bg-primary'
								: ' '}"
							onclick={() => onSelectServer(null as unknown as string)}
						>
							<MessageSquare />
						</Button>
					{/snippet}
				</Tooltip.Trigger>
				<Tooltip.Content side="right"><p>Direct Messages</p></Tooltip.Content>
			</Tooltip.Root>
		</div>

		<div class="mx-4 my-2 h-px w-8 bg-border"></div>

		<!-- Server list -->
		<ScrollArea class="w-full flex-1">
			<div class="flex flex-col items-center gap-2 pb-4">
				{#each servers as server (server.id)}
					{@const isSelected = server.id === selectedServerId}
					<div class="group relative flex w-full items-center justify-center">
						<!-- Selection indicator -->
						{#if isSelected}
							<div
								class="absolute top-1 -left-0.5 h-10 w-1 rounded-r-full bg-primary transition-all"
							></div>
						{:else}
							<div
								class="absolute top-3 -left-0.5 h-5 w-1 scale-0 rounded-r-full bg-foreground transition-all group-hover:scale-100"
							></div>
						{/if}

						<ContextMenu.Root>
							<ContextMenu.Trigger>
								<Tooltip.Root>
									<Tooltip.Trigger>
										{#snippet child({ props })}
											<Button
												{...props}
												onclick={() => onSelectServer(server.id)}
												variant={isSelected ? 'default' : 'secondary'}
												size="icon"
												class="h-12 w-12 p-0 transition-all duration-200 
													{isSelected ? ' bg-primary' : ' '}"
											>
												<Avatar.Root class="size-full">
													{#if server.iconUrl}
														<Avatar.Image
															src={server.iconUrl}
															alt={server.name}
															class="h-full w-full object-cover"
														/>
													{/if}
													<Avatar.Fallback class="bg-transparent text-sm font-semibold">
														{getInitials(server.name)}
													</Avatar.Fallback>
												</Avatar.Root>
											</Button>
										{/snippet}
									</Tooltip.Trigger>
									<Tooltip.Content side="right"><p>{server.name}</p></Tooltip.Content>
								</Tooltip.Root>
							</ContextMenu.Trigger>
							<ContextMenu.Content class="w-48">
								<ContextMenu.Item
									class="mb-1 cursor-pointer font-medium text-primary focus:bg-primary/10 focus:text-primary"
									onclick={() => openInviteModal(server.id)}
								>
									<UserPlus class="mr-2 h-4 w-4" />
									Invite People
								</ContextMenu.Item>
								<ContextMenu.Separator />
								<ContextMenu.Item
									class="focus:text-destructive-foreground cursor-pointer font-medium text-destructive focus:bg-destructive"
									onclick={() => handleLeaveServer(server.id)}
								>
									Leave Server
								</ContextMenu.Item>
							</ContextMenu.Content>
						</ContextMenu.Root>
					</div>
				{/each}

				<div class="mx-4 my-0.5 h-px w-8 bg-border"></div>

				<!-- Create Server -->
				<Tooltip.Root>
					<Tooltip.Trigger>
						{#snippet child({ props })}
							<Button
								{...props}
								onclick={() => {
									showCreateModal = true;
									error = '';
								}}
								variant="secondary"
								size="icon"
								class="group h-12 w-12"
							>
								<Plus />
							</Button>
						{/snippet}
					</Tooltip.Trigger>
					<Tooltip.Content side="right"><p>Create a Server</p></Tooltip.Content>
				</Tooltip.Root>

				<!-- Join Server -->
				<Tooltip.Root>
					<Tooltip.Trigger>
						{#snippet child({ props })}
							<Button
								{...props}
								onclick={() => {
									showJoinModal = true;
									error = '';
								}}
								variant="secondary"
								size="icon"
								class="group h-12 w-12"
							>
								<UserPlus />
							</Button>
						{/snippet}
					</Tooltip.Trigger>
					<Tooltip.Content side="right"><p>Join a Server</p></Tooltip.Content>
				</Tooltip.Root>
			</div>
		</ScrollArea>
	</Tooltip.Provider>
</div>

<!-- Create Server Modal -->
<Dialog.Root bind:open={showCreateModal}>
	<Dialog.Content class="w-full max-w-md rounded-xl p-6 shadow-2xl">
		<Dialog.Header>
			<Dialog.Title class="mb-1 text-xl font-bold text-foreground">Create a server</Dialog.Title>
			<Dialog.Description class="mb-5 text-sm text-muted-foreground">
				Give your server a name to get started.
			</Dialog.Description>
		</Dialog.Header>

		{#if error}
			<div
				class="mb-4 rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
			>
				{error}
			</div>
		{/if}

		<form
			onsubmit={(e) => {
				e.preventDefault();
				handleCreate();
			}}
		>
			<Label for="server-name" class="mb-1.5 block text-muted-foreground">Server name</Label>
			<Input
				id="server-name"
				type="text"
				bind:value={newServerName}
				placeholder="My Awesome Server"
				class="mb-5"
			/>
			<Dialog.Footer class="flex items-center justify-end gap-2 sm:justify-end">
				<Button
					variant="ghost"
					onclick={() => (showCreateModal = false)}
					class="text-muted-foreground hover:text-foreground"
				>
					Cancel
				</Button>
				<Button
					type="submit"
					disabled={creating || !newServerName.trim()}
					class="min-w-24 font-semibold"
				>
					{creating ? 'Creating...' : 'Create'}
				</Button>
			</Dialog.Footer>
		</form>
	</Dialog.Content>
</Dialog.Root>

<!-- Join Server Modal -->
<Dialog.Root bind:open={showJoinModal}>
	<Dialog.Content class="w-full max-w-md rounded-xl p-6 shadow-2xl">
		<Dialog.Header>
			<Dialog.Title class="mb-1 text-xl font-bold text-foreground">Join a server</Dialog.Title>
			<Dialog.Description class="mb-5 text-sm text-muted-foreground">
				Enter an invite code to join an existing server.
			</Dialog.Description>
		</Dialog.Header>

		{#if error}
			<div
				class="mb-4 rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
			>
				{error}
			</div>
		{/if}

		<form
			onsubmit={(e) => {
				e.preventDefault();
				handleJoin();
			}}
		>
			<Label for="invite-code" class="mb-1.5 block text-muted-foreground">Invite code</Label>
			<Input
				id="invite-code"
				type="text"
				bind:value={inviteCode}
				placeholder="abc123xy"
				class="mb-5"
			/>
			<Dialog.Footer class="flex items-center justify-end gap-2 sm:justify-end">
				<Button
					variant="ghost"
					onclick={() => (showJoinModal = false)}
					class="text-muted-foreground hover:text-foreground"
				>
					Cancel
				</Button>
				<Button
					type="submit"
					disabled={joining || !inviteCode.trim()}
					class="min-w-24 font-semibold"
				>
					{joining ? 'Joining...' : 'Join'}
				</Button>
			</Dialog.Footer>
		</form>
	</Dialog.Content>
</Dialog.Root>

<!-- Invite People Modal -->
<Dialog.Root bind:open={showInviteModal}>
	<Dialog.Content class="w-full max-w-md rounded-xl p-6 shadow-2xl">
		<Dialog.Header>
			<Dialog.Title class="mb-1 text-xl font-bold text-foreground"
				>Invite friends to {inviteServerObj?.name || 'Server'}</Dialog.Title
			>
			<Dialog.Description class="mb-5 text-sm text-muted-foreground">
				Share this link with others to grant them access to this server.
			</Dialog.Description>
		</Dialog.Header>

		{#if loadingInvite}
			<div class="flex justify-center py-4">
				<div class="h-6 w-6 animate-spin rounded-full border-b-2 border-primary"></div>
			</div>
		{:else if inviteServerObj}
			<div class="mb-4">
				<Label
					class="mb-1.5 block text-xs font-semibold tracking-wider text-muted-foreground uppercase"
					>Server Invite Link</Label
				>
				<div class="flex items-center gap-2">
					<Input
						type="text"
						readonly
						value={`${window.location.origin}/join/${inviteServerObj.inviteCode}`}
						class="bg-muted/50 font-mono text-sm"
					/>
					<Button
						onclick={copyInviteLink}
						variant={copySuccess ? 'default' : 'secondary'}
						class={copySuccess ? 'bg-green-600 hover:bg-green-700' : ''}
					>
						{copySuccess ? 'Copied!' : 'Copy'}
					</Button>
				</div>
				<p class="mt-2 text-xs text-muted-foreground">
					Or share code: <span class="font-mono font-medium text-foreground"
						>{inviteServerObj.inviteCode}</span
					>
				</p>
			</div>

			<div class="mt-6 border-t border-border/50 pt-4">
				<Label
					class="mb-1.5 block text-xs font-semibold tracking-wider text-muted-foreground uppercase"
					>Send via Direct Message</Label
				>
				<Input
					type="text"
					bind:value={inviteSearchQuery}
					oninput={handleInviteSearch}
					placeholder="Search for a user..."
					class="mb-3 bg-secondary/50"
				/>

				{#if isSearchingInvite}
					<div class="flex items-center gap-2 px-2 py-2 text-sm text-muted-foreground">
						<div class="h-4 w-4 animate-spin rounded-full border-b-2 border-primary"></div>
						Searching...
					</div>
				{:else if inviteSearchResults.length > 0}
					<ScrollArea class="h-40 w-full rounded-md border border-border/50 bg-secondary/10 p-2">
						<ul class="flex flex-col gap-1">
							{#each inviteSearchResults as user}
								{@const sent = sentInvites.has(user.id)}
								<li
									class="flex items-center justify-between rounded-md p-2 transition-colors hover:bg-secondary/50"
								>
									<div class="flex items-center gap-3">
										<Avatar.Root class="h-8 w-8">
											{#if user.avatarUrl}
												<Avatar.Image src={user.avatarUrl} alt={user.displayName} />
											{/if}
											<Avatar.Fallback class="text-xs"
												>{user.displayName.substring(0, 2).toUpperCase()}</Avatar.Fallback
											>
										</Avatar.Root>
										<div class="flex flex-col leading-tight">
											<span class="text-sm font-semibold text-foreground">{user.displayName}</span>
											<span class="text-[10px] text-muted-foreground">{user.username}</span>
										</div>
									</div>
									<Button
										variant={sent ? 'secondary' : 'default'}
										size="sm"
										class="h-7 text-xs {sent
											? 'bg-green-600/20 text-green-500 hover:bg-green-600/30'
											: ''}"
										disabled={sent || sendingInviteTo === user.id}
										onclick={() => sendDirectInvite(user)}
									>
										{sendingInviteTo === user.id ? 'Sending...' : sent ? 'Sent' : 'Invite'}
									</Button>
								</li>
							{/each}
						</ul>
					</ScrollArea>
				{:else if inviteSearchQuery.trim().length >= 2}
					<div class="px-2 py-2 text-sm text-muted-foreground">No users found.</div>
				{/if}
			</div>
		{/if}

		<Dialog.Footer class="mt-2 sm:justify-start">
			<Button
				variant="ghost"
				onclick={() => (showInviteModal = false)}
				class="w-full text-muted-foreground hover:text-foreground sm:w-auto"
			>
				Done
			</Button>
		</Dialog.Footer>
	</Dialog.Content>
</Dialog.Root>
