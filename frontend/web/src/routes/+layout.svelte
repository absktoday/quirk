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
		console.log('Layout: onMount starting');

		// Force dark background via JS as a fallback
		document.body.style.backgroundColor = '#0b0c0f';
		document.body.style.color = '#f8f9fa';

		window.addEventListener('error', (event) => {
			console.error('GLOBAL ERROR CAPTURED:', event.error);
			// Display error on screen if it's a hard crash
			const errorDiv = document.createElement('div');
			errorDiv.style.cssText =
				'position:fixed; top:0; left:0; width:100%; height:100%; background:black; color:red; padding:20px; z-index:9999; overflow:auto;';
			errorDiv.innerHTML = `<h1>Runtime Error</h1><p>${event.message}</p><pre>${event.error?.stack || ''}</pre>`;
			document.body.appendChild(errorDiv);
		});

		try {
			console.log('Layout: calling initAuth');
			await initAuth();
			console.log('Layout: auth initialized, isLoggedIn:', auth.isLoggedIn);
		} catch (e) {
			console.error('Layout: initAuth CRASHED:', e);
		}

		// Redirect logic after auth is resolved
		if (
			!auth.isLoggedIn &&
			!page.url.pathname.startsWith('/login') &&
			!page.url.pathname.startsWith('/register')
		) {
			console.log('Layout: redirecting to /login');
			goto('/login');
		}
		if (auth.isLoggedIn && (page.url.pathname === '/login' || page.url.pathname === '/register')) {
			console.log('Layout: redirecting to /');
			goto('/');
		}
	});
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
	<title>Quirk</title>
</svelte:head>

{#if auth.loading}
	<div
		class="flex h-screen items-center justify-center bg-quirk-bg-darkest text-quirk-text-primary"
		style="background-color: #0b0c0f; color: #f8f9fa;"
	>
		<div class="flex flex-col items-center gap-4">
			<div
				class="h-10 w-10 animate-spin rounded-full border-3 border-quirk-accent border-t-transparent"
			></div>
			<p class="text-sm text-quirk-text-secondary">Loading Quirk...</p>
		</div>
	</div>
{:else}
	<div
		class="h-full w-full bg-quirk-bg-darkest text-quirk-text-primary"
		style="background-color: #0b0c0f; color: #f8f9fa;"
	>
		{@render children()}
	</div>
{/if}
