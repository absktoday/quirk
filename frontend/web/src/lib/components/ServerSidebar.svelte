<script lang="ts">
	import type { ServerListItem } from '$lib/types';
	import * as api from '$lib/api';

	let {
		servers,
		selectedServerId,
		onSelectServer,
		onServerCreated,
		onServerJoined
	}: {
		servers: ServerListItem[];
		selectedServerId: string | null;
		onSelectServer: (id: string) => void;
		onServerCreated: () => void;
		onServerJoined: () => void;
	} = $props();

	let showCreateModal = $state(false);
	let showJoinModal = $state(false);
	let newServerName = $state('');
	let inviteCode = $state('');
	let creating = $state(false);
	let joining = $state(false);
	let error = $state('');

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
</script>

<div
	class="flex h-full w-[72px] flex-shrink-0 flex-col items-center gap-2 overflow-y-auto bg-quirk-bg-darkest py-3"
>
	<!-- Home / DM button -->
	<button
		class="group flex h-12 w-12 cursor-pointer items-center justify-center rounded-2xl bg-quirk-bg-medium transition-all duration-200 hover:rounded-xl hover:bg-quirk-accent"
		title="Home"
	>
		<svg
			class="h-6 w-6 text-quirk-text-secondary transition group-hover:text-white"
			fill="none"
			viewBox="0 0 24 24"
			stroke="currentColor"
			stroke-width="2"
		>
			<path
				stroke-linecap="round"
				stroke-linejoin="round"
				d="M8 12h.01M12 12h.01M16 12h.01M21 12c0 4.418-4.03 8-9 8a9.863 9.863 0 01-4.255-.949L3 20l1.395-3.72C3.512 15.042 3 13.574 3 12c0-4.418 4.03-8 9-8s9 3.582 9 8z"
			/>
		</svg>
	</button>

	<div class="mx-4 my-0.5 h-px w-8 bg-quirk-border"></div>

	<!-- Server list -->
	{#each servers as server (server.id)}
		{@const isSelected = server.id === selectedServerId}
		<div class="group relative">
			<!-- Selection indicator -->
			{#if isSelected}
				<div
					class="absolute top-1 -left-1 h-10 w-1.5 rounded-r-full bg-quirk-accent transition-all"
				></div>
			{:else}
				<div
					class="absolute top-3 -left-1 h-5 w-1.5 scale-0 rounded-r-full bg-quirk-text-primary transition-all group-hover:scale-100"
				></div>
			{/if}

			<button
				onclick={() => onSelectServer(server.id)}
				class="flex h-12 w-12 cursor-pointer items-center justify-center overflow-hidden transition-all duration-200
					{isSelected
					? 'rounded-xl bg-quirk-accent'
					: 'rounded-2xl bg-quirk-bg-medium hover:rounded-xl hover:bg-quirk-accent'}"
				title={server.name}
			>
				{#if server.iconUrl}
					<img src={server.iconUrl} alt={server.name} class="h-full w-full object-cover" />
				{:else}
					<span
						class="text-sm font-semibold {isSelected
							? 'text-white'
							: 'text-quirk-text-secondary group-hover:text-white'} transition"
					>
						{getInitials(server.name)}
					</span>
				{/if}
			</button>
		</div>
	{/each}

	<div class="mx-4 my-0.5 h-px w-8 bg-quirk-border"></div>

	<!-- Create Server -->
	<button
		onclick={() => {
			showCreateModal = true;
			error = '';
		}}
		class="group flex h-12 w-12 cursor-pointer items-center justify-center rounded-2xl bg-quirk-bg-medium transition-all duration-200 hover:rounded-xl hover:bg-quirk-success"
		title="Create a Server"
	>
		<svg
			class="h-6 w-6 text-quirk-success transition group-hover:text-white"
			fill="none"
			viewBox="0 0 24 24"
			stroke="currentColor"
			stroke-width="2"
		>
			<path stroke-linecap="round" stroke-linejoin="round" d="M12 4v16m8-8H4" />
		</svg>
	</button>

	<!-- Join Server -->
	<button
		onclick={() => {
			showJoinModal = true;
			error = '';
		}}
		class="group flex h-12 w-12 cursor-pointer items-center justify-center rounded-2xl bg-quirk-bg-medium transition-all duration-200 hover:rounded-xl hover:bg-quirk-accent"
		title="Join a Server"
	>
		<svg
			class="h-5 w-5 text-quirk-accent transition group-hover:text-white"
			fill="none"
			viewBox="0 0 24 24"
			stroke="currentColor"
			stroke-width="2"
		>
			<path
				stroke-linecap="round"
				stroke-linejoin="round"
				d="M18 9v3m0 0v3m0-3h3m-3 0h-3m-2-5a4 4 0 11-8 0 4 4 0 018 0zM3 20a6 6 0 0112 0v1H3v-1z"
			/>
		</svg>
	</button>
</div>

<!-- Create Server Modal -->
{#if showCreateModal}
	<div
		class="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm"
		role="dialog"
	>
		<div
			class="w-full max-w-md rounded-xl border border-quirk-border bg-quirk-bg-dark p-6 shadow-2xl"
		>
			<h2 class="mb-1 text-xl font-bold text-quirk-text-primary">Create a server</h2>
			<p class="mb-5 text-sm text-quirk-text-secondary">Give your server a name to get started.</p>

			{#if error}
				<div
					class="mb-4 rounded-lg border border-quirk-danger/30 bg-quirk-danger/10 px-3 py-2 text-sm text-quirk-danger"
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
				<label for="server-name" class="mb-1.5 block text-sm font-medium text-quirk-text-secondary"
					>Server name</label
				>
				<input
					id="server-name"
					type="text"
					bind:value={newServerName}
					placeholder="My Awesome Server"
					class="mb-5 w-full rounded-lg border border-quirk-border bg-quirk-bg-medium px-4 py-2.5 text-quirk-text-primary placeholder-quirk-text-muted transition focus:border-quirk-accent focus:ring-1 focus:ring-quirk-accent focus:outline-none"
				/>
				<div class="flex justify-end gap-3">
					<button
						type="button"
						onclick={() => (showCreateModal = false)}
						class="cursor-pointer rounded-lg px-4 py-2 text-sm text-quirk-text-secondary transition hover:text-quirk-text-primary"
						>Cancel</button
					>
					<button
						type="submit"
						disabled={creating || !newServerName.trim()}
						class="cursor-pointer rounded-lg bg-quirk-accent px-5 py-2 text-sm font-semibold text-white transition hover:bg-quirk-accent-hover disabled:opacity-50"
					>
						{creating ? 'Creating...' : 'Create'}
					</button>
				</div>
			</form>
		</div>
	</div>
{/if}

<!-- Join Server Modal -->
{#if showJoinModal}
	<div
		class="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm"
		role="dialog"
	>
		<div
			class="w-full max-w-md rounded-xl border border-quirk-border bg-quirk-bg-dark p-6 shadow-2xl"
		>
			<h2 class="mb-1 text-xl font-bold text-quirk-text-primary">Join a server</h2>
			<p class="mb-5 text-sm text-quirk-text-secondary">
				Enter an invite code to join an existing server.
			</p>

			{#if error}
				<div
					class="mb-4 rounded-lg border border-quirk-danger/30 bg-quirk-danger/10 px-3 py-2 text-sm text-quirk-danger"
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
				<label for="invite-code" class="mb-1.5 block text-sm font-medium text-quirk-text-secondary"
					>Invite code</label
				>
				<input
					id="invite-code"
					type="text"
					bind:value={inviteCode}
					placeholder="abc123xy"
					class="mb-5 w-full rounded-lg border border-quirk-border bg-quirk-bg-medium px-4 py-2.5 text-quirk-text-primary placeholder-quirk-text-muted transition focus:border-quirk-accent focus:ring-1 focus:ring-quirk-accent focus:outline-none"
				/>
				<div class="flex justify-end gap-3">
					<button
						type="button"
						onclick={() => (showJoinModal = false)}
						class="cursor-pointer rounded-lg px-4 py-2 text-sm text-quirk-text-secondary transition hover:text-quirk-text-primary"
						>Cancel</button
					>
					<button
						type="submit"
						disabled={joining || !inviteCode.trim()}
						class="cursor-pointer rounded-lg bg-quirk-accent px-5 py-2 text-sm font-semibold text-white transition hover:bg-quirk-accent-hover disabled:opacity-50"
					>
						{joining ? 'Joining...' : 'Join'}
					</button>
				</div>
			</form>
		</div>
	</div>
{/if}
