<script lang="ts">
	import type { Channel } from '$lib/types';
	import { getAuth } from '$lib/auth.svelte';
	import {
		getVoiceState,
		joinVoice,
		leaveVoice,
		toggleMute,
		toggleDeafen
	} from '$lib/voice.svelte';
	import { Button } from '$lib/components/ui/button';
	import * as Avatar from '$lib/components/ui/avatar';
	import {
		AudioLines,
		Mic,
		MicOff,
		Headphones,
		HeadphoneOff,
		PhoneOff,
		Wifi,
		WifiOff,
		Volume2
	} from '@lucide/svelte';

	let { channel }: { channel: Channel } = $props();

	const auth = getAuth();
	const voice = getVoiceState();

	// Check if we are in THIS channel
	const isThisChannel = $derived(voice.currentChannel?.id === channel.id);
</script>

<div class="flex flex-1 flex-col overflow-hidden">
	<!-- Channel header -->
	<div class="flex h-12 shrink-0 items-center border-b border-quirk-border px-4">
		<Volume2 class="mr-2 h-5 w-5 text-quirk-text-muted" />
		<h3 class="text-sm font-semibold text-quirk-text-primary">{channel.name}</h3>
		{#if voice.connected && isThisChannel}
			<span
				class="ml-3 flex items-center gap-1.5 rounded-full bg-quirk-success/15 px-2.5 py-0.5 text-[11px] font-semibold text-quirk-success"
			>
				<div class="h-1.5 w-1.5 animate-pulse rounded-full bg-quirk-success"></div>
				Connected
			</span>
		{/if}
	</div>

	<!-- Main area -->
	<div class="flex flex-1 flex-col items-center justify-center p-8">
		{#if (!voice.connected || !isThisChannel) && !voice.connecting}
			<!-- Join prompt -->
			<div class="flex w-full max-w-md flex-col items-center gap-8">
				<div
					class="flex h-32 w-32 items-center justify-center rounded-[2.5rem] bg-linear-to-br from-quirk-accent/20 to-purple-500/20 shadow-inner"
				>
					<AudioLines class="h-16 w-16 text-quirk-accent" />
				</div>
				<div class="text-center">
					<h2 class="mb-3 text-3xl font-bold text-quirk-text-primary">{channel.name}</h2>
					<p class="mb-8 leading-relaxed text-quirk-text-secondary">
						{#if voice.connected}
							You are currently in <span class="font-semibold text-quirk-text-primary"
								>{voice.currentChannel?.name}</span
							>. Joining this channel will disconnect you from your current one.
						{:else}
							Click below to join this voice channel and start talking with others.
						{/if}
					</p>
				</div>

				{#if voice.error}
					<div
						class="mb-4 w-full rounded-xl border border-quirk-danger/30 bg-quirk-danger/10 px-4 py-3 text-center text-sm text-quirk-danger"
					>
						{voice.error}
					</div>
				{/if}

				<Button
					onclick={() => joinVoice(channel)}
					size="lg"
					class="h-14 rounded-xl px-10 text-lg font-bold transition-all active:scale-95"
				>
					🎙️ {voice.connected ? 'Switch to Voice' : 'Join Voice Channel'}
				</Button>
			</div>
		{:else if voice.connecting && isThisChannel}
			<!-- Connecting -->
			<div class="flex flex-col items-center gap-6">
				<div class="relative">
					<div class="absolute h-16 w-16 animate-ping rounded-full bg-quirk-accent/20"></div>
					<div
						class="h-16 w-16 animate-spin rounded-full border-4 border-quirk-accent border-t-transparent shadow-lg"
					></div>
				</div>
				<p class="animate-pulse text-xl font-medium text-quirk-text-secondary">
					Connecting to voice server...
				</p>
			</div>
		{:else if voice.connected && isThisChannel}
			<!-- Connected view -->
			<div class="flex h-full w-full max-w-4xl flex-col items-center justify-between py-12">
				<!-- Participants grid -->
				<div
					class="group/grid flex w-full flex-1 flex-wrap content-center items-center justify-center gap-8"
				>
					<!-- Self -->
					<div class="flex flex-col items-center gap-4 transition-all duration-300">
						<div class="group/avatar relative">
							<Avatar.Root
								class="size-28 ring-4 ring-offset-4 ring-offset-quirk-bg-dark transition-all {voice.muted
									? 'ring-quirk-danger/30'
									: 'ring-quirk-success/50'}"
							>
								<Avatar.Fallback
									class="bg-linear-to-br from-quirk-accent to-purple-500 text-3xl font-bold text-white uppercase"
								>
									{auth.user?.username?.charAt(0) || '?'}
								</Avatar.Fallback>
							</Avatar.Root>
							{#if voice.muted}
								<div
									class="absolute -right-1 -bottom-1 flex h-9 w-9 items-center justify-center rounded-full border-4 border-quirk-bg-dark bg-quirk-danger text-white shadow-lg transition-transform group-hover/avatar:scale-110"
								>
									<MicOff class="h-5 w-5" />
								</div>
							{/if}
						</div>
						<div class="text-center">
							<p class="text-lg font-bold text-quirk-text-primary">
								{auth.user?.displayName || auth.user?.username}
								<span class="ml-1 text-xs font-normal text-quirk-text-muted">(You)</span>
							</p>
						</div>
					</div>

					<!-- Other peers -->
					{#each [...voice.peers.entries()] as [peerId, peer] (peerId)}
						<div class="flex flex-col items-center gap-4 transition-all duration-300">
							<div class="group/avatar relative">
								<Avatar.Root
									class="size-28 ring-4 ring-offset-4 ring-offset-quirk-bg-dark transition-all {peer.muted
										? 'ring-quirk-danger/30'
										: 'ring-quirk-success/50'}"
								>
									<Avatar.Fallback
										class="bg-linear-to-br from-emerald-500 to-teal-500 text-3xl font-bold text-white uppercase"
									>
										{peer.username.charAt(0)}
									</Avatar.Fallback>
								</Avatar.Root>
								{#if peer.muted}
									<div
										class="absolute -right-1 -bottom-1 flex h-9 w-9 items-center justify-center rounded-full border-4 border-quirk-bg-dark bg-quirk-danger text-white shadow-lg"
									>
										<MicOff class="h-5 w-5" />
									</div>
								{/if}
							</div>
							<p class="text-lg font-bold text-quirk-text-primary">{peer.username}</p>
						</div>
					{/each}
				</div>

				<!-- Controls -->
				<div
					class="mt-12 flex items-center gap-6 rounded-3xl border border-quirk-border bg-quirk-bg-darkest px-8 py-4 shadow-2xl"
				>
					<!-- Mute -->
					<Button
						variant={voice.muted ? 'destructive' : 'secondary'}
						size="icon"
						onclick={toggleMute}
						class="size-16 rounded-2xl shadow-lg transition-all active:scale-90"
					>
						{#if voice.muted}
							<MicOff class="size-7" />
						{:else}
							<Mic class="size-7" />
						{/if}
					</Button>

					<!-- Deafen -->
					<Button
						variant={voice.deafened ? 'destructive' : 'secondary'}
						size="icon"
						onclick={toggleDeafen}
						class="size-16 rounded-2xl shadow-lg transition-all active:scale-90"
					>
						{#if voice.deafened}
							<HeadphoneOff class="size-7" />
						{:else}
							<Headphones class="size-7" />
						{/if}
					</Button>

					<div class="mx-2 h-10 w-px bg-quirk-border"></div>

					<!-- Disconnect -->
					<Button
						variant="destructive"
						size="icon"
						onclick={leaveVoice}
						class="size-16 rounded-2xl shadow-lg shadow-quirk-danger/20 transition-all hover:bg-quirk-danger active:scale-90"
					>
						<PhoneOff class="size-7" />
					</Button>
				</div>
			</div>
		{:else if voice.connected && !isThisChannel}
			<!-- Shows "In another channel" message -->
			<div class="max-w-sm text-center">
				<div class="mb-6 flex justify-center">
					<div class="rounded-full bg-quirk-bg-lighter p-6">
						<Volume2 class="h-12 w-12 text-quirk-text-muted" />
					</div>
				</div>
				<h3 class="mb-2 text-xl font-bold text-quirk-text-primary">Already in voice</h3>
				<p class="mb-8 text-quirk-text-secondary">
					You are currently in <span class="font-medium text-quirk-text-primary"
						>{voice.currentChannel?.name}</span
					>. Do you want to switch to this channel instead?
				</p>
				<div class="flex justify-center">
					<Button
						onclick={() => joinVoice(channel)}
						class="min-w-40 rounded-xl font-bold transition-all"
					>
						Switch to this channel
					</Button>
				</div>
			</div>
		{/if}
	</div>
</div>
