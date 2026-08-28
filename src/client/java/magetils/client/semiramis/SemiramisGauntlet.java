package magetils.client.semiramis;

import magetils.client.cooldowns.ActiveCooldown;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Keeps the Semiramis Gauntlet's chatter out of chat, and times its heal off the line it speaks.
 *
 * <p>The gauntlet talks constantly, so every line it opens with its name is swallowed. The
 * match is deliberately anchored to the start of the whole message: a player typing the same words
 * only ever shows up behind their name, so their message cannot be mistaken for the gauntlet's.
 *
 * <p>The heal is the one line worth keeping something from. The server never puts the gauntlet on a
 * real cooldown the client can see, so the {@value #HEAL_TRIGGER} taunt starts a
 * {@value #HEAL_COOLDOWN_SECONDS} second timer here, drawn on the item like any other cooldown.
 */
public final class SemiramisGauntlet {
	/**
	 * Every line the gauntlet speaks starts with this.
	 *
	 * <p>Both spellings of the name are matched. The gauntlet was reported as saying "Seriramis AI"
	 * and the item is named for Semiramis; matching either costs nothing, where betting on one would
	 * leave the filter quietly doing nothing over a single letter.
	 */
	private static final Pattern PREFIX = Pattern.compile("^Se[rm]iramis AI");
	/** What the gauntlet taunts while the heal goes off. */
	private static final String HEAL_TRIGGER = "try dodging";
	public static final int HEAL_COOLDOWN_SECONDS = 100;
	private static final long HEAL_COOLDOWN_MILLIS = HEAL_COOLDOWN_SECONDS * 1000L;

	/** Matched against the item's name, in case the server dresses the gauntlet up differently. */
	private static final Pattern ITEM_NAME = Pattern.compile("se[rm]iramis gauntlet", Pattern.CASE_INSENSITIVE);

	/** Legacy section-sign colour codes, in case the server sends them as literal text. */
	private static final Pattern FORMATTING_CODES = Pattern.compile("\u00a7.");

	/** Zero when the heal is off cooldown. Written from chat, read while rendering. */
	private static volatile long healStart;
	private static volatile long healEnd;

	private SemiramisGauntlet() {
	}

	public static void register() {
		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> allow(message));
		ClientReceiveMessageEvents.ALLOW_CHAT.register(
			(message, playerChatMessage, sender, boundChatType, timeStamp) -> allow(message)
		);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
	}

	/**
	 * Decides whether a received message is shown.
	 *
	 * @return false for the gauntlet's own chatter, which is dropped
	 */
	public static boolean allow(final Component message) {
		String plain = FORMATTING_CODES.matcher(message.getString()).replaceAll("").stripLeading();

		if (!PREFIX.matcher(plain).find()) {
			return true;
		}

		if (plain.toLowerCase(Locale.ROOT).contains(HEAL_TRIGGER)) {
			startHealCooldown();
		}

		return false;
	}

	/** Starts the heal cooldown, as if the gauntlet had just healed. */
	public static void startHealCooldown() {
		long now = Util.getMillis();
		healStart = now;
		healEnd = now + HEAL_COOLDOWN_MILLIS;
	}

	/**
	 * The heal cooldown, if it is running and this is the gauntlet it belongs to.
	 *
	 * @return the cooldown to draw, or null if there is nothing to draw on this item
	 */
	public static @Nullable ActiveCooldown cooldownFor(final ItemStack stack) {
		long end = healEnd;

		if (end == 0L || !isGauntlet(stack)) {
			return null;
		}

		long now = Util.getMillis();

		if (now >= end) {
			clear();
			return null;
		}

		long left = end - now;

		return new ActiveCooldown(left / (float) (end - healStart), left / 1000.0F);
	}

	public static boolean isGauntlet(final ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		String name = FORMATTING_CODES.matcher(stack.getHoverName().getString()).replaceAll("");

		return ITEM_NAME.matcher(name).find();
	}

	public static void clear() {
		healStart = 0L;
		healEnd = 0L;
	}
}
