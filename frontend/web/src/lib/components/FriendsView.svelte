<script lang="ts">
	import type { Friendship, Channel, UserSearchResult } from '$lib/types';
	import * as api from '$lib/api';
	import { onMount } from 'svelte';
	import { Button } from '$lib/components/ui/button';
	import { Input } from '$lib/components/ui/input';
	import { UserPlus, UserCheck, UserX, MessageSquare } from '@lucide/svelte';
	import * as Avatar from '$lib/components/ui/avatar';
	import { Loader2 } from '@lucide/svelte';

	let {
		onStartDM
	}: {
		onStartDM: (dmChannel: Channel) => void;
	} = $props();

	let friends = $state<Friendship[]>([]);
	let loading = $state(true);
	let activeTab = $state<'ALL' | 'PENDING' | 'ADD'>('ALL');

	let addFriendUsername = $state('');
	let addFriendStatus = $state<{ type: 'error' | 'success'; message: string } | null>(null);
	let adding = $state<string | false>(false);

	let searchResults = $state<UserSearchResult[]>([]);
	let isSearching = $state(false);
	let searchTimeout: ReturnType<typeof setTimeout>;

	// Check if a user is already a friend or pending
	const getFriendStatus = $derived((userId: string) => {
		const f = friends.find((f) => f.userId === userId || f.addresseeId === userId);
		if (!f) return 'NONE';
		return f.status; // 'PENDING' | 'ACCEPTED'
	});

	onMount(async () => {
		await loadFriends();
	});

	async function loadFriends() {
		loading = true;
		try {
			friends = await api.getFriends();
		} catch (err) {
			console.error('Failed to load friends:', err);
		} finally {
			loading = false;
		}
	}

	async function handleAddSearchFriend(username: string, userId: string) {
		adding = userId;
		addFriendStatus = null;
		try {
			await api.sendFriendRequest(username);
			addFriendStatus = { type: 'success', message: 'Friend request sent!' };
			await loadFriends();
		} catch (err: any) {
			addFriendStatus = { type: 'error', message: err.message || 'Failed to send request' };
		}
		adding = false;
	}

	async function handleAddFriend() {
		if (!addFriendUsername.trim()) return;
		adding = 'submit';
		addFriendStatus = null;
		try {
			await api.sendFriendRequest(addFriendUsername.trim());
			addFriendStatus = { type: 'success', message: 'Friend request sent!' };
			addFriendUsername = '';
			searchResults = [];
			await loadFriends();
		} catch (err: any) {
			addFriendStatus = { type: 'error', message: err.message || 'Failed to send request' };
		}
		adding = false;
	}

	function handleSearchInput() {
		addFriendStatus = null;
		clearTimeout(searchTimeout);

		if (addFriendUsername.trim().length < 2) {
			searchResults = [];
			isSearching = false;
			return;
		}

		isSearching = true;
		searchTimeout = setTimeout(async () => {
			try {
				searchResults = await api.searchUsers(addFriendUsername);
			} catch (err) {
				console.error('Search failed', err);
				searchResults = [];
			} finally {
				isSearching = false;
			}
		}, 300); // 300ms debounce
	}

	async function handleAccept(friendshipId: string) {
		try {
			await api.acceptFriendRequest(friendshipId);
			await loadFriends();
		} catch (err) {
			console.error('Failed to accept request:', err);
		}
	}

	async function handleRemove(friendshipId: string) {
		try {
			await api.removeFriend(friendshipId);
			await loadFriends();
		} catch (err) {
			console.error('Failed to remove friend:', err);
		}
	}

	async function startDM(userId: string) {
		try {
			const channel = await api.createDM(userId);
			onStartDM(channel);
		} catch (err) {
			console.error('Failed to start DM:', err);
		}
	}

	let pendingRequests = $derived(friends.filter((f) => f.status === 'PENDING'));
	let acceptedFriends = $derived(friends.filter((f) => f.status === 'ACCEPTED'));
</script>

