<script lang="ts">
	import { getAuth, logout } from '$lib/auth.svelte';
	import { goto } from '$app/navigation';
	import * as Avatar from '$lib/components/ui/avatar';
	import { Button } from '$lib/components/ui/button';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import { LogOut } from '@lucide/svelte';
	import ThemeToggle from './ThemeToggle.svelte';

	const auth = getAuth();

	function handleLogout() {
		logout();
		goto('/login');
	}
</script>

<div class="flex h-14 shrink-0 items-center gap-2 border-t border-border bg-background/50 px-3">
	<!-- Avatar -->
	<Avatar.Root class="size-8">
		<Avatar.Fallback class="bg-primary text-xs font-semibold text-primary-foreground">
			{auth.user?.username?.charAt(0).toUpperCase() || '?'}
		</Avatar.Fallback>
	</Avatar.Root>

	<!-- User info -->
	<div class="min-w-0 flex-1">
		<p class="truncate text-sm font-medium text-foreground">
			{auth.user?.displayName || auth.user?.username}
		</p>
		<p class="truncate text-[11px] text-muted-foreground">Online</p>
	</div>

	<ThemeToggle />

	<!-- Logout -->
	<Tooltip.Provider>
		<Tooltip.Root>
			<Tooltip.Trigger>
				{#snippet child({ props })}
					<Button
						{...props}
						variant="ghost"
						size="icon"
						onclick={handleLogout}
						class="h-8 w-8 text-muted-foreground transition hover:bg-accent hover:text-destructive"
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
