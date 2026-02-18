<script lang="ts">
	import { getAuth, logout } from '$lib/auth.svelte';
	import { goto } from '$app/navigation';
	import * as Avatar from '$lib/components/ui/avatar';
	import { Button } from '$lib/components/ui/button';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import { LogOut } from '@lucide/svelte';

	const auth = getAuth();

	function handleLogout() {
		logout();
		goto('/login');
	}
</script>

<div
	class="border-quirk-border bg-quirk-bg-darkest/50 flex h-14 shrink-0 items-center gap-2 border-t px-3"
>
	<!-- Avatar -->
	<Avatar.Root class="size-8">
		<Avatar.Fallback class="bg-quirk-accent text-xs font-semibold text-white">
			{auth.user?.username?.charAt(0).toUpperCase() || '?'}
		</Avatar.Fallback>
	</Avatar.Root>

	<!-- User info -->
	<div class="min-w-0 flex-1">
		<p class="text-quirk-text-primary truncate text-sm font-medium">
			{auth.user?.displayName || auth.user?.username}
		</p>
		<p class="text-quirk-text-muted truncate text-[11px]">Online</p>
	</div>

	<!-- Logout -->
	<Tooltip.Provider>
		<Tooltip.Root>
			<Tooltip.Trigger>
				{#snippet child({ props })}
					<Button
						{...props}
						variant="ghost"
						size="icon-sm"
						onclick={handleLogout}
						class="text-quirk-text-muted hover:bg-quirk-bg-lighter hover:text-quirk-danger transition"
					>
						<LogOut class="size-4" />
					</Button>
				{/snippet}
			</Tooltip.Trigger>
			<Tooltip.Content>
				<p>Log out</p>
			</Tooltip.Content>
		</Tooltip.Root>
	</Tooltip.Provider>
</div>
