package magetils.client.callouts;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

/**
 * Watches incoming chat for boss callouts and keeps the ones that are still worth showing.
 *
 * <p>Each boss holds a single entry: a boss shouting a new attack replaces its previous line rather
 * than stacking up, so a long fight cannot push everything else off the HUD.
 */
public final class CalloutTracker {
	/** How long an entry spends fading out at the end of its life. */
	private static final long FADE_MILLIS = 500L;

	/** Guarded by itself: messages arrive on the client thread, but rendering must not trip over a resize. */
	private static final List<Active> ACTIVE = new ArrayList<>();

	private CalloutTracker() {
	}

	/**
	 * A callout together with the window it is displayed for.
	 *
	 * @param callout the parsed chat line
	 * @param start   when it was received
	 * @param expiry  when it disappears
	 */
	public record Active(BossCallout callout, long start, long expiry) {
		/** How much of the display window is left, from 1 down to 0. */
		public float remaining(final long now) {
			long total = this.expiry - this.start;

			if (total <= 0L) {
				return 0.0F;
			}

			return Math.clamp((this.expiry - now) / (float) total, 0.0F, 1.0F);
		}

		/** Fully opaque until the last {@value #FADE_MILLIS} milliseconds, then fading to nothing. */
		public float alpha(final long now) {
			long left = this.expiry - now;

			if (left <= 0L) {
				return 0.0F;
			}

			if (left >= FADE_MILLIS) {
				return 1.0F;
			}

			return left / (float) FADE_MILLIS;
		}
	}

	public static void register() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> accept(message.getString()));
		ClientReceiveMessageEvents.CHAT.register(
			(message, playerChatMessage, sender, boundChatType, timeStamp) -> accept(message.getString())
		);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
	}

	/**
	 * Parses a chat line and shows it if it is a boss callout.
	 *
	 * @return true if the line was a callout
	 */
	public static boolean accept(final String message) {
		BossCallout callout = BossCallout.parse(message);

		if (callout == null) {
			return false;
		}

		show(callout);
		return true;
	}

	/** Puts a callout on the HUD, replacing whatever that boss was shouting before. */
	public static void show(final BossCallout callout) {
		long now = Util.getMillis();
		Active entry = new Active(callout, now, now + CalloutConfig.get().durationMillis());

		synchronized (ACTIVE) {
			ACTIVE.removeIf(active -> active.callout().boss().equals(callout.boss()));
			ACTIVE.addFirst(entry);
			trim(now);
		}
	}

	/** The callouts to draw, newest first. */
	public static List<Active> active() {
		synchronized (ACTIVE) {
			trim(Util.getMillis());
			return List.copyOf(ACTIVE);
		}
	}

	public static void clear() {
		synchronized (ACTIVE) {
			ACTIVE.clear();
		}
	}

	/** Drops expired entries and anything past the configured limit. Call while holding the lock. */
	private static void trim(final long now) {
		ACTIVE.removeIf(active -> active.expiry() <= now);

		int limit = CalloutConfig.get().maxVisible();

		while (ACTIVE.size() > limit) {
			ACTIVE.removeLast();
		}
	}
}
