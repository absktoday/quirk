<script lang="ts">
	import type { Channel, Message, WsMessage } from '$lib/types';
	import * as api from '$lib/api';
	import { getAuth } from '$lib/auth.svelte';
	import { getPresence } from '$lib/presence.svelte';
	import { onMount, tick } from 'svelte';
	import { ScrollArea } from '$lib/components/ui/scroll-area';
	import { Input } from '$lib/components/ui/input';
	import { Button } from '$lib/components/ui/button';
	import * as Avatar from '$lib/components/ui/avatar';
	import { Hash, SendHorizontal, Loader2 } from '@lucide/svelte';
	import ServerInviteCard from './ServerInviteCard.svelte';

	let { channel }: { channel: Channel } = $props();

	const auth = getAuth();

	let messages = $state<Message[]>([]);
	let newMessage = $state('');
	let sending = $state(false);
	let loadingHistory = $state(false);
	let hasMore = $state(true);
	let ws = $state<WebSocket | null>(null);
	let messagesViewport = $state<HTMLElement | null>(null);
	let typingUsers = $state<Map<string, string>>(new Map());
	let lastTypingSent = $state(0);

	const presence = getPresence();

	const typingDisplay = $derived(
		typingUsers.size > 0
			? [...typingUsers.values()].join(', ') +
					(typingUsers.size === 1 ? ' is typing...' : ' are typing...')
			: ''
	);

	// Reconnect when channel changes
	$effect(() => {
		const ch = channel;
		if (!ch) return;

		messages = [];
		hasMore = true;
		typingUsers = new Map();

		loadMessages(ch.id);
		connectWebSocket(ch.id);

		return () => {
			if (ws) {
				ws.close();
				ws = null;
			}
		};
	});

	async function loadMessages(channelId: string) {
		loadingHistory = true;
		try {
			const hist = await api.getMessages(channelId);
			// API returns newest first, reverse for display
			messages = hist.reverse();
			await tick();
			scrollToBottom();
		} catch (err) {
			console.error('Failed to load messages:', err);
		}
		loadingHistory = false;
	}

	async function loadMoreMessages() {
		if (!hasMore || loadingHistory || messages.length === 0) return;
		loadingHistory = true;
		const oldestId = messages[0]?.id;
		try {
			const older = await api.getMessages(channel.id, oldestId);
			if (older.length === 0) {
				hasMore = false;
			} else {
				messages = [...older.reverse(), ...messages];
			}
		} catch (err) {
			console.error(err);
		}
		loadingHistory = false;
	}

	function connectWebSocket(channelId: string) {
		const socket = api.connectChat(channelId);
		if (!socket) return;

		socket.onmessage = async (event) => {
			try {
				const data: WsMessage = JSON.parse(event.data);
				if (data.type === 'message' && data.id && data.author && data.content && data.createdAt) {
					messages = [
						...messages,
						{
							id: data.id,
							channelId,
							author: data.author,
							content: data.content,
							createdAt: data.createdAt,
							editedAt: null
						}
					];
					// Remove from typing
					if (data.author.id) {
						const newMap = new Map(typingUsers);
						newMap.delete(data.author.id);
						typingUsers = newMap;
					}
					await tick();
					scrollToBottom();
				} else if (data.type === 'typing') {
					if (data.userId && data.username && data.userId !== auth.user?.id) {
						typingUsers.set(data.userId, data.username);
						typingUsers = new Map(typingUsers);
						// Auto-clear after 3 seconds
						setTimeout(() => {
							const updated = new Map(typingUsers);
							updated.delete(data.userId!);
							typingUsers = updated;
						}, 3000);
					}
				}
			} catch {
				// ignore malformed
			}
		};

		socket.onclose = () => {
			if (ws !== socket) return;
			// Reconnect after a short delay
			setTimeout(() => {
				if (channel?.id === channelId) {
					connectWebSocket(channelId);
				}
			}, 3000);
		};

		ws = socket;
	}

	async function handleSend(e: SubmitEvent) {
		e.preventDefault();
		const content = newMessage.trim();
		if (!content || !ws || ws.readyState !== WebSocket.OPEN) return;

		sending = true;
		ws.send(JSON.stringify({ type: 'message', content }));
		newMessage = '';
		sending = false;
	}

	function handleKeydown(e: KeyboardEvent) {
		if (e.key === 'Enter' && !e.shiftKey) {
			e.preventDefault();
			const form = (e.target as HTMLElement).closest('form');
			form?.requestSubmit();
		}
	}

	function handleTyping() {
		const now = Date.now();
		if (now - lastTypingSent > 2000 && ws && ws.readyState === WebSocket.OPEN) {
			ws.send(JSON.stringify({ type: 'typing' }));
			lastTypingSent = now;
		}
	}

	function scrollToBottom() {
		if (messagesViewport) {
			messagesViewport.scrollTop = messagesViewport.scrollHeight;
		}
	}

	function handleScroll(e: Event) {
		const target = e.target as HTMLElement;
		if (target && target.scrollTop < 100) {
			loadMoreMessages();
		}
	}

	function formatTime(isoString: string): string {
		const date = new Date(isoString);
		return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
	}

	function formatDate(isoString: string): string {
		const date = new Date(isoString);
		const today = new Date();
		const yesterday = new Date(today);
		yesterday.setDate(yesterday.getDate() - 1);

		if (date.toDateString() === today.toDateString()) return 'Today';
		if (date.toDateString() === yesterday.toDateString()) return 'Yesterday';
		return date.toLocaleDateString([], { month: 'long', day: 'numeric', year: 'numeric' });
	}

	function shouldShowDate(index: number): boolean {
		if (index === 0) return true;
		const prev = new Date(messages[index - 1].createdAt).toDateString();
		const curr = new Date(messages[index].createdAt).toDateString();
		return prev !== curr;
	}

	function shouldGroupWithPrev(index: number): boolean {
		if (index === 0) return false;
		const prev = messages[index - 1];
		const curr = messages[index];
		if (prev.author.id !== curr.author.id) return false;
		const timeDiff = new Date(curr.createdAt).getTime() - new Date(prev.createdAt).getTime();
		return timeDiff < 5 * 60 * 1000; // 5 minutes
	}

	type MessagePart =
		| { type: 'text'; content: string }
		| { type: 'invite'; code: string; url: string };

	function parseContent(text: string): MessagePart[] {
		const regex = /(?:https?:\/\/[^/]+)?\/join\/(\w+)/g;
		const parts: MessagePart[] = [];
		let lastIndex = 0;
		let match;

		while ((match = regex.exec(text)) !== null) {
			if (match.index > lastIndex) {
				parts.push({ type: 'text', content: text.slice(lastIndex, match.index) });
			}
			parts.push({ type: 'invite', code: match[1] || '', url: match[0] });
			lastIndex = regex.lastIndex;
		}

		if (lastIndex < text.length) {
			parts.push({ type: 'text', content: text.slice(lastIndex) });
		}

		return parts.length ? parts : [{ type: 'text', content: text }];
	}
