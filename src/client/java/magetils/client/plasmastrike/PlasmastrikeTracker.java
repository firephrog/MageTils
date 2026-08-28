package magetils.client.plasmastrike;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Times Delta's Plasmastrike Cannon and measures how far the player drifts while it fires.
 *
 * <p>Delta announces the attack in chat, then fires {@value #WINDUP_MILLIS} milliseconds later. From
 * that moment the HUD shows how far the player has moved from where they were standing, and that
 * reference point is retaken every {@value #RESET_MILLIS} milliseconds, so the number always answers
 * "how far have I moved in this window" rather than "how far have I moved since the cast started".
 *
 * <p>The trigger is anchored to the start of the whole message, the same guard
 * {@code SemiramisGauntlet} uses: a player typing "Delta Plasmastrike" only ever shows up behind
 * their name, so their chatter cannot arm the timer.
 */
public final class PlasmastrikeTracker {
	/** How long after the announcement the cannon actually fires, and the HUD appears. */
	public static final long WINDUP_MILLIS = 6500L;
	/** How often the measurement is taken from scratch. */
	public static final long RESET_MILLIS = 1500L;
	/** How long the HUD stays up once it appears. Not something the server tells us; see the README. */
	public static final long TRACK_MILLIS = 10_000L;

	/** Every line the boss speaks starts with its name. */
	private static final Pattern PREFIX = Pattern.compile("^Delta\b", Pattern.CASE_INSENSITIVE);
	/** The attack name, matched anywhere in the line so the server's decoration does not matter. */
	private static final String ATTACK = "plasmastrike";

	/** Legacy section-sign colour codes, in case the server sends them as literal text. */
	private static final Pattern FORMATTING_CODES = Pattern.compile("\u00a7.");

	/** When the HUD appears, or 0 when nothing is armed. Written from chat, read while rendering. */
	private static volatile long showAt;
	/** When the HUD disappears again. */
	private static volatile long hideAt;
	/** Start of the current measurement window, or 0 before the first one has been opened. */
	private static volatile long windowStart;
	/** Distance in blocks from the current window's reference point. */
	private static volatile double distance;

	/** Where the player stood when the current window opened. Only touched on the client thread. */
	private static Vec3 anchor = Vec3.ZERO;

	private PlasmastrikeTracker() {
	}

	public static void register() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> accept(message.getString()));
		ClientReceiveMessageEvents.CHAT.register(
			(message, playerChatMessage, sender, boundChatType, timeStamp) -> accept(message.getString())
		);
		ClientTickEvents.END_CLIENT_TICK.register(PlasmastrikeTracker::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
	}

	/**
	 * Arms the timer if the line is Delta calling the Plasmastrike Cannon.
	 *
	 * @param message the message as plain text
	 * @return true if the line armed the timer
	 */
	public static boolean accept(final String message) {
		String plain = FORMATTING_CODES.matcher(message).replaceAll("").stripLeading();

		if (!PREFIX.matcher(plain).find() || !plain.toLowerCase(Locale.ROOT).contains(ATTACK)) {
			return false;
		}

		arm();
		return true;
	}

	/** Starts the wind-up, as if Delta had just called the attack. A second call restarts it. */
	public static void arm() {
		long now = Util.getMillis();
		showAt = now + WINDUP_MILLIS;
		hideAt = showAt + TRACK_MILLIS;
		windowStart = 0L;
		distance = 0.0D;
	}

	/**
	 * Retakes the reference point when the window runs out and measures the drift from it.
	 *
	 * <p>Windows advance by whole {@value #RESET_MILLIS} millisecond steps rather than restarting at
	 * the current time, so a slow tick cannot push the cadence out of step with the cannon.
	 */
	private static void tick(final Minecraft client) {
		LocalPlayer player = client.player;
		long start = showAt;

		if (start == 0L) {
			return;
		}

		if (player == null) {
			clear();
			return;
		}

		long now = Util.getMillis();

		if (now >= hideAt) {
			clear();
			return;
		}

		// Still winding up: nothing is drawn and nothing is measured yet.
		if (now < start) {
			return;
		}

		Vec3 position = player.position();

		if (windowStart == 0L) {
			anchor = position;
			windowStart = start;
		}

		long windowsPassed = (now - windowStart) / RESET_MILLIS;

		if (windowsPassed > 0L) {
			anchor = position;
			windowStart += windowsPassed * RESET_MILLIS;
		}

		distance = position.distanceTo(anchor);
	}

	/** True once the wind-up is over and the HUD should be on screen. */
	public static boolean visible() {
		long start = showAt;

		if (start == 0L || windowStart == 0L) {
			return false;
		}

		long now = Util.getMillis();

		return now >= start && now < hideAt;
	}

	/** Distance in blocks the player has moved since the current window opened. */
	public static double distance() {
		return distance;
	}

	/** How much of the current measurement window is left, from 1 down to 0. */
	public static float windowRemaining() {
		long open = windowStart;

		if (open == 0L) {
			return 0.0F;
		}

		long left = open + RESET_MILLIS - Util.getMillis();

		return Math.clamp(left / (float) RESET_MILLIS, 0.0F, 1.0F);
	}

	public static void clear() {
		showAt = 0L;
		hideAt = 0L;
		windowStart = 0L;
		distance = 0.0D;
		anchor = Vec3.ZERO;
	}
}
