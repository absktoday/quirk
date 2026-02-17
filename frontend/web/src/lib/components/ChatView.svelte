<script lang="ts">
	import type { Channel, Message, WsMessage } from '$lib/types';
	import * as api from '$lib/api';
	import { getAuth } from '$lib/auth.svelte';
	import { onMount, tick } from 'svelte';

	let { channel }: { channel: Channel } = $props();

	const auth = getAuth();

	let messages = $state<Message[]>([]);
	let newMessage = $state('');
	let sending = $state(false);
	let loadingHistory = $state(false);
	let hasMore = $state(true);
	let ws = $state<WebSocket | null>(null);
	let messagesContainer: HTMLElement | undefined = $state();
	let typingUsers = $state<Map<string, string>>(new Map());
	let typingTimeout: ReturnType<typeof setTimeout> | null = null;
	let lastTypingSent = $state(0);

	const typingDisplay = $derived(
		typingUsers.size > 0
			? [...typingUsers.values()].join(', ') +
					(typingUsers.size === 1 ? ' is typing...' : ' are typing...')
			: ''
	);

	// Reconnect when channel changes
	$effect(() => {
		const ch = channel;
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
				} else if (data.type === 'typing' && data.userId && data.username) {
					if (data.userId !== auth.user?.id) {
						const newMap = new Map(typingUsers);
						newMap.set(data.userId, data.username);
						typingUsers = newMap;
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
			// Reconnect after a short delay
			setTimeout(() => {
				if (channel.id === channelId) {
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
		if (messagesContainer) {
			messagesContainer.scrollTop = messagesContainer.scrollHeight;
		}
	}

	function handleScroll() {
		if (messagesContainer && messagesContainer.scrollTop < 100) {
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
</script>

<div class="flex flex-1 flex-col overflow-hidden">
	<!-- Channel header -->
	<div class="flex h-12 flex-shrink-0 items-center border-b border-quirk-border px-4">
		<span class="mr-2 text-lg text-quirk-text-muted">#</span>
		<h3 class="text-sm font-semibold text-quirk-text-primary">{channel.name}</h3>
	</div>

	<!-- Messages -->
	<div
		bind:this={messagesContainer}
		onscroll={handleScroll}
		class="flex-1 overflow-y-auto px-4 py-4"
	>
		{#if loadingHistory && messages.length === 0}
			<div class="flex items-center justify-center py-8">
				<div
					class="h-6 w-6 animate-spin rounded-full border-2 border-quirk-accent border-t-transparent"
				></div>
			</div>
		{/if}

		{#if !hasMore && messages.length > 0}
			<div class="mb-6 text-center">
				<p class="text-sm text-quirk-text-muted">
					This is the beginning of <span class="font-semibold text-quirk-text-secondary"
						>#{channel.name}</span
					>
				</p>
			</div>
		{/if}

		{#each messages as msg, i (msg.id)}
			<!-- Date separator -->
			{#if shouldShowDate(i)}
				<div class="my-4 flex items-center gap-4">
					<div class="h-px flex-1 bg-quirk-border"></div>
					<span class="text-xs font-medium text-quirk-text-muted">{formatDate(msg.createdAt)}</span>
					<div class="h-px flex-1 bg-quirk-border"></div>
				</div>
			{/if}

			<!-- Message -->
			{@const grouped = shouldGroupWithPrev(i)}
			<div
				class="group flex gap-3 rounded px-2 py-0.5 transition hover:bg-quirk-bg-medium/30 {grouped
					? ''
					: 'mt-3'}"
			>
				{#if grouped}
					<div class="w-10 flex-shrink-0">
						<span class="hidden text-[11px] text-quirk-text-muted group-hover:inline"
							>{formatTime(msg.createdAt)}</span
						>
					</div>
				{:else}
					<!-- Avatar -->
					<div
						class="flex h-10 w-10 flex-shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-quirk-accent to-purple-500 text-sm font-semibold text-white"
					>
						{msg.author.displayName?.charAt(0).toUpperCase() ||
							msg.author.username.charAt(0).toUpperCase()}
					</div>
				{/if}

				<div class="min-w-0 flex-1">
					{#if !grouped}
						<div class="flex items-baseline gap-2">
							<span class="text-sm font-semibold text-quirk-text-primary hover:underline"
								>{msg.author.displayName || msg.author.username}</span
							>
							<span class="text-[11px] text-quirk-text-muted">{formatTime(msg.createdAt)}</span>
						</div>
					{/if}
					<p
						class="text-sm leading-relaxed break-words whitespace-pre-wrap text-quirk-text-primary/90"
					>
						{msg.content}
					</p>
				</div>
			</div>
		{/each}
	</div>

	<!-- Typing indicator -->
	{#if typingDisplay}
		<div class="px-4 pb-0.5">
			<p class="text-xs text-quirk-text-muted italic">{typingDisplay}</p>
		</div>
	{/if}

	<!-- Input -->
	<div class="flex-shrink-0 px-4 pb-4">
		<form onsubmit={handleSend} class="relative">
			<input
				type="text"
				bind:value={newMessage}
				oninput={handleTyping}
				onkeydown={handleKeydown}
				placeholder="Message #{channel.name}"
				class="w-full rounded-xl border border-quirk-border bg-quirk-bg-medium px-4 py-3 pr-12 text-sm text-quirk-text-primary placeholder-quirk-text-muted transition focus:border-quirk-accent focus:ring-1 focus:ring-quirk-accent focus:outline-none"
			/>
			<button
				type="submit"
				disabled={!newMessage.trim() || sending}
				title="Send message"
				class="absolute top-1/2 right-2 -translate-y-1/2 cursor-pointer rounded-lg p-2 text-quirk-text-muted transition hover:text-quirk-accent disabled:opacity-30"
			>
				<svg class="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
					<path
						stroke-linecap="round"
						stroke-linejoin="round"
						d="M6 12L3.269 3.126A59.768 59.768 0 0121.485 12 59.77 59.77 0 013.27 20.876L5.999 12zm0 0h7.5"
					/>
				</svg>
			</button>
		</form>
	</div>
</div>
