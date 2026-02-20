<script lang="ts">
	import { registerUser } from '$lib/auth.svelte';
	import { goto } from '$app/navigation';
	import { Button } from '$lib/components/ui/button';
	import { Input } from '$lib/components/ui/input';
	import { Label } from '$lib/components/ui/label';

	let username = $state('');
	let email = $state('');
	let password = $state('');
	let confirmPassword = $state('');
	let error = $state('');
	let submitting = $state(false);

	async function handleRegister(e: SubmitEvent) {
		e.preventDefault();
		error = '';

		if (password !== confirmPassword) {
			error = 'Passwords do not match';
			return;
		}

		submitting = true;
		try {
			await registerUser(username, email, password);
			goto('/');
		} catch (err: any) {
			error = err.message || 'Registration failed';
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
				class="mx-auto mb-3 flex h-16 w-16 items-center justify-center rounded-2xl bg-primary shadow-lg shadow-primary/30"
			>
				<span class="text-2xl font-bold text-primary-foreground">Q</span>
			</div>
			<h1 class="text-3xl font-bold tracking-tight text-foreground">Create an account</h1>
			<p class="mt-1 text-muted-foreground">Join Quirk and start chatting</p>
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

			<form onsubmit={handleRegister} class="space-y-5">
				<div>
					<Label for="username" class="mb-1.5 block text-muted-foreground">Username</Label>
					<Input
						id="username"
						type="text"
						bind:value={username}
						required
						minlength={3}
						maxlength={32}
						placeholder="cooluser"
						class="w-full"
					/>
				</div>

				<div>
					<Label for="email" class="mb-1.5 block text-muted-foreground">Email</Label>
					<Input
						id="email"
						type="email"
						bind:value={email}
						required
						placeholder="you@example.com"
						class="w-full"
					/>
				</div>

				<div>
					<Label for="password" class="mb-1.5 block text-muted-foreground">Password</Label>
					<Input
						id="password"
						type="password"
						bind:value={password}
						required
						minlength={6}
						placeholder="••••••••"
						class="w-full"
					/>
				</div>

				<div>
					<Label for="confirm-password" class="mb-1.5 block text-muted-foreground"
						>Confirm Password</Label
					>
					<Input
						id="confirm-password"
						type="password"
						bind:value={confirmPassword}
						required
						placeholder="••••••••"
						class="w-full"
					/>
				</div>

				<Button
					type="submit"
					disabled={submitting}
					class="h-11 w-full text-base font-semibold shadow-lg shadow-primary/30 transition hover:shadow-xl"
				>
					{submitting ? 'Creating account...' : 'Create Account'}
				</Button>
			</form>

			<p class="mt-6 text-center text-sm text-muted-foreground">
				Already have an account?
				<a href="/login" class="font-medium text-primary transition hover:text-primary/80"
					>Sign in</a
				>
			</p>
		</div>
	</div>
</div>
