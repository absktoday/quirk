<script lang="ts">
	import { Button } from '$lib/components/ui/button';
	import { Maximize, X, Volume2, VolumeX } from '@lucide/svelte';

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
			<div
				class="flex items-center gap-1.5 rounded-full bg-red-600/90 px-2.5 py-1 text-[11px] font-bold tracking-wide text-white uppercase shadow-lg"
			>
				<div class="h-1.5 w-1.5 animate-pulse rounded-full bg-white"></div>
				LIVE
			</div>
			<span class="text-sm font-semibold text-white drop-shadow-lg">
				{username}'s screen
			</span>

			<!-- Audio controls (only for viewers when stream has audio) -->
			{#if !isLocal && hasAudio}
				<div class="ml-2 flex items-center gap-2">
					<button
						onclick={toggleStreamMute}
						class="flex items-center justify-center rounded-lg p-1 text-white/70 transition hover:bg-white/10 hover:text-white"
					>
						{#if isMutedStream}
							<VolumeX class="h-4 w-4" />
						{:else}
							<Volume2 class="h-4 w-4" />
						{/if}
					</button>
					<input
						type="range"
						min="0"
						max="100"
						bind:value={volume}
						class="h-1 w-20 cursor-pointer appearance-none rounded-full bg-white/20 accent-white [&::-webkit-slider-thumb]:h-3 [&::-webkit-slider-thumb]:w-3 [&::-webkit-slider-thumb]:appearance-none [&::-webkit-slider-thumb]:rounded-full [&::-webkit-slider-thumb]:bg-white [&::-webkit-slider-thumb]:shadow-md"
					/>
					<span class="min-w-[2ch] text-[11px] font-medium text-white/60">{volume}</span>
				</div>
			{/if}
		</div>

		<!-- Right: Actions -->
		<div class="flex items-center gap-2">
			<Button
				variant="ghost"
				size="icon-sm"
				onclick={toggleFullscreen}
				class="text-white/70 hover:bg-white/10 hover:text-white"
			>
				<Maximize class="h-4 w-4" />
			</Button>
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