</script>

<div class="flex flex-1 flex-col overflow-hidden">
	<!-- Channel header -->
	<div class="flex h-12 shrink-0 items-center border-b border-border px-4">
		<Hash class="mr-2 h-5 w-5 text-muted-foreground" />
		<h3 class="text-sm font-semibold text-foreground">{channel.name}</h3>
	</div>

	<!-- Messages -->
	<ScrollArea class="flex-1" onscroll={handleScroll} bind:viewportRef={messagesViewport}>
		<div class="px-4 py-4">
			{#if loadingHistory && messages.length === 0}
				<div class="flex items-center justify-center py-8">
					<Loader2 class="h-6 w-6 animate-spin text-primary" />
				</div>
			{/if}

			{#if !hasMore && messages.length > 0}
				<div class="mb-6 text-center">
					<p class="text-sm text-muted-foreground">
						This is the beginning of <span class="font-semibold text-foreground"
							>#{channel.name}</span
						>
					</p>
				</div>
			{/if}

			{#each messages as msg, i (msg.id)}
				<!-- Date separator -->
				{#if shouldShowDate(i)}
					<div class="my-4 flex items-center gap-4">
						<div class="h-px flex-1 bg-border"></div>
						<span class="text-xs font-medium text-muted-foreground"
							>{formatDate(msg.createdAt)}</span
						>
						<div class="h-px flex-1 bg-border"></div>
					</div>
				{/if}

				<!-- Message -->
				{@const grouped = shouldGroupWithPrev(i)}
				<div
					class="group flex gap-3 rounded px-2 py-0.5 transition hover:bg-secondary/30 {grouped
						? ''
						: 'mt-3'}"
				>
					{#if grouped}
						<div class="w-10 shrink-0">
							<span class="hidden text-[11px] text-muted-foreground group-hover:inline"
								>{formatTime(msg.createdAt)}</span
							>
						</div>
					{:else}
						<!-- Avatar -->
						<Avatar.Root class="size-10">
							<Avatar.Fallback class="bg-primary text-sm font-semibold text-primary-foreground">
								{msg.author.displayName?.charAt(0).toUpperCase() ||
									msg.author.username.charAt(0).toUpperCase()}
							</Avatar.Fallback>
						</Avatar.Root>
					{/if}

					<div class="min-w-0 flex-1">
						{#if !grouped}
							<div class="flex items-baseline gap-2">
								<span class="text-sm font-semibold text-foreground hover:underline"
									>{msg.author.displayName || msg.author.username}</span
								>
								<span class="text-[11px] text-muted-foreground">{formatTime(msg.createdAt)}</span>
							</div>
						{/if}
						<div
							class="text-sm leading-relaxed wrap-break-word whitespace-pre-wrap text-foreground/90"
						>
							{#each parseContent(msg.content) as part}
								{#if part.type === 'text'}
									{part.content}
								{:else if part.type === 'invite'}
									<div class="mt-1 mb-1">
										<a
											href="/join/{part.code}"
											class="mb-1 inline-block break-all text-blue-500 hover:underline"
										>
											{part.url}
										</a>
										<ServerInviteCard inviteCode={part.code} />
									</div>
								{/if}
							{/each}
						</div>
					</div>
				</div>
			{/each}
		</div>
	</ScrollArea>

	<!-- Typing indicator -->
	<div class="h-5 px-4">
		{#if typingDisplay}
			<p class="text-xs text-muted-foreground italic">{typingDisplay}</p>
		{/if}
	</div>

	<!-- Input -->
	<div class="shrink-0 px-4 pb-4">
		<form onsubmit={handleSend} class="relative">
			<Input
				type="text"
				bind:value={newMessage}
				oninput={handleTyping}
				onkeydown={handleKeydown}
				placeholder="Message #{channel.name}"
				class="w-full rounded-xl border-input bg-background px-4 py-6 pr-12 text-sm text-foreground placeholder:text-muted-foreground focus-visible:ring-ring focus-visible:ring-offset-0"
			/>
			<Button
				type="submit"
				disabled={!newMessage.trim() || sending}
				variant="ghost"
				size="icon"
				class="absolute top-1/2 right-2 -translate-y-1/2 text-muted-foreground transition hover:bg-transparent hover:text-primary disabled:opacity-30"
			>
				<SendHorizontal class="h-5 w-5" />
			</Button>
		</form>
	</div>
</div>
