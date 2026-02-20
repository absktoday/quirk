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
		stopScreenShare,
		setStreamResolution,
		setStreamFps,
		setTextMode,
		setWatchStream,
		STREAM_RESOLUTIONS,
		STREAM_FPS_OPTIONS
	} from '$lib/voice.svelte';
	import { Button } from '$lib/components/ui/button';
	import { Badge } from '$lib/components/ui/badge';
	import * as Avatar from '$lib/components/ui/avatar';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import * as DropdownMenu from '$lib/components/ui/dropdown-menu';
	import ScreenStreamView from './ScreenStreamView.svelte';
	import {
		AudioLines,
		Mic,
		MicOff,
		Headphones,
		HeadphoneOff,
		PhoneOff,
		Volume2,
		ScreenShare,
		ScreenShareOff,
		Monitor,
		Eye,
		EyeOff,
		Check,
		Type
	} from '@lucide/svelte';

	let { channel }: { channel: Channel } = $props();

	const auth = getAuth();
	const voice = getVoiceState();

	const isThisChannel = $derived(voice.currentChannel?.id === channel?.id);
	const isLocalStreaming = $derived(voice.streaming && voice.screenPeerId === auth.user?.id);
	const someoneIsStreaming = $derived(voice.screenPeerId !== null);
	const showStream = $derived(voice.watchingStream && voice.screenStream !== null);

	let includeAudio = $state(true);

	function handleStartStream() {
		startScreenShare(includeAudio);
	}
</script>

