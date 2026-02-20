<script lang="ts">
	import { Button } from '$lib/components/ui/button';
	import { Slider } from '$lib/components/ui/slider';
	import { Badge } from '$lib/components/ui/badge';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import { Maximize, Minimize, X, Volume2, VolumeX } from '@lucide/svelte';

	let {
		stream,
		username,
		isLocal = false,
		hasAudio = false,
		onStop
	}: {
		stream: MediaStream;
		username: string;
		isLocal?: boolean;
		hasAudio?: boolean;
		onStop?: () => void;
	} = $props();

	let videoEl = $state<HTMLVideoElement | null>(null);
	let isFullscreen = $state(false);
	let containerEl = $state<HTMLDivElement | null>(null);
	let volume = $state(100);
	let isMutedStream = $state(false);
	let showControls = $state(true);
	let hideTimeout: ReturnType<typeof setTimeout> | null = null;

	$effect(() => {
		if (videoEl && stream) {
			videoEl.srcObject = stream;
		}
	});

	$effect(() => {
		if (videoEl) {
			videoEl.volume = isMutedStream ? 0 : volume / 100;
		}
	});

	function toggleFullscreen() {
		if (!containerEl) return;
		if (!document.fullscreenElement) {
			containerEl.requestFullscreen().catch(() => {});
			isFullscreen = true;
		} else {
			document.exitFullscreen().catch(() => {});
			isFullscreen = false;
		}
	}

	function toggleStreamMute() {
		isMutedStream = !isMutedStream;
	}

	function handleMouseMove() {
		showControls = true;
		if (hideTimeout) clearTimeout(hideTimeout);
		hideTimeout = setTimeout(() => {
			showControls = false;
		}, 3000);
	}

	function handleMouseEnter() {
		showControls = true;
		if (hideTimeout) clearTimeout(hideTimeout);
	}

	function handleMouseLeave() {
		hideTimeout = setTimeout(() => {
			showControls = false;
		}, 1000);
	}
</script>

<div
	bind:this={containerEl}
	role="application"
	class="group relative flex w-full items-center justify-center overflow-hidden rounded-2xl border border-border bg-black/90 shadow-2xl"
	style="aspect-ratio: 16/9; max-height: 70vh;"
	onmousemove={handleMouseMove}
	onmouseenter={handleMouseEnter}
	onmouseleave={handleMouseLeave}
>
	<!-- Video element -->
	<video
		bind:this={videoEl}
		autoplay
		playsinline
		muted={isLocal}
		class="h-full w-full object-contain"
	></video>

	<!-- Overlay controls — fade in/out -->
	<div
		class="absolute inset-x-0 bottom-0 flex items-center justify-between bg-linear-to-t from-black/80 to-transparent px-4 pt-10 pb-3 transition-opacity duration-300 {showControls
			? 'opacity-100'
			: 'opacity-0'}"
	>
		<!-- Left: Streamer info + audio -->
		<div class="flex items-center gap-3">
			<Badge
				variant="destructive"
				class="gap-1.5 rounded-full bg-red-600/90 px-2.5 py-1 text-[11px] font-bold tracking-wide uppercase shadow-lg"
			>
				<div class="h-1.5 w-1.5 animate-pulse rounded-full bg-white"></div>
				LIVE
			</Badge>
			<span class="text-sm font-semibold text-white drop-shadow-lg">
				{username}'s screen
			</span>

			<!-- Audio controls (always shown for viewers) -->
			{#if !isLocal}
				<div class="ml-2 flex items-center gap-2">
					<Tooltip.Provider>
						<Tooltip.Root>
							<Tooltip.Trigger>
								{#snippet child({ props })}
									<Button
										{...props}
										variant="ghost"
										size="icon-sm"
										onclick={toggleStreamMute}
										class="text-white/70 hover:bg-white/10 hover:text-white"
									>
										{#if isMutedStream}
											<VolumeX class="h-4 w-4" />
										{:else}
											<Volume2 class="h-4 w-4" />
										{/if}
									</Button>
								{/snippet}
							</Tooltip.Trigger>
							<Tooltip.Content>
								<p>{isMutedStream ? 'Unmute stream' : 'Mute stream'}</p>
							</Tooltip.Content>
						</Tooltip.Root>
					</Tooltip.Provider>
					<Slider
						type="single"
						bind:value={volume}
						min={0}
						max={100}
						step={1}
						class="w-20 **:data-[slot=slider-range]:bg-white **:data-[slot=slider-thumb]:h-3 **:data-[slot=slider-thumb]:w-3 **:data-[slot=slider-thumb]:border-white **:data-[slot=slider-track]:bg-white/20"
					/>
					<span class="min-w-[2ch] text-[11px] font-medium text-white/60">{volume}</span>
				</div>
			{/if}
		</div>

		<!-- Right: Actions -->
		<div class="flex items-center gap-2">
			<Tooltip.Provider>
				<Tooltip.Root>
					<Tooltip.Trigger>
						{#snippet child({ props })}
							<Button
								{...props}
								variant="ghost"
								size="icon-sm"
								onclick={toggleFullscreen}
								class="text-white/70 hover:bg-white/10 hover:text-white"
							>
								{#if isFullscreen}
									<Minimize class="h-4 w-4" />
								{:else}
									<Maximize class="h-4 w-4" />
								{/if}
							</Button>
						{/snippet}
					</Tooltip.Trigger>
					<Tooltip.Content>
						<p>{isFullscreen ? 'Exit fullscreen' : 'Fullscreen'}</p>
					</Tooltip.Content>
				</Tooltip.Root>
			</Tooltip.Provider>
			{#if isLocal && onStop}
				<Button
					variant="destructive"
					size="sm"
					onclick={onStop}
					class="gap-1.5 rounded-lg text-xs font-bold shadow-lg"
				>
					<X class="h-3.5 w-3.5" />
					Stop Sharing
				</Button>
			{/if}
		</div>
	</div>
</div>
