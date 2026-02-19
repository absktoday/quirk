<script lang="ts">
	import type { Server, Channel } from '$lib/types';
	import * as api from '$lib/api';
	import { ScrollArea } from '$lib/components/ui/scroll-area';
	import { Button } from '$lib/components/ui/button';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import { Hash, Volume2, Plus, UserPlus } from '@lucide/svelte';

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
							class="text-muted-foreground hover:bg-accent hover:text-accent-foreground"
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
						class="h-5 w-5 p-0 text-muted-foreground hover:text-accent-foreground"
					>
						<Plus class="h-4 w-4" />
					</Button>
				</div>
				{#each textChannels as channel (channel.id)}
					{@const isSelected = selectedChannel?.id === channel.id}
					<Button
						variant="ghost"
						onclick={() => onSelectChannel(channel)}
						class="group flex w-full justify-start gap-2 rounded-md px-2 py-1.5 transition
							{isSelected
							? 'bg-accent text-accent-foreground'
							: 'text-muted-foreground hover:bg-accent/50 hover:text-accent-foreground'}"
					>
						<Hash class="h-4 w-4 text-muted-foreground" />
						<span class="truncate text-sm">{channel.name}</span>
					</Button>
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
						class="h-5 w-5 p-0 text-muted-foreground hover:text-accent-foreground"
					>
						<Plus class="h-4 w-4" />
					</Button>
				</div>
				{#each voiceChannels as channel (channel.id)}
					{@const isSelected = selectedChannel?.id === channel.id}
					<Button
						variant="ghost"
						onclick={() => onSelectChannel(channel)}
						class="group flex w-full justify-start gap-2 rounded-md px-2 py-1.5 transition
							{isSelected
							? 'bg-accent text-accent-foreground'
							: 'text-muted-foreground hover:bg-accent/50 hover:text-accent-foreground'}"
					>
						<Volume2 class="h-4 w-4 text-muted-foreground" />
						<span class="truncate text-sm">{channel.name}</span>
					</Button>
				{/each}
			</div>
		</div>
	</ScrollArea>
</div>

<!-- Create channel inline popover -->
{#if showCreate}
	<div
		class="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm"
		role="dialog"
	>
		<div class="w-full max-w-sm rounded-xl border border-border bg-card p-6 shadow-2xl">
			<h3 class="mb-4 text-lg font-bold text-foreground">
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
					class="mb-4 w-full rounded-lg border border-border bg-secondary px-4 py-2.5 text-foreground transition placeholder:text-muted-foreground focus:border-ring focus:ring-1 focus:ring-ring focus:outline-none"
				/>
				<div class="flex items-center justify-end gap-2">
					<Button
						variant="ghost"
						onclick={() => (showCreate = false)}
						class="text-muted-foreground hover:text-foreground"
					>
						Cancel
					</Button>
					<Button
						type="submit"
						disabled={creating || !newName.trim()}
						class="min-w-24 font-semibold"
					>
						{creating ? 'Creating...' : 'Create'}
					</Button>
				</div>
			</form>
		</div>
	</div>
{/if}