<div class="flex flex-1 flex-col overflow-hidden">
	<!-- Channel header -->
	<div class="flex h-12 shrink-0 items-center border-b border-border px-4">
		<Volume2 class="mr-2 h-5 w-5 text-muted-foreground" />
		<h3 class="text-sm font-semibold text-foreground">{channel.name}</h3>
		{#if voice.connected && isThisChannel}
			<Badge
				variant="secondary"
				class="ml-3 gap-1.5 bg-primary/15 text-[11px] font-semibold text-primary"
			>
				<div class="h-1.5 w-1.5 animate-pulse rounded-full bg-primary"></div>
				Connected
			</Badge>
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
				{#if showStream && voice.screenStream}
					<div class="mb-6 w-full max-w-4xl">
						<ScreenStreamView
							stream={voice.screenStream}
							username={voice.screenUsername || 'Unknown'}
							isLocal={isLocalStreaming}
							hasAudio={voice.streamHasAudio}
							onStop={stopScreenShare}
						/>
					</div>
				{:else if someoneIsStreaming && !isLocalStreaming && !voice.watchingStream}
					<!-- Watch stream prompt -->
					<div
						class="mb-6 flex w-full max-w-4xl items-center justify-between rounded-2xl border border-border bg-card/80 px-6 py-4 shadow-lg"
					>
						<div class="flex items-center gap-3">
							<div class="flex h-10 w-10 items-center justify-center rounded-xl bg-primary/15">
								<Monitor class="h-5 w-5 text-primary" />
							</div>
							<div>
								<p class="text-sm font-semibold text-foreground">
									{voice.screenUsername} is sharing their screen
								</p>
								<p class="text-xs text-muted-foreground">Click "Watch Stream" to view</p>
							</div>
						</div>
						<Button onclick={() => setWatchStream(true)} class="gap-2 rounded-xl font-semibold">
							<Eye class="h-4 w-4" />
							Watch Stream
						</Button>
					</div>
				{/if}

				<!-- Participants grid -->
				<div
					class="group/grid flex w-full flex-1 flex-wrap content-center items-center justify-center {showStream
						? 'gap-4'
						: 'gap-8'}"
				>
					<!-- Self -->
					<div
						class="flex flex-col items-center {showStream
							? 'gap-2'
							: 'gap-4'} transition-all duration-300"
					>
						<div class="group/avatar relative">
							<Avatar.Root
								class="{showStream
									? 'size-16'
									: 'size-28'} ring-4 ring-offset-4 ring-offset-background transition-all {voice.muted
									? 'ring-destructive/30'
									: 'ring-primary/50'}"
							>
								<Avatar.Fallback
									class="bg-primary {showStream
										? 'text-lg'
										: 'text-3xl'} font-bold text-primary-foreground uppercase"
								>
									{auth.user?.username?.charAt(0) || '?'}
								</Avatar.Fallback>
							</Avatar.Root>
							{#if voice.muted}
								<div
									class="absolute -right-1 -bottom-1 flex {showStream
										? 'h-6 w-6'
										: 'h-9 w-9'} items-center justify-center rounded-full border-4 border-background bg-destructive text-white shadow-lg transition-transform group-hover/avatar:scale-110"
								>
									<MicOff class={showStream ? 'h-3 w-3' : 'h-5 w-5'} />
								</div>
							{/if}
						</div>
						<div class="text-center">
							<p class="{showStream ? 'text-sm' : 'text-lg'} font-bold text-foreground">
								{auth.user?.displayName || auth.user?.username}
								<span class="ml-1 text-xs font-normal text-muted-foreground">(You)</span>
							</p>
						</div>
					</div>

					<!-- Other peers -->
					{#each [...voice.peers.entries()] as [peerId, peer] (peerId)}
						<div
							class="flex flex-col items-center {showStream
								? 'gap-2'
								: 'gap-4'} transition-all duration-300"
						>
							<div class="group/avatar relative">
								<Avatar.Root
									class="{showStream
										? 'size-16'
										: 'size-28'} ring-4 ring-offset-4 ring-offset-background transition-all {peer.muted
										? 'ring-destructive/30'
										: 'ring-primary/50'}"
								>
									<Avatar.Fallback
										class="bg-primary {showStream
											? 'text-lg'
											: 'text-3xl'} font-bold text-primary-foreground uppercase"
									>
										{peer.username.charAt(0)}
									</Avatar.Fallback>
								</Avatar.Root>
								{#if peer.muted}
									<div
										class="absolute -right-1 -bottom-1 flex {showStream
											? 'h-6 w-6'
											: 'h-9 w-9'} items-center justify-center rounded-full border-4 border-background bg-destructive text-white shadow-lg"
									>
										<MicOff class={showStream ? 'h-3 w-3' : 'h-5 w-5'} />
									</div>
								{/if}
							</div>
							<p class="{showStream ? 'text-sm' : 'text-lg'} font-bold text-foreground">
								{peer.username}
							</p>
						</div>
					{/each}
				</div>

				<!-- Controls -->
				<div
					class="mt-8 flex items-center gap-4 rounded-3xl border border-border bg-background px-6 py-4 shadow-2xl"
				>
					<Tooltip.Provider>
						<!-- Mute -->
						<Tooltip.Root>
							<Tooltip.Trigger>
								{#snippet child({ props })}
									<Button
										{...props}
										variant={voice.muted ? 'destructive' : 'secondary'}
										size="icon"
										onclick={toggleMute}
										class="size-14 rounded-2xl shadow-lg transition-all active:scale-90"
									>
										{#if voice.muted}<MicOff class="size-6" />{:else}<Mic class="size-6" />{/if}
									</Button>
								{/snippet}
							</Tooltip.Trigger>
							<Tooltip.Content><p>{voice.muted ? 'Unmute' : 'Mute'}</p></Tooltip.Content>
						</Tooltip.Root>

						<!-- Deafen -->
						<Tooltip.Root>
							<Tooltip.Trigger>
								{#snippet child({ props })}
									<Button
										{...props}
										variant={voice.deafened ? 'destructive' : 'secondary'}
										size="icon"
										onclick={toggleDeafen}
										class="size-14 rounded-2xl shadow-lg transition-all active:scale-90"
									>
										{#if voice.deafened}<HeadphoneOff class="size-6" />{:else}<Headphones
												class="size-6"
											/>{/if}
									</Button>
								{/snippet}
							</Tooltip.Trigger>
							<Tooltip.Content><p>{voice.deafened ? 'Undeafen' : 'Deafen'}</p></Tooltip.Content>
						</Tooltip.Root>

						<div class="mx-1 h-10 w-px bg-border"></div>

						<!-- Screen Share -->
						<div class="flex items-center gap-1">
							{#if isLocalStreaming}
								<Tooltip.Root>
									<Tooltip.Trigger>
										{#snippet child({ props })}
											<Button
												{...props}
												size="icon"
												onclick={stopScreenShare}
												class="size-14 rounded-2xl bg-emerald-600 text-white shadow-lg ring-2 ring-emerald-400/50 transition-all hover:bg-emerald-700 active:scale-90"
											>
												<ScreenShareOff class="size-6" />
											</Button>
										{/snippet}
									</Tooltip.Trigger>
									<Tooltip.Content><p>Stop sharing</p></Tooltip.Content>
								</Tooltip.Root>
							{:else}
								<DropdownMenu.Root>
									<DropdownMenu.Trigger>
										{#snippet child({ props })}
											<Button
												{...props}
												variant="secondary"
												disabled={someoneIsStreaming && !isLocalStreaming}
												class="size-14 rounded-2xl shadow-lg transition-all active:scale-90"
											>
												<ScreenShare class="size-6" />
											</Button>
										{/snippet}
									</DropdownMenu.Trigger>
									<DropdownMenu.Content class="w-64" align="center" side="top" sideOffset={12}>
										<div class="px-2 py-1.5">
											<p class="text-sm font-semibold text-foreground">Share Your Screen</p>
											<p class="text-xs text-muted-foreground">Configure stream settings</p>
										</div>
										<DropdownMenu.Separator />
										<!-- Text Mode -->
										<DropdownMenu.Item
											onSelect={(e) => {
												e.preventDefault();
												setTextMode(!voice.textMode);
											}}
											class="flex items-center justify-between gap-6"
										>
											<div class="flex items-center gap-2">
												<Type class="h-4 w-4 text-muted-foreground" />
												<span>Text Mode</span>
											</div>
											{#if voice.textMode}<Check class="h-4 w-4 text-primary" />{/if}
										</DropdownMenu.Item>
										<DropdownMenu.Separator />
										<!-- Resolution -->
										<DropdownMenu.Label
											class="text-[10px] tracking-wider text-muted-foreground uppercase"
											>Resolution</DropdownMenu.Label
										>
										{#each STREAM_RESOLUTIONS as res}
											<DropdownMenu.Item
												onSelect={(e) => {
													e.preventDefault();
													setStreamResolution(res);
												}}
												class="flex items-center justify-between"
												disabled={voice.textMode}
											>
												<span>{res.label}</span>
												{#if voice.streamResolution.label === res.label}<Check
														class="h-4 w-4 text-primary"
													/>{/if}
											</DropdownMenu.Item>
										{/each}
										<DropdownMenu.Separator />
										<!-- FPS -->
										<DropdownMenu.Label
											class="text-[10px] tracking-wider text-muted-foreground uppercase"
											>Frame Rate</DropdownMenu.Label
										>
										{#each STREAM_FPS_OPTIONS as fps}
											<DropdownMenu.Item
												onSelect={(e) => {
													e.preventDefault();
													setStreamFps(fps);
												}}
												class="flex items-center justify-between"
												disabled={voice.textMode}
											>
												<span>{fps.label}</span>
												{#if voice.streamFps.label === fps.label}<Check
														class="h-4 w-4 text-primary"
													/>{/if}
											</DropdownMenu.Item>
										{/each}
										<DropdownMenu.Separator />
										<!-- System audio -->
										<DropdownMenu.Item
											onSelect={(e) => {
												e.preventDefault();
												includeAudio = !includeAudio;
											}}
											class="flex items-center justify-between"
										>
											<span>Include system audio</span>
											{#if includeAudio}<Check class="h-4 w-4 text-primary" />{/if}
										</DropdownMenu.Item>
										<DropdownMenu.Separator />
										<!-- Start -->
										<DropdownMenu.Item
											onclick={handleStartStream}
											class="font-semibold text-primary focus:text-primary"
										>
											<Monitor class="mr-2 h-4 w-4" />
											{#if voice.textMode}
												Start Streaming (Text Mode)
											{:else}
												Start Streaming ({voice.streamResolution.label} {voice.streamFps.label})
											{/if}
										</DropdownMenu.Item>
									</DropdownMenu.Content>
								</DropdownMenu.Root>
							{/if}
						</div>

						<!-- Watch/Unwatch -->
						{#if someoneIsStreaming && !isLocalStreaming}
							<Tooltip.Root>
								<Tooltip.Trigger>
									{#snippet child({ props })}
										<Button
											{...props}
											variant={voice.watchingStream ? 'default' : 'secondary'}
											size="icon"
											onclick={() => setWatchStream(!voice.watchingStream)}
											class="size-14 rounded-2xl shadow-lg transition-all active:scale-90 {voice.watchingStream
												? 'bg-sky-600 text-white hover:bg-sky-700'
												: ''}"
										>
											{#if voice.watchingStream}<EyeOff class="size-6" />{:else}<Eye
													class="size-6"
												/>{/if}
										</Button>
									{/snippet}
								</Tooltip.Trigger>
								<Tooltip.Content
									><p>{voice.watchingStream ? 'Stop watching' : 'Watch stream'}</p></Tooltip.Content
								>
							</Tooltip.Root>
						{/if}

						<div class="mx-1 h-10 w-px bg-border"></div>

						<!-- Disconnect -->
						<Tooltip.Root>
							<Tooltip.Trigger>
								{#snippet child({ props })}
									<Button
										{...props}
										variant="destructive"
										size="icon"
										onclick={leaveVoice}
										class="size-14 rounded-2xl shadow-lg shadow-destructive/20 transition-all hover:bg-destructive active:scale-90"
									>
										<PhoneOff class="size-6" />
									</Button>
								{/snippet}
							</Tooltip.Trigger>
							<Tooltip.Content><p>Disconnect</p></Tooltip.Content>
						</Tooltip.Root>
					</Tooltip.Provider>
				</div>
			</div>
		{:else if voice.connected && !isThisChannel}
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
						class="min-w-40 rounded-xl font-bold transition-all">Switch to this channel</Button
					>
				</div>
			</div>
		{/if}
	</div>
</div>
