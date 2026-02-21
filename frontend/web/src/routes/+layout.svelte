<script lang="ts">
	import '@fontsource/space-grotesk';
	import './layout.css';
	import favicon from '$lib/assets/favicon.svg';
	import { onMount } from 'svelte';
	import { initAuth, getAuth } from '$lib/auth.svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { ModeWatcher } from 'mode-watcher';
	import { Toaster } from '$lib/components/ui/sonner';

	let { children } = $props();

	const auth = getAuth();

	onMount(async () => {
		console.log('Layout: onMount starting');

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

<Toaster richColors />
<ModeWatcher />

{#if auth.loading}
	<div class="flex h-screen items-center justify-center bg-background text-foreground">
		<div class="flex flex-col items-center gap-4">
			<div
				class="h-10 w-10 animate-spin rounded-full border-3 border-primary border-t-transparent"
			></div>
			<p class="text-sm text-muted-foreground">Loading Quirk...</p>
		</div>
	</div>
{:else}
	<div class="h-full w-full bg-background text-foreground">
		{@render children()}
	</div>
{/if}
