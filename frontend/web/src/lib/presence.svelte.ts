class PresenceState {
	// userId -> status
	statuses = $state<Record<string, string>>({});

	updateStatus(userId: string, status: string) {
		this.statuses[userId] = status;
	}

	getStatus(userId: string, fallback: string = 'OFFLINE') {
		return this.statuses[userId] || fallback;
	}
}

const presenceState = new PresenceState();

export function getPresence() {
	return presenceState;
}

export { presenceState as presence };
