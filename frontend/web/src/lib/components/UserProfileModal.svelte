<script lang="ts">
	import { getAuth } from '$lib/auth.svelte';
	import * as Dialog from '$lib/components/ui/dialog';
	import { Input } from '$lib/components/ui/input';
	import { Button } from '$lib/components/ui/button';
	import { Label } from '$lib/components/ui/label';
	import * as Avatar from '$lib/components/ui/avatar';
	import * as api from '$lib/api';

	let { open = $bindable(false) } = $props();

	const auth = getAuth();

	let displayName = $state(auth.user?.displayName || '');
	let avatarUrl = $state(auth.user?.avatarUrl || '');
	let loading = $state(false);
	let error = $state<string | null>(null);
	let success = $state(false);

	$effect(() => {
		if (open) {
			displayName = auth.user?.displayName || '';
			avatarUrl = auth.user?.avatarUrl || '';
			success = false;
			error = null;
		}
	});

	async function saveProfile() {
		loading = true;
		error = null;
		success = false;

		try {
			const updatedUser = await api.updateMe({
				displayName: displayName.trim() || undefined,
				avatarUrl: avatarUrl.trim() || undefined
			});

			if (auth.user) {
				auth.user.displayName = updatedUser.displayName;
				auth.user.avatarUrl = updatedUser.avatarUrl;
			}
			success = true;
			setTimeout(() => {
				open = false;
			}, 1000);
		} catch (err: any) {
			error = err.message || 'Failed to update profile';
		} finally {
			loading = false;
		}
	}
</script>

<Dialog.Root bind:open>
	<Dialog.Content class="sm:max-w-[425px]">
		<Dialog.Header>
			<Dialog.Title>My Account</Dialog.Title>
			<Dialog.Description>Update your profile information.</Dialog.Description>
		</Dialog.Header>

		<div class="flex flex-col gap-6 py-4">
			<div class="flex items-center justify-center">
				<Avatar.Root class="group relative h-24 w-24">
					{#if avatarUrl}
						<Avatar.Image
							src={avatarUrl}
							alt={displayName || auth.user?.username}
							class="object-cover"
						/>
					{/if}
					<Avatar.Fallback class="bg-primary/20 text-2xl font-bold text-primary">
						{(displayName || auth.user?.username || '?').substring(0, 2).toUpperCase()}
					</Avatar.Fallback>
				</Avatar.Root>
			</div>

			<div class="grid gap-4">
				<div class="grid gap-2">
					<Label for="username" class="text-xs font-semibold text-muted-foreground uppercase"
						>Username</Label
					>
					<Input id="username" value={auth.user?.username} disabled class="bg-secondary/30" />
					<p class="text-[10px] text-muted-foreground">
						Usernames are unchangeable and used to add friends.
					</p>
				</div>
				<div class="grid gap-2">
					<Label for="displayName" class="text-xs font-semibold text-muted-foreground uppercase"
						>Display Name</Label
					>
					<Input id="displayName" bind:value={displayName} placeholder={auth.user?.username} />
				</div>
				<div class="grid gap-2">
					<Label for="avatarUrl" class="text-xs font-semibold text-muted-foreground uppercase"
						>Avatar URL</Label
					>
					<Input
						id="avatarUrl"
						bind:value={avatarUrl}
						placeholder="https://example.com/image.png"
					/>
				</div>
			</div>

			{#if error}
				<p class="text-sm font-medium text-destructive">{error}</p>
			{/if}
			{#if success}
				<p class="text-sm font-medium text-green-500">Profile updated!</p>
			{/if}
		</div>

		<Dialog.Footer>
			<Button variant="outline" onclick={() => (open = false)} disabled={loading}>Cancel</Button>
			<Button onclick={saveProfile} disabled={loading}>
				{loading ? 'Saving...' : 'Save Changes'}
			</Button>
		</Dialog.Footer>
	</Dialog.Content>
</Dialog.Root>
