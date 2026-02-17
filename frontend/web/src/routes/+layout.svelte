<script lang="ts">
	import './layout.css';
	import favicon from '$lib/assets/favicon.svg';
	import { onMount } from 'svelte';
	import { initAuth, getAuth } from '$lib/auth.svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';

	let { children } = $props();

	const auth = getAuth();

	onMount(async () => {
		await initAuth();

		// Redirect logic after auth is resolved
		if (!auth.isLoggedIn && !page.url.pathname.startsWith('/login') && !page.url.pathname.startsWith('/register')) {
			goto('/login');
		}
		if (auth.isLoggedIn && (page.url.pathname === '/login' || page.url.pathname === '/register')) {
			goto('/');
		}
	});
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
	<title>Quirk</title>
</svelte:head>

{#if auth.loading}
	<div class="flex h-screen items-center justify-center bg-quirk-bg-darkest">
		<div class="flex flex-col items-center gap-4">
			<div class="h-10 w-10 animate-spin rounded-full border-3 border-quirk-accent border-t-transparent"></div>
			<p class="text-quirk-text-secondary text-sm">Loading Quirk...</p>
		</div>
	</div>
{:else}
	{@render children()}
{/if}
