<script lang="ts">
	import { loginUser } from '$lib/auth.svelte';
	import { goto } from '$app/navigation';

	let email = $state('');
	let password = $state('');
	let error = $state('');
	let submitting = $state(false);

	async function handleLogin(e: SubmitEvent) {
		e.preventDefault();
		error = '';
		submitting = true;
		try {
			await loginUser(email, password);
			goto('/');
		} catch (err: any) {
			error = err.message || 'Login failed';
		} finally {
			submitting = false;
		}
	}
</script>

<div class="flex min-h-screen items-center justify-center bg-quirk-bg-darkest p-4">
	<div class="w-full max-w-md">
		<!-- Logo -->
		<div class="mb-8 text-center">
			<div
				class="mx-auto mb-3 flex h-16 w-16 items-center justify-center rounded-2xl bg-gradient-to-br from-quirk-accent to-purple-500 shadow-lg shadow-quirk-accent-glow"
			>
				<span class="text-2xl font-bold text-white">Q</span>
			</div>
			<h1 class="text-3xl font-bold tracking-tight text-quirk-text-primary">Welcome back</h1>
			<p class="mt-1 text-quirk-text-secondary">Sign in to continue to Quirk</p>
		</div>

		<!-- Card -->
		<div class="rounded-xl border border-quirk-border bg-quirk-bg-dark p-8 shadow-2xl">
			{#if error}
				<div
					class="mb-4 rounded-lg border border-quirk-danger/30 bg-quirk-danger/10 px-4 py-3 text-sm text-quirk-danger"
				>
					{error}
				</div>
			{/if}

			<form onsubmit={handleLogin} class="space-y-5">
				<div>
					<label for="email" class="mb-1.5 block text-sm font-medium text-quirk-text-secondary"
						>Email</label
					>
					<input
						id="email"
						type="email"
						bind:value={email}
						required
						placeholder="you@example.com"
						class="w-full rounded-lg border border-quirk-border bg-quirk-bg-medium px-4 py-2.5 text-quirk-text-primary placeholder-quirk-text-muted transition focus:border-quirk-accent focus:ring-1 focus:ring-quirk-accent focus:outline-none"
					/>
				</div>

				<div>
					<label for="password" class="mb-1.5 block text-sm font-medium text-quirk-text-secondary"
						>Password</label
					>
					<input
						id="password"
						type="password"
						bind:value={password}
						required
						placeholder="••••••••"
						class="w-full rounded-lg border border-quirk-border bg-quirk-bg-medium px-4 py-2.5 text-quirk-text-primary placeholder-quirk-text-muted transition focus:border-quirk-accent focus:ring-1 focus:ring-quirk-accent focus:outline-none"
					/>
				</div>

				<button
					type="submit"
					disabled={submitting}
					class="w-full cursor-pointer rounded-lg bg-gradient-to-r from-quirk-accent to-purple-500 px-4 py-2.5 font-semibold text-white shadow-lg shadow-quirk-accent-glow transition hover:from-quirk-accent-hover hover:to-purple-400 hover:shadow-xl disabled:cursor-not-allowed disabled:opacity-50"
				>
					{submitting ? 'Signing in...' : 'Sign In'}
				</button>
			</form>

			<p class="mt-6 text-center text-sm text-quirk-text-secondary">
				Don't have an account?
				<a
					href="/register"
					class="font-medium text-quirk-accent transition hover:text-quirk-accent-hover"
					>Create one</a
				>
			</p>
		</div>
	</div>
</div>
