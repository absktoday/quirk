class PresenceState {
	// userId -> status
	statuses = $state<Record<string, string>>({});

	// userId -> voiceChannelId
	voiceChannels = $state<Record<string, string | null>>({});

	updateStatus(userId: string, status: string) {
		this.statuses[userId] = status;
	}

	getStatus(userId: string, fallback: string = 'OFFLINE') {
		return this.statuses[userId] || fallback;
	}

	updateVoiceChannel(userId: string, channelId: string | null) {
		if (channelId === null) {
			delete this.voiceChannels[userId];
		} else {
			this.voiceChannels[userId] = channelId;
		}
	}

	getVoiceChannel(userId: string): string | null {
		return this.voiceChannels[userId] || null;
	}
}

const presenceState = new PresenceState();

export function getPresence() {
	return presenceState;
}

export { presenceState as presence };
