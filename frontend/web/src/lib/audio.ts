export function playVoiceSound(type: 'join' | 'leave') {
	if (typeof window === 'undefined') return;

	const AudioContext = window.AudioContext || (window as any).webkitAudioContext;
	if (!AudioContext) return;

	try {
		const ctx = new AudioContext();

		const playTone = (freq: number, startTime: number, duration: number) => {
			const osc = ctx.createOscillator();
			const gain = ctx.createGain();

			osc.connect(gain);
			gain.connect(ctx.destination);

			osc.type = 'sine'; // A smooth sine wave
			osc.frequency.setValueAtTime(freq, startTime);

			// Envelope for a gentle ping
			gain.gain.setValueAtTime(0, startTime);
			gain.gain.linearRampToValueAtTime(0.15, startTime + 0.02);
			gain.gain.exponentialRampToValueAtTime(0.001, startTime + duration);

			osc.start(startTime);
			osc.stop(startTime + duration);
		};

		const now = ctx.currentTime;

		if (type === 'join') {
			// Ascending tones (A4 -> C#5)
			playTone(440, now, 0.2);
			playTone(554.37, now + 0.12, 0.3);
		} else {
			// Descending tones (C#5 -> A4)
			playTone(554.37, now, 0.2);
			playTone(440, now + 0.12, 0.3);
		}
	} catch (e) {
		console.warn('Failed to play voice sound effect:', e);
	}
}
