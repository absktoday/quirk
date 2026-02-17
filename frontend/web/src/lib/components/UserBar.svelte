<script lang="ts">
	import { getAuth, logout } from '$lib/auth.svelte';
	import { goto } from '$app/navigation';

	const auth = getAuth();

	function handleLogout() {
		logout();
		goto('/login');
	}
</script>

<div
	class="flex h-14 flex-shrink-0 items-center gap-2 border-t border-quirk-border bg-quirk-bg-darkest/50 px-3"
>
	<!-- Avatar -->
	<div
		class="flex h-8 w-8 flex-shrink-0 items-center justify-center rounded-full bg-quirk-accent text-xs font-semibold text-white"
	>
		{auth.user?.username?.charAt(0).toUpperCase() || '?'}
	</div>

	<!-- User info -->
	<div class="min-w-0 flex-1">
		<p class="truncate text-sm font-medium text-quirk-text-primary">
			{auth.user?.displayName || auth.user?.username}
		</p>
		<p class="truncate text-[11px] text-quirk-text-muted">Online</p>
	</div>

	<!-- Logout -->
	<button
		onclick={handleLogout}
		class="cursor-pointer rounded p-1.5 text-quirk-text-muted transition hover:bg-quirk-bg-lighter hover:text-quirk-danger"
		title="Log out"
	>
		<svg class="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
			<path
				stroke-linecap="round"
				stroke-linejoin="round"
				d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1"
			/>
		</svg>
	</button>
</div>
