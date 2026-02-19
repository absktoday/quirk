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

<div class="flex min-h-screen items-center justify-center bg-background p-4">
	<div class="w-full max-w-md">
		<!-- Logo -->
		<div class="mb-8 text-center">
			<div
				class="mx-auto mb-3 flex h-16 w-16 items-center justify-center rounded-2xl bg-linear-to-br from-primary to-purple-500 shadow-lg shadow-primary/30"
			>
				<span class="text-2xl font-bold text-white">Q</span>
			</div>
			<h1 class="text-3xl font-bold tracking-tight text-foreground">Welcome back</h1>
			<p class="mt-1 text-muted-foreground">Sign in to continue to Quirk</p>
		</div>

		<!-- Card -->
		<div class="rounded-xl border border-border bg-card p-8 shadow-2xl">
			{#if error}
				<div
					class="mb-4 rounded-lg border border-destructive/30 bg-destructive/10 px-4 py-3 text-sm text-destructive"
				>
					{error}
				</div>
			{/if}

			<form onsubmit={handleLogin} class="space-y-5">
				<div>
					<label for="email" class="mb-1.5 block text-sm font-medium text-muted-foreground"
						>Email</label
					>
					<input
						id="email"
						type="email"
						bind:value={email}
						required
						placeholder="you@example.com"
						class="w-full rounded-lg border border-input bg-background px-4 py-2.5 text-foreground transition placeholder:text-muted-foreground focus:border-ring focus:ring-1 focus:ring-ring focus:outline-none"
					/>
				</div>

				<div>
					<label for="password" class="mb-1.5 block text-sm font-medium text-muted-foreground"
						>Password</label
					>
					<input
						id="password"
						type="password"
						bind:value={password}
						required
						placeholder="••••••••"
						class="w-full rounded-lg border border-input bg-background px-4 py-2.5 text-foreground transition placeholder:text-muted-foreground focus:border-ring focus:ring-1 focus:ring-ring focus:outline-none"
					/>
				</div>

				<button
					type="submit"
					disabled={submitting}
					class="w-full cursor-pointer rounded-lg bg-linear-to-r from-primary to-purple-500 px-4 py-2.5 font-semibold text-white shadow-lg shadow-primary/30 transition hover:from-primary/80 hover:to-purple-400 hover:shadow-xl disabled:cursor-not-allowed disabled:opacity-50"
				>
					{submitting ? 'Signing in...' : 'Sign In'}
				</button>
			</form>

			<p class="mt-6 text-center text-sm text-muted-foreground">
				Don't have an account?
				<a href="/register" class="font-medium text-primary transition hover:text-primary/80"
					>Create one</a
				>
			</p>
		</div>
	</div>
</div>
