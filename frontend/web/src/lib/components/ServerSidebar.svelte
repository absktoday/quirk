<script lang="ts">
	import type { ServerListItem } from '$lib/types';
	import * as api from '$lib/api';
	import * as Avatar from '$lib/components/ui/avatar';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import { ScrollArea } from '$lib/components/ui/scroll-area';
	import { Button } from '$lib/components/ui/button';
	import { Plus, UserPlus, MessageSquare } from '@lucide/svelte';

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

<div class="flex h-full w-[72px] shrink-0 flex-col items-center gap-2 bg-quirk-bg-darkest py-3">
	<Tooltip.Provider>
		<!-- Home / DM button -->
		<Tooltip.Root>
			<Tooltip.Trigger>
				{#snippet child({ props })}
					<Button
						{...props}
						variant="ghost"
						size="icon"
						class="group h-12 w-12 rounded-2xl bg-quirk-bg-medium transition-all duration-200 hover:rounded-xl hover:bg-quirk-accent"
					>
						<MessageSquare
							class="h-6 w-6 text-quirk-text-secondary transition group-hover:text-white"
						/>
					</Button>
				{/snippet}
			</Tooltip.Trigger>
			<Tooltip.Content side="right"><p>Home</p></Tooltip.Content>
		</Tooltip.Root>

		<div class="mx-4 my-0.5 h-px w-8 bg-quirk-border"></div>

		<!-- Server list -->
		<ScrollArea class="w-full flex-1">
			<div class="flex flex-col items-center gap-2 pb-4">
				{#each servers as server (server.id)}
					{@const isSelected = server.id === selectedServerId}
					<div class="group relative flex w-full items-center justify-center">
						<!-- Selection indicator -->
						{#if isSelected}
							<div
								class="absolute top-1 -left-0.5 h-10 w-1 rounded-r-full bg-quirk-accent transition-all"
							></div>
						{:else}
							<div
								class="absolute top-3 -left-0.5 h-5 w-1 scale-0 rounded-r-full bg-quirk-text-primary transition-all group-hover:scale-100"
							></div>
						{/if}

						<Tooltip.Root>
							<Tooltip.Trigger>
								{#snippet child({ props })}
									<Button
										{...props}
										onclick={() => onSelectServer(server.id)}
										variant="ghost"
										size="icon"
										class="h-12 w-12 p-0 transition-all duration-200 
											{isSelected
											? 'rounded-xl bg-quirk-accent'
											: 'rounded-2xl bg-quirk-bg-medium hover:rounded-xl hover:bg-quirk-accent'}"
									>
										<Avatar.Root class="size-full">
											{#if server.iconUrl}
												<Avatar.Image
													src={server.iconUrl}
													alt={server.name}
													class="h-full w-full object-cover"
												/>
											{/if}
											<Avatar.Fallback
												class="bg-transparent text-sm font-semibold {isSelected
													? 'text-white'
													: 'text-quirk-text-secondary group-hover:text-white'}"
											>
												{getInitials(server.name)}
											</Avatar.Fallback>
										</Avatar.Root>
									</Button>
								{/snippet}
							</Tooltip.Trigger>
							<Tooltip.Content side="right"><p>{server.name}</p></Tooltip.Content>
						</Tooltip.Root>
					</div>
				{/each}

				<div class="mx-4 my-0.5 h-px w-8 bg-quirk-border"></div>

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
								variant="ghost"
								size="icon"
								class="group h-12 w-12 rounded-2xl bg-quirk-bg-medium transition-all duration-200 hover:rounded-xl hover:bg-quirk-success"
							>
								<Plus class="h-6 w-6 text-quirk-success transition group-hover:text-white" />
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
								variant="ghost"
								size="icon"
								class="group h-12 w-12 rounded-2xl bg-quirk-bg-medium transition-all duration-200 hover:rounded-xl hover:bg-quirk-accent"
							>
								<UserPlus class="h-5 w-5 text-quirk-accent transition group-hover:text-white" />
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
				<div class="flex items-center justify-end gap-2">
					<Button
						variant="ghost"
						onclick={() => (showCreateModal = false)}
						class="text-quirk-text-secondary hover:text-quirk-text-primary"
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
				<div class="flex items-center justify-end gap-2">
					<Button
						variant="ghost"
						onclick={() => (showJoinModal = false)}
						class="text-quirk-text-secondary hover:text-quirk-text-primary"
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
				</div>
			</form>
		</div>
	</div>
{/if}