<div class="flex h-full flex-col bg-background text-foreground">
	<header class="flex h-12 shrink-0 items-center border-b border-border px-4 shadow-sm">
		<div class="flex items-center gap-2">
			<UserPlus class="mr-2 h-5 w-5 text-muted-foreground" />
			<h2 class="mr-4 font-semibold text-foreground">Friends</h2>
			<div class="mx-2 h-6 w-px bg-border"></div>
			<nav class="flex gap-2">
				<Button
					variant={activeTab === 'ALL' ? 'secondary' : 'ghost'}
					size="sm"
					class={activeTab === 'ALL' ? '' : 'text-muted-foreground'}
					onclick={() => (activeTab = 'ALL')}
				>
					All
				</Button>
				<Button
					variant={activeTab === 'PENDING' ? 'secondary' : 'ghost'}
					size="sm"
					class={activeTab === 'PENDING' ? '' : 'relative text-muted-foreground'}
					onclick={() => (activeTab = 'PENDING')}
				>
					Pending
					{#if pendingRequests.length > 0}
						<span
							class="text-destructive-foreground absolute -top-1 -right-1 flex h-4 w-4 items-center justify-center rounded-full bg-destructive text-[10px] font-bold"
						>
							{pendingRequests.length}
						</span>
					{/if}
				</Button>
				<Button
					variant={activeTab === 'ADD' ? 'default' : 'ghost'}
					size="sm"
					class={activeTab === 'ADD'
						? 'bg-primary text-primary-foreground hover:bg-primary/90'
						: 'text-green-500 hover:bg-green-500/10 hover:text-green-400'}
					onclick={() => (activeTab = 'ADD')}
				>
					Add Friend
				</Button>
			</nav>
		</div>
	</header>

	<div class="flex-1 overflow-y-auto p-4 md:p-8">
		{#if loading}
			<div class="flex h-full items-center justify-center">
				<Loader2 class="h-8 w-8 animate-spin text-primary" />
			</div>
		{:else if activeTab === 'ADD'}
			<div class="flex max-w-md flex-col gap-4">
				<h3 class="text-lg font-semibold tracking-wider text-foreground uppercase">Add Friend</h3>
				<p class="text-sm text-muted-foreground">You can add a friend with their Quirk username.</p>
				<form
					class="relative flex gap-2"
					onsubmit={(e) => {
						e.preventDefault();
						handleAddFriend();
					}}
				>
					<Input
						type="text"
						bind:value={addFriendUsername}
						oninput={handleSearchInput}
						placeholder="Search for a user by their tag or username"
						class="flex-1 bg-secondary/50"
						disabled={!!adding}
					/>
					<Button type="submit" disabled={!!adding || !addFriendUsername.trim()}>
						{adding === 'submit' ? 'Sending...' : 'Send Friend Request'}
					</Button>
				</form>
				{#if addFriendStatus}
					<p
						class="text-sm {addFriendStatus.type === 'error'
							? 'text-destructive'
							: 'text-green-500'}"
					>
						{addFriendStatus.message}
					</p>
				{/if}

				{#if isSearching}
					<div class="flex items-center gap-2 px-2 py-4 text-sm text-muted-foreground">
						<Loader2 class="h-4 w-4 animate-spin" />
						Searching...
					</div>
				{:else if searchResults.length > 0}
					<div
						class="mt-4 flex flex-col gap-2 rounded-lg border border-border/50 bg-secondary/10 p-2"
					>
						<h4 class="px-2 text-xs font-semibold tracking-wider text-muted-foreground uppercase">
							Search Results
						</h4>
						<ul class="flex flex-col gap-1">
							{#each searchResults as user}
								{@const status = getFriendStatus(user.id)}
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
										<div class="flex flex-col">
											<span class="text-sm font-semibold text-foreground">{user.displayName}</span>
											<span class="text-xs text-muted-foreground">{user.username}</span>
										</div>
									</div>
									<div>
										{#if status === 'ACCEPTED'}
											<span
												class="rounded-md bg-secondary px-2 py-1 text-xs font-medium text-muted-foreground"
												>Friends</span
											>
										{:else if status === 'PENDING'}
											<span
												class="rounded-md bg-secondary px-2 py-1 text-xs font-medium text-muted-foreground"
												>Pending</span
											>
										{:else}
											<Button
												variant="secondary"
												size="sm"
												disabled={!!adding}
												class="h-7 text-xs"
												onclick={() => handleAddSearchFriend(user.username, user.id)}
											>
												{adding === user.id ? 'Sending...' : 'Add Friend'}
											</Button>
										{/if}
									</div>
								</li>
							{/each}
						</ul>
					</div>
				{:else if addFriendUsername.trim().length >= 2 && !isSearching && searchResults.length === 0}
					<div class="px-2 py-4 text-sm text-muted-foreground">
						No users found matching "{addFriendUsername}".
					</div>
				{/if}
			</div>
		{:else if activeTab === 'PENDING'}
			<div class="flex flex-col gap-4">
				<h3 class="mb-2 text-xs font-semibold tracking-wider text-muted-foreground uppercase">
					Pending — {pendingRequests.length}
				</h3>
				{#if pendingRequests.length === 0}
					<div
						class="flex flex-col items-center justify-center py-12 text-center text-muted-foreground"
					>
						<img
							src="/placeholder-friends.svg"
							alt="No pending requests"
							class="mb-4 h-32 w-32 opacity-20"
						/>
						<p>There are no pending friend requests.</p>
					</div>
				{/if}
				<ul class="space-y-1">
					{#each pendingRequests as req}
						<li
							class="group flex items-center justify-between rounded-lg border-t border-border/50 p-2 transition-colors first:border-0 hover:bg-secondary/50"
						>
							<div class="flex items-center gap-3">
								<Avatar.Root>
									{#if req.avatarUrl}
										<Avatar.Image src={req.avatarUrl} alt={req.displayName} />
									{/if}
									<Avatar.Fallback>{req.displayName.substring(0, 2).toUpperCase()}</Avatar.Fallback>
								</Avatar.Root>
								<div class="flex flex-col">
									<span class="font-semibold text-foreground">{req.displayName}</span>
									<span class="text-xs text-muted-foreground">{req.username}</span>
								</div>
							</div>
							<div class="flex gap-2">
								{#if req.addresseeId !== req.userId}
									<!-- We are the addressee (we received it) -->
									<Button
										variant="secondary"
										size="icon"
										class="h-9 w-9 rounded-full bg-green-500/10 text-green-500 hover:bg-green-500 hover:text-white"
										onclick={() => handleAccept(req.id)}
									>
										<UserCheck class="h-5 w-5" />
										<span class="sr-only">Accept</span>
									</Button>
									<Button
										variant="secondary"
										size="icon"
										class="h-9 w-9 rounded-full bg-destructive/10 text-destructive hover:bg-destructive hover:text-white"
										onclick={() => handleRemove(req.id)}
									>
										<UserX class="h-5 w-5" />
										<span class="sr-only">Decline</span>
									</Button>
								{:else}
									<!-- We sent it -->
									<span class="mr-4 flex items-center text-xs text-muted-foreground"
										>Outgoing Friend Request</span
									>
									<Button
										variant="secondary"
										size="icon"
										class="h-9 w-9 rounded-full bg-destructive/10 text-destructive hover:bg-destructive hover:text-white"
										onclick={() => handleRemove(req.id)}
									>
										<UserX class="h-5 w-5" />
										<span class="sr-only">Cancel</span>
									</Button>
								{/if}
							</div>
						</li>
					{/each}
				</ul>
			</div>
		{:else if activeTab === 'ALL'}
			<div class="flex flex-col gap-4">
				<h3 class="mb-2 text-xs font-semibold tracking-wider text-muted-foreground uppercase">
					All Friends — {acceptedFriends.length}
				</h3>
				{#if acceptedFriends.length === 0}
					<div
						class="flex flex-col items-center justify-center py-12 text-center text-muted-foreground"
					>
						<img
							src="/placeholder-friends.svg"
							alt="No friends yet"
							class="mb-4 h-32 w-32 opacity-20"
						/>
						<p>Wumpus is waiting on friends. You don't have to though!</p>
						<Button class="mt-4" onclick={() => (activeTab = 'ADD')}>Add Friend</Button>
					</div>
				{/if}
				<ul class="space-y-1">
					{#each acceptedFriends as friend}
						<!-- svelte-ignore a11y_click_events_have_key_events -->
						<!-- svelte-ignore a11y_no_noninteractive_tabindex -->
						<!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
						<li
							class="group flex cursor-pointer items-center justify-between rounded-lg border-t border-border/50 p-2 transition-colors first:border-0 hover:bg-secondary/50"
							onclick={() => startDM(friend.userId)}
							onkeydown={(e) => e.key === 'Enter' && startDM(friend.userId)}
							tabindex="0"
						>
							<div class="flex items-center gap-3">
								<Avatar.Root>
									{#if friend.avatarUrl}
										<Avatar.Image src={friend.avatarUrl} alt={friend.displayName} />
									{/if}
									<Avatar.Fallback
										>{friend.displayName.substring(0, 2).toUpperCase()}</Avatar.Fallback
									>
								</Avatar.Root>
								<div class="flex flex-col">
									<span class="font-semibold text-foreground">{friend.displayName}</span>
									<span class="text-xs text-muted-foreground">{friend.username}</span>
								</div>
							</div>
							<div class="flex gap-2 opacity-0 transition-opacity group-hover:opacity-100">
								<Button
									variant="secondary"
									size="icon"
									class="h-9 w-9 rounded-full"
									onclick={(e) => {
										e.stopPropagation();
										startDM(friend.userId);
									}}
								>
									<MessageSquare class="h-5 w-5" />
									<span class="sr-only">Message</span>
								</Button>
								<Button
									variant="secondary"
									size="icon"
									class="h-9 w-9 rounded-full bg-destructive/10 text-destructive hover:bg-destructive hover:text-white"
									onclick={(e) => {
										e.stopPropagation();
										handleRemove(friend.id);
									}}
								>
									<UserX class="h-5 w-5" />
									<span class="sr-only">Remove</span>
								</Button>
							</div>
						</li>
					{/each}
				</ul>
			</div>
		{/if}
	</div>
</div>
