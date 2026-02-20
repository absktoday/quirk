<script lang="ts">
	import { getVoiceState, leaveVoice, toggleMute, toggleDeafen } from '$lib/voice.svelte';
	import { Button } from '$lib/components/ui/button';
	import { Badge } from '$lib/components/ui/badge';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import {
		PhoneOff,
		Mic,
		MicOff,
		Headphones,
		HeadphoneOff,
		Radio,
		ScreenShare
	} from '@lucide/svelte';

	const voice = getVoiceState();
</script>

{#if voice.connected || voice.connecting}
	<div class="flex flex-col border-t border-border bg-card px-3 py-2">
		<div class="mb-2 flex items-center justify-between">
			<div class="flex min-w-0 flex-col">
				<div class="flex items-center gap-1.5 text-primary">
					<Radio class="h-3 w-3 animate-pulse" />
					<span class="text-[12px] font-bold tracking-tight uppercase">Voice Connected</span>
				</div>
				<div class="flex items-center gap-2 truncate text-[13px] text-muted-foreground">
					<span class="truncate">{voice.currentChannel?.name}</span>
					{#if voice.streaming}
						<Badge
							variant="secondary"
							class="gap-1 bg-emerald-600/15 px-1.5 py-0.5 text-[10px] font-bold text-emerald-500"
						>
							<ScreenShare class="h-2.5 w-2.5" />
							Sharing
						</Badge>
					{/if}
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
								class="text-muted-foreground transition hover:bg-destructive/10 hover:text-destructive"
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
								class="flex-1 text-secondary-foreground transition hover:bg-accent {voice.muted
									? 'text-destructive'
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
								class="flex-1 text-secondary-foreground transition hover:bg-accent {voice.deafened
									? 'text-destructive'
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
