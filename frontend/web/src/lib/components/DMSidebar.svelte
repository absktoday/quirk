<script lang="ts">
	import { Hash } from '@lucide/svelte';
	import type { Channel, User } from '$lib/types';
	import { Button } from '$lib/components/ui/button';

	let {
		dms,
		selectedChannel,
		onSelectChannel
	}: {
		dms: Channel[];
		selectedChannel: Channel | null;
		onSelectChannel: (channel: Channel) => void;
	} = $props();
</script>

<div class="flex h-full flex-col bg-sidebar text-sidebar-foreground">
	<!-- Header -->
	<header
		class="flex h-12 shrink-0 items-center justify-between border-b border-border px-4 shadow-sm"
	>
		<h2 class="font-semibold text-sidebar-foreground">Direct Messages</h2>
	</header>

	<!-- DM List -->
	<div class="flex-1 overflow-x-hidden overflow-y-auto p-2">
		<div class="mb-4">
			<ul class="space-y-[2px]">
				{#each dms as dm}
					<li>
						<Button
							variant={selectedChannel?.id === dm.id ? 'secondary' : 'ghost'}
							class="w-full justify-start font-normal text-sidebar-foreground/70 transition-colors hover:bg-sidebar-accent hover:text-sidebar-accent-foreground data-[active=true]:bg-sidebar-accent data-[active=true]:text-sidebar-accent-foreground"
							data-active={selectedChannel?.id === dm.id}
							onclick={() => onSelectChannel(dm)}
						>
							<div class="flex items-center gap-2 overflow-hidden">
								<Hash class="h-4 w-4 shrink-0 opacity-70" />
								<span class="truncate">{dm.name}</span>
							</div>
						</Button>
					</li>
				{/each}
				{#if dms.length === 0}
					<div class="px-2 py-4 text-center text-sm text-sidebar-foreground/50">
						No direct messages yet
					</div>
				{/if}
			</ul>
		</div>
	</div>
</div>
