<script lang="ts">
	import type { ServerListItem } from '$lib/types';
	import * as api from '$lib/api';
	import * as Avatar from '$lib/components/ui/avatar';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import * as Dialog from '$lib/components/ui/dialog';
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

<div class="flex h-full w-[72px] shrink-0 flex-col items-center gap-2 bg-background py-3">
	<Tooltip.Provider>
		<!-- Home / DM button -->
		<Tooltip.Root>
			<Tooltip.Trigger>
				{#snippet child({ props })}
					<Button
						{...props}
						variant="ghost"
						size="icon"
						class="group h-12 w-12 rounded-2xl bg-secondary transition-all duration-200 hover:rounded-xl hover:bg-primary"
					>
						<MessageSquare
							class="h-6 w-6 text-muted-foreground transition group-hover:text-primary-foreground"
						/>
					</Button>
				{/snippet}
			</Tooltip.Trigger>
			<Tooltip.Content side="right"><p>Home</p></Tooltip.Content>
		</Tooltip.Root>

		<div class="mx-4 my-0.5 h-px w-8 bg-border"></div>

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
											? 'rounded-xl bg-primary'
											: 'rounded-2xl bg-secondary hover:rounded-xl hover:bg-primary'}"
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
													? 'text-primary-foreground'
													: 'text-muted-foreground group-hover:text-primary-foreground'}"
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
								variant="ghost"
								size="icon"
								class="group h-12 w-12 rounded-2xl bg-secondary transition-all duration-200 hover:rounded-xl hover:bg-green-600"
							>
								<Plus class="h-6 w-6 text-green-500 transition group-hover:text-white" />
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
								class="group h-12 w-12 rounded-2xl bg-secondary transition-all duration-200 hover:rounded-xl hover:bg-primary"
							>
								<UserPlus
									class="h-5 w-5 text-primary transition group-hover:text-primary-foreground"
								/>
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
			<label for="server-name" class="mb-1.5 block text-sm font-medium text-muted-foreground"
				>Server name</label
			>
			<input
				id="server-name"
				type="text"
				bind:value={newServerName}
				placeholder="My Awesome Server"
				class="mb-5 w-full rounded-lg border border-border bg-secondary px-4 py-2.5 text-foreground transition placeholder:text-muted-foreground focus:border-ring focus:ring-1 focus:ring-ring focus:outline-none"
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
			<label for="invite-code" class="mb-1.5 block text-sm font-medium text-muted-foreground"
				>Invite code</label
			>
			<input
				id="invite-code"
				type="text"
				bind:value={inviteCode}
				placeholder="abc123xy"
				class="mb-5 w-full rounded-lg border border-border bg-secondary px-4 py-2.5 text-foreground transition placeholder:text-muted-foreground focus:border-ring focus:ring-1 focus:ring-ring focus:outline-none"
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
