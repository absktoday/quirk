<script lang="ts">
	import { getVoiceState, leaveVoice, toggleMute, toggleDeafen } from '$lib/voice.svelte';
	import { Button } from '$lib/components/ui/button';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import { PhoneOff, Mic, MicOff, Headphones, HeadphoneOff, Radio } from '@lucide/svelte';

	const voice = getVoiceState();
</script>

{#if voice.connected || voice.connecting}
	<div class="border-quirk-border bg-quirk-bg-darker flex flex-col border-t px-3 py-2">
		<div class="mb-2 flex items-center justify-between">
			<div class="flex min-w-0 flex-col">
				<div class="text-quirk-success flex items-center gap-1.5">
					<Radio class="h-3 w-3 animate-pulse" />
					<span class="text-[12px] font-bold tracking-tight uppercase">Voice Connected</span>
				</div>
				<div class="text-quirk-text-muted truncate text-[13px]">
					{voice.currentChannel?.name}
				</div>
			</div>
			<Tooltip.Provider>
				<Tooltip.Root>
					<Tooltip.Trigger>
						{#snippet child({ props })}
							<Button
								{...props}
								variant="ghost"
								size="icon-sm"
								onclick={leaveVoice}
								class="text-quirk-text-muted hover:bg-quirk-danger/10 hover:text-quirk-danger transition"
							>
								<PhoneOff class="h-4 w-4" />
							</Button>
						{/snippet}
					</Tooltip.Trigger>
					<Tooltip.Content><p>Disconnect</p></Tooltip.Content>
				</Tooltip.Root>
			</Tooltip.Provider>
		</div>

		<div class="flex items-center gap-1">
			<Tooltip.Provider>
				<Tooltip.Root>
					<Tooltip.Trigger>
						{#snippet child({ props })}
							<Button
								{...props}
								variant="ghost"
								onclick={toggleMute}
								class="text-quirk-text-secondary hover:bg-quirk-bg-hover flex-1 transition {voice.muted
									? 'text-quirk-danger'
									: ''}"
							>
								{#if voice.muted}
									<MicOff class="h-4 w-4" />
								{:else}
									<Mic class="h-4 w-4" />
								{/if}
							</Button>
						{/snippet}
					</Tooltip.Trigger>
					<Tooltip.Content><p>{voice.muted ? 'Unmute' : 'Mute'}</p></Tooltip.Content>
				</Tooltip.Root>

				<Tooltip.Root>
					<Tooltip.Trigger>
						{#snippet child({ props })}
							<Button
								{...props}
								variant="ghost"
								onclick={toggleDeafen}
								class="text-quirk-text-secondary hover:bg-quirk-bg-hover flex-1 transition {voice.deafened
									? 'text-quirk-danger'
									: ''}"
							>
								{#if voice.deafened}
									<HeadphoneOff class="h-4 w-4" />
								{:else}
									<Headphones class="h-4 w-4" />
								{/if}
							</Button>
						{/snippet}
					</Tooltip.Trigger>
					<Tooltip.Content><p>{voice.deafened ? 'Undeafen' : 'Deafen'}</p></Tooltip.Content>
				</Tooltip.Root>
			</Tooltip.Provider>
		</div>
	</div>
{/if}
