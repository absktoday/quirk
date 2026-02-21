<script lang="ts">
	import { onMount } from 'svelte';
	import * as api from '$lib/api';
	import type { Server } from '$lib/types';
	import { Button } from '$lib/components/ui/button';
	import * as Avatar from '$lib/components/ui/avatar';
	import { Loader2 } from '@lucide/svelte';

	let { inviteCode }: { inviteCode: string } = $props();

	let server = $state<Server | null>(null);
	let loading = $state(true);
	let error = $state<string | null>(null);
	let joining = $state(false);
	let joined = $state(false);

	onMount(async () => {
		try {
			server = await api.getServerByInviteCode(inviteCode);
		} catch (err: any) {
			error = err.message || 'Invalid invite link';
		} finally {
			loading = false;
		}
	});

	async function handleJoin() {
		if (!server) return;
		joining = true;
		try {
			await api.joinServer(inviteCode);
			joined = true;
			window.location.href = '/';
		} catch (err: any) {
			if (err.message === 'Already a member') {
				joined = true;
				window.location.href = '/';
			} else {
				alert(err.message || 'Failed to join server');
			}
		} finally {
			joining = false;
		}
	}
</script>

<div
	class="my-2 max-w-sm rounded-[12px] border border-border/60 bg-secondary/30 p-4 text-card-foreground shadow-sm"
>
	{#if loading}
		<div class="flex items-center justify-center p-4">
			<Loader2 class="h-6 w-6 animate-spin text-muted-foreground" />
		</div>
	{:else if error || !server}
		<div class="flex flex-col gap-2">
			<h4 class="font-semibold text-destructive">Invalid Invite</h4>
			<p class="text-sm text-muted-foreground">This invite link is invalid or has expired.</p>
		</div>
	{:else}
		<div class="flex flex-col gap-3">
			<div class="flex items-center gap-4">
				<Avatar.Root class="h-14 w-14 rounded-[14px]">
					{#if server.iconUrl}
						<Avatar.Image src={server.iconUrl} alt={server.name} class="object-cover" />
					{/if}
					<Avatar.Fallback class="rounded-[14px] bg-primary/20 text-lg font-bold text-primary">
						{server.name.substring(0, 2).toUpperCase()}
					</Avatar.Fallback>
				</Avatar.Root>
				<div class="flex flex-1 flex-col overflow-hidden">
					<h4 class="mb-1 truncate text-base leading-tight font-bold text-foreground">
						{server.name}
					</h4>
					<div class="flex items-center gap-2">
						<div class="flex items-center gap-1.5">
							<span class="h-2 w-2 rounded-full bg-green-500"></span>
							<span class="text-xs font-medium text-muted-foreground"
								>{server.memberCount} Members</span
							>
						</div>
					</div>
				</div>
			</div>

			<Button
				class="w-full font-bold {joined ? 'bg-green-600 text-white hover:bg-green-700' : ''}"
				onclick={handleJoin}
				disabled={joining || joined}
			>
				{joined ? 'Joined' : joining ? 'Joining...' : 'Join Server'}
			</Button>
		</div>
	{/if}
</div>
