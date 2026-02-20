<script lang="ts">
	import { Button } from '$lib/components/ui/button';
	import { Maximize, X } from '@lucide/svelte';

	let {
		stream,
		username,
		isLocal = false,
		onStop
	}: {
		stream: MediaStream;
		username: string;
		isLocal?: boolean;
		onStop?: () => void;
	} = $props();

	let videoEl = $state<HTMLVideoElement | null>(null);
	let isFullscreen = $state(false);
	let containerEl = $state<HTMLDivElement | null>(null);

	$effect(() => {
		if (videoEl && stream) {
			videoEl.srcObject = stream;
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
</script>

<div
	bind:this={containerEl}
	class="relative flex w-full items-center justify-center overflow-hidden rounded-2xl border border-border bg-black/90 shadow-2xl"
	style="aspect-ratio: 16/9; max-height: 70vh;"
>
	<!-- Video element -->
	<video
		bind:this={videoEl}
		autoplay
		playsinline
		muted={isLocal}
		class="h-full w-full object-contain"
	></video>

	<!-- Overlay controls -->
	<div
		class="absolute inset-x-0 bottom-0 flex items-center justify-between bg-linear-to-t from-black/80 to-transparent px-4 py-3"
	>
		<!-- Streamer info -->
		<div class="flex items-center gap-2.5">
			<div
				class="flex items-center gap-1.5 rounded-full bg-red-600/90 px-2.5 py-1 text-[11px] font-bold tracking-wide text-white uppercase shadow-lg"
			>
				<div class="h-1.5 w-1.5 animate-pulse rounded-full bg-white"></div>
				LIVE
			</div>
			<span class="text-sm font-semibold text-white drop-shadow-lg">
				{username}'s screen
			</span>
		</div>

		<!-- Actions -->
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
