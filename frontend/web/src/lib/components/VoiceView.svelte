<script lang="ts">
	import type { Channel } from '$lib/types';
	import { getAuth } from '$lib/auth.svelte';
	import {
		getVoiceState,
		joinVoice,
		leaveVoice,
		toggleMute,
		toggleDeafen,
		startScreenShare,
		stopScreenShare
	} from '$lib/voice.svelte';
	import { Button } from '$lib/components/ui/button';
	import * as Avatar from '$lib/components/ui/avatar';
	import ScreenStreamView from './ScreenStreamView.svelte';
	import {
		AudioLines,
		Mic,
		MicOff,
		Headphones,
		HeadphoneOff,
		PhoneOff,
		Wifi,
		WifiOff,
		Volume2,
		ScreenShare,
		ScreenShareOff
	} from '@lucide/svelte';

	let { channel }: { channel: Channel } = $props();

	const auth = getAuth();
	const voice = getVoiceState();

	// Check if we are in THIS channel
	const isThisChannel = $derived(voice.currentChannel?.id === channel?.id);
	const isLocalStreaming = $derived(voice.streaming && voice.screenPeerId === auth.user?.id);
	const someoneIsStreaming = $derived(voice.screenPeerId !== null && voice.screenStream !== null);
</script>

<div class="flex flex-1 flex-col overflow-hidden">
	<!-- Channel header -->
	<div class="flex h-12 shrink-0 items-center border-b border-border px-4">
		<Volume2 class="mr-2 h-5 w-5 text-muted-foreground" />
		<h3 class="text-sm font-semibold text-foreground">{channel.name}</h3>
		{#if voice.connected && isThisChannel}
			<span
				class="ml-3 flex items-center gap-1.5 rounded-full bg-primary/15 px-2.5 py-0.5 text-[11px] font-semibold text-primary"
			>
				<div class="h-1.5 w-1.5 animate-pulse rounded-full bg-primary"></div>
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
					class="flex h-32 w-32 items-center justify-center rounded-[2.5rem] bg-linear-to-br from-primary/20 to-primary/5 shadow-inner"
				>
					<AudioLines class="h-16 w-16 text-primary" />
				</div>
				<div class="text-center">
					<h2 class="mb-3 text-3xl font-bold text-foreground">{channel.name}</h2>
					<p class="mb-8 leading-relaxed text-muted-foreground">
						{#if voice.connected}
							You are currently in <span class="font-semibold text-foreground"
								>{voice.currentChannel?.name}</span
							>. Joining this channel will disconnect you from your current one.
						{:else}
							Click below to join this voice channel and start talking with others.
						{/if}
					</p>
				</div>

				{#if voice.error}
					<div
						class="mb-4 w-full rounded-xl border border-destructive/30 bg-destructive/10 px-4 py-3 text-center text-sm text-destructive"
					>
						{voice.error}
					</div>
				{/if}

				<Button
					onclick={() => joinVoice(channel)}
					class="px-10 py-6 text-lg font-bold transition-all active:scale-95"
				>
					<Mic />
					{voice.connected ? 'Switch to Voice' : 'Join Voice Channel'}
				</Button>
			</div>
		{:else if voice.connecting && isThisChannel}
			<!-- Connecting -->
			<div class="flex flex-col items-center gap-6">
				<div class="relative">
					<div class="absolute h-16 w-16 animate-ping rounded-full bg-primary/20"></div>
					<div
						class="h-16 w-16 animate-spin rounded-full border-4 border-primary border-t-transparent shadow-lg"
					></div>
				</div>
				<p class="animate-pulse text-xl font-medium text-muted-foreground">
					Connecting to voice server...
				</p>
			</div>
		{:else if voice.connected && isThisChannel}
			<!-- Connected view -->
			<div class="flex h-full w-full max-w-5xl flex-col items-center justify-between py-6">
				<!-- Screen share area -->
				{#if someoneIsStreaming && voice.screenStream}
					<div class="mb-6 w-full max-w-4xl">
						<ScreenStreamView
							stream={voice.screenStream}
							username={voice.screenUsername || 'Unknown'}
							isLocal={isLocalStreaming}
							onStop={stopScreenShare}
						/>
					</div>
				{/if}

				<!-- Participants grid -->
				<div
					class="group/grid flex w-full flex-1 flex-wrap content-center items-center justify-center {someoneIsStreaming
						? 'gap-4'
						: 'gap-8'}"
				>
					<!-- Self -->
					<div
						class="flex flex-col items-center {someoneIsStreaming
							? 'gap-2'
							: 'gap-4'} transition-all duration-300"
					>
						<div class="group/avatar relative">
							<Avatar.Root
								class="{someoneIsStreaming
									? 'size-16'
									: 'size-28'} ring-4 ring-offset-4 ring-offset-background transition-all {voice.muted
									? 'ring-destructive/30'
									: 'ring-primary/50'}"
							>
								<Avatar.Fallback
									class="bg-primary {someoneIsStreaming
										? 'text-lg'
										: 'text-3xl'} font-bold text-primary-foreground uppercase"
								>
									{auth.user?.username?.charAt(0) || '?'}
								</Avatar.Fallback>
							</Avatar.Root>
							{#if voice.muted}
								<div
									class="absolute -right-1 -bottom-1 flex {someoneIsStreaming
										? 'h-6 w-6'
										: 'h-9 w-9'} items-center justify-center rounded-full border-4 border-background bg-destructive text-white shadow-lg transition-transform group-hover/avatar:scale-110"
								>
									<MicOff class={someoneIsStreaming ? 'h-3 w-3' : 'h-5 w-5'} />
								</div>
							{/if}
						</div>
						<div class="text-center">
							<p class="{someoneIsStreaming ? 'text-sm' : 'text-lg'} font-bold text-foreground">
								{auth.user?.displayName || auth.user?.username}
								<span class="ml-1 text-xs font-normal text-muted-foreground">(You)</span>
							</p>
						</div>
					</div>

					<!-- Other peers -->
					{#each [...voice.peers.entries()] as [peerId, peer] (peerId)}
						<div
							class="flex flex-col items-center {someoneIsStreaming
								? 'gap-2'
								: 'gap-4'} transition-all duration-300"
						>
							<div class="group/avatar relative">
								<Avatar.Root
									class="{someoneIsStreaming
										? 'size-16'
										: 'size-28'} ring-4 ring-offset-4 ring-offset-background transition-all {peer.muted
										? 'ring-destructive/30'
										: 'ring-primary/50'}"
								>
									<Avatar.Fallback
										class="bg-primary {someoneIsStreaming
											? 'text-lg'
											: 'text-3xl'} font-bold text-primary-foreground uppercase"
									>
										{peer.username.charAt(0)}
									</Avatar.Fallback>
								</Avatar.Root>
								{#if peer.muted}
									<div
										class="absolute -right-1 -bottom-1 flex {someoneIsStreaming
											? 'h-6 w-6'
											: 'h-9 w-9'} items-center justify-center rounded-full border-4 border-background bg-destructive text-white shadow-lg"
									>
										<MicOff class={someoneIsStreaming ? 'h-3 w-3' : 'h-5 w-5'} />
									</div>
								{/if}
							</div>
							<p class="{someoneIsStreaming ? 'text-sm' : 'text-lg'} font-bold text-foreground">
								{peer.username}
							</p>
						</div>
					{/each}
				</div>

				<!-- Controls -->
				<div
					class="mt-8 flex items-center gap-6 rounded-3xl border border-border bg-background px-8 py-4 shadow-2xl"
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

					<div class="mx-2 h-10 w-px bg-border"></div>

					<!-- Screen Share -->
					<Button
						variant={isLocalStreaming ? 'default' : 'secondary'}
						size="icon"
						onclick={() => {
							if (isLocalStreaming) {
								stopScreenShare();
							} else {
								startScreenShare();
							}
						}}
						disabled={voice.screenPeerId !== null && !isLocalStreaming}
						class="size-16 rounded-2xl shadow-lg transition-all active:scale-90 {isLocalStreaming
							? 'bg-emerald-600 text-white ring-2 ring-emerald-400/50 hover:bg-emerald-700'
							: ''}"
					>
						{#if isLocalStreaming}
							<ScreenShareOff class="size-7" />
						{:else}
							<ScreenShare class="size-7" />
						{/if}
					</Button>

					<div class="mx-2 h-10 w-px bg-border"></div>

					<!-- Disconnect -->
					<Button
						variant="destructive"
						size="icon"
						onclick={leaveVoice}
						class="size-16 rounded-2xl shadow-lg shadow-destructive/20 transition-all hover:bg-destructive active:scale-90"
					>
						<PhoneOff class="size-7" />
					</Button>
				</div>
			</div>
		{:else if voice.connected && !isThisChannel}
			<!-- Shows "In another channel" message -->
			<div class="max-w-sm text-center">
				<div class="mb-6 flex justify-center">
					<div class="rounded-full bg-secondary p-6">
						<Volume2 class="h-12 w-12 text-muted-foreground" />
					</div>
				</div>
				<h3 class="mb-2 text-xl font-bold text-foreground">Already in voice</h3>
				<p class="mb-8 text-muted-foreground">
					You are currently in <span class="font-medium text-foreground"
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
