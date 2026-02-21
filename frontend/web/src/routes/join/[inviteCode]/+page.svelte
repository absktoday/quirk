<script lang="ts">
	import ServerInviteCard from '$lib/components/ServerInviteCard.svelte';
	import { Button } from '$lib/components/ui/button';

	let { data } = $props();
</script>

<div class="flex h-screen items-center justify-center bg-background p-4">
	<div class="flex w-full max-w-sm flex-col items-center justify-center gap-6">
		<h1 class="text-center text-2xl font-bold text-foreground">
			You've been invited to join a server
		</h1>
		<div class="w-full">
			<ServerInviteCard inviteCode={data.inviteCode} />
		</div>
		<Button variant="ghost" href="/">Back to Home</Button>
	</div>
</div>
