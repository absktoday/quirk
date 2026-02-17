<script lang="ts">
	import type { Channel } from '$lib/types';

	let { channel }: { channel: Channel } = $props();
</script>

<div class="flex flex-1 flex-col items-center justify-center gap-6 bg-quirk-bg-darkest p-8">
	<!-- Voice channel header -->
	<div class="flex h-12 w-full flex-shrink-0 items-center border-b border-quirk-border px-4">
		<svg
			class="mr-2 h-5 w-5 text-quirk-text-muted"
			fill="none"
			viewBox="0 0 24 24"
			stroke="currentColor"
			stroke-width="1.5"
		>
			<path
				stroke-linecap="round"
				stroke-linejoin="round"
				d="M19.114 5.636a9 9 0 010 12.728M16.463 8.288a5.25 5.25 0 010 7.424M6.75 8.25l4.72-4.72a.75.75 0 011.28.53v15.88a.75.75 0 01-1.28.53l-4.72-4.72H4.51c-.88 0-1.704-.507-1.938-1.354A9.01 9.01 0 012.25 12c0-.83.112-1.633.322-2.396C2.806 8.756 3.63 8.25 4.51 8.25H6.75z"
			/>
		</svg>
		<h3 class="text-sm font-semibold text-quirk-text-primary">{channel.name}</h3>
	</div>

	<!-- Main area -->
	<div class="flex flex-1 flex-col items-center justify-center gap-6">
		<div
			class="flex h-24 w-24 items-center justify-center rounded-3xl bg-gradient-to-br from-quirk-accent/20 to-purple-500/20"
		>
			<svg
				class="h-12 w-12 text-quirk-accent"
				fill="none"
				viewBox="0 0 24 24"
				stroke="currentColor"
				stroke-width="1.5"
			>
				<path
					stroke-linecap="round"
					stroke-linejoin="round"
					d="M19.114 5.636a9 9 0 010 12.728M16.463 8.288a5.25 5.25 0 010 7.424M6.75 8.25l4.72-4.72a.75.75 0 011.28.53v15.88a.75.75 0 01-1.28.53l-4.72-4.72H4.51c-.88 0-1.704-.507-1.938-1.354A9.01 9.01 0 012.25 12c0-.83.112-1.633.322-2.396C2.806 8.756 3.63 8.25 4.51 8.25H6.75z"
				/>
			</svg>
		</div>

		<div class="text-center">
			<h2 class="mb-2 text-2xl font-bold text-quirk-text-primary">{channel.name}</h2>
			<p class="mb-6 max-w-md text-quirk-text-secondary">
				Voice channels are coming soon! WebRTC-based peer-to-peer voice chat will be implemented in
				Phase 5.
			</p>
		</div>

		<button
			disabled
			class="cursor-not-allowed rounded-xl bg-quirk-accent/50 px-8 py-3 font-semibold text-white/70 shadow-lg"
		>
			🎙️ Join Voice (Coming Soon)
		</button>

		<p class="text-xs text-quirk-text-muted">WebRTC + coturn TURN/STUN server</p>
	</div>
</div>
