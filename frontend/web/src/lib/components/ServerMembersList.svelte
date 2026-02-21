<script lang="ts">
	import type { ServerMember, User } from '$lib/types';
	import * as Avatar from '$lib/components/ui/avatar';
	import * as ScrollArea from '$lib/components/ui/scroll-area';
	import * as ContextMenu from '$lib/components/ui/context-menu';
	import * as api from '$lib/api';
	import { getPresence } from '$lib/presence.svelte';

	let {
		members = [],
		serverId,
		currentUser,
		onMemberKicked
	}: {
		members: ServerMember[];
		serverId: string;
		currentUser: User;
		onMemberKicked: (userId: string) => void;
	} = $props();

	let kicking = $state<string | null>(null);

	const presence = getPresence();

	const isOwner = $derived(members.find((m) => m.id === currentUser.id)?.role === 'OWNER');

	async function handleKick(userId: string) {
		kicking = userId;
		try {
			await api.kickServerMember(serverId, userId);
			onMemberKicked(userId);
		} catch (err) {
			console.error('Failed to kick member:', err);
		} finally {
			kicking = null;
		}
	}

	// Group members by role
	const owners = $derived(members.filter((m) => m.role === 'OWNER'));
	const admins = $derived(members.filter((m) => m.role === 'ADMIN'));
	const regularMembers = $derived(members.filter((m) => m.role === 'MEMBER'));
</script>

<div class="flex h-full w-60 shrink-0 flex-col border-l border-border/50 bg-muted/30">
	<div class="z-10 flex h-12 items-center border-b border-border/50 px-4 shadow-sm">
		<h3 class="text-[15px] font-semibold">Members</h3>
	</div>

	<ScrollArea.Root class="w-full flex-1 px-3 py-4">
		<div class="flex flex-col gap-6">
			{#snippet memberSection(title: string, list: ServerMember[])}
				{#if list.length > 0}
					<div class="flex flex-col gap-1">
						<h4
							class="mb-1 px-1 text-xs font-semibold tracking-wider text-muted-foreground/70 uppercase"
						>
							{title} — {list.length}
						</h4>
						{#each list as member (member.id)}
							{@const currentStatus = presence.getStatus(member.id, member.status)}
							<ContextMenu.Root>
								<ContextMenu.Trigger>
									<div
										class="group flex cursor-pointer items-center gap-3 rounded-md px-2 py-1.5 transition-colors hover:bg-muted/50 hover:text-foreground"
									>
										<div class="relative">
											<Avatar.Root class="h-8 w-8">
												{#if member.avatarUrl}
													<Avatar.Image src={member.avatarUrl} alt={member.username} />
												{/if}
												<Avatar.Fallback class="bg-primary/10 text-xs text-primary">
													{member.displayName.slice(0, 2).toUpperCase()}
												</Avatar.Fallback>
											</Avatar.Root>
											<!-- Status indicator -->
											<div
												class="absolute -right-0.5 -bottom-0.5 h-3.5 w-3.5 rounded-full border-2 border-background {currentStatus ===
												'ONLINE'
													? 'bg-green-500'
													: 'bg-muted-foreground'}"
											></div>
										</div>
										<div class="flex flex-col overflow-hidden leading-tight">
											<span
												class="truncate text-sm font-medium {member.role === 'OWNER'
													? 'text-amber-500 dark:text-amber-400'
													: ''}"
											>
												{member.displayName}
											</span>
											<!-- Could show custom status text here in the future -->
										</div>
									</div>
								</ContextMenu.Trigger>

								{#if isOwner && member.id !== currentUser.id}
									<ContextMenu.Content class="w-48">
										<ContextMenu.Item
											class="focus:text-destructive-foreground cursor-pointer text-destructive focus:bg-destructive"
											onclick={() => handleKick(member.id)}
											disabled={kicking === member.id}
										>
											{kicking === member.id ? 'Kicking...' : 'Kick ' + member.displayName}
										</ContextMenu.Item>
									</ContextMenu.Content>
								{/if}
							</ContextMenu.Root>
						{/each}
					</div>
				{/if}
			{/snippet}

			{@render memberSection('Owner', owners)}
			{@render memberSection('Admins', admins)}
			{@render memberSection('Members', regularMembers)}
		</div>
	</ScrollArea.Root>
</div>
