package magetils.client.cooldowns;

import magetils.client.mixin.CooldownInstanceAccessor;
import magetils.client.mixin.ItemCooldownsAccessor;
import magetils.client.semiramis.SemiramisGauntlet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

/**
 * Draws item cooldowns as a clock face instead of the vanilla bar that wipes up the slot.
 *
 * <p>The clock is a ring rather than a filled disc. The white arc is what is left of the cooldown
 * and is cut away clockwise from twelve o'clock as it runs down; the dark arc behind it is the part
 * already served, and keeps the ring readable over a light item. The middle is left clear so the
 * item still shows through, with the seconds remaining printed in it. This replaces the vanilla
 * overlay wholesale - see {@code GuiGraphicsExtractorMixin}.
 */
public final class CooldownOverlay {
	/** Item slots are 16x16, and everything here is laid out inside that square. */
	private static final int SLOT_SIZE = 16;
	/** Cells per slot pixel when rasterising the ring. Higher is rounder and costs more fills. */
	private static final int SUBDIVISIONS = 2;
	private static final int GRID = SLOT_SIZE * SUBDIVISIONS;
	private static final float RADIUS = GRID / 2.0F;
	/** Where the ring stops on the way in, as a fraction of the radius. What is left is the hole. */
	private static final float HOLE = 0.6F;
	private static final float HOLE_RADIUS = RADIUS * HOLE;

	/** What the cooldown still has to run. White so it does not vanish into a dark background. */
	private static final int REMAINING = 0xB3FFFFFF;
	/** The part already served, kept dark so the ring reads over a light item too. */
	private static final int TRACK = 0x80000000;
	private static final int COUNTDOWN = 0xFFFFFFFF;

	private static final float TICKS_PER_SECOND = 20.0F;
	/** How wide the countdown may get before it is scaled down to sit inside the ring. */
	private static final float COUNTDOWN_FIT = SLOT_SIZE * HOLE + 1.0F;

	private CooldownOverlay() {
	}

	/**
	 * Draws the cooldown clock over the slot at the given position, if that item is on cooldown.
	 *
	 * @param x left edge of the 16x16 item
	 * @param y top edge of the 16x16 item
	 */
	public static void render(final GuiGraphicsExtractor graphics, final ItemStack stack, final int x, final int y) {
		ActiveCooldown cooldown = resolve(stack);

		if (cooldown == null || cooldown.progress() <= 0.0F) {
			return;
		}

		ring(graphics, x, y, cooldown.progress());
		countdown(graphics, Minecraft.getInstance().font, x, y, cooldown.secondsLeft());
	}

	/** The cooldown running on this item, vanilla or one of ours, or null if it is ready. */
	private static @Nullable ActiveCooldown resolve(final ItemStack stack) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;

		if (player == null || stack.isEmpty()) {
			return null;
		}

		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		ItemCooldowns cooldowns = player.getCooldowns();
		float progress = cooldowns.getCooldownPercent(stack, partialTick);

		if (progress > 0.0F) {
			return new ActiveCooldown(progress, secondsLeft(cooldowns, stack, partialTick));
		}

		// Cooldowns the server never told the client about, read off the boss's chatter instead.
		return SemiramisGauntlet.cooldownFor(stack);
	}

	/**
	 * How long the vanilla cooldown has left.
	 *
	 * <p>{@code ItemCooldowns} only exposes the fraction remaining, so the end tick has to be read
	 * straight off the cooldown it is holding.
	 */
	private static float secondsLeft(final ItemCooldowns cooldowns, final ItemStack stack, final float partialTick) {
		Map<Identifier, ?> running = ((ItemCooldownsAccessor) cooldowns).magetils$cooldowns();
		Object instance = running.get(cooldowns.getCooldownGroup(stack));

		if (instance == null) {
			return 0.0F;
		}

		int end = ((CooldownInstanceAccessor) instance).magetils$endTime();
		float ticksLeft = end - (((ItemCooldownsAccessor) cooldowns).magetils$tickCount() + partialTick);

		return Math.max(0.0F, ticksLeft) / TICKS_PER_SECOND;
	}

	// --- drawing ---------------------------------------------------------------------------------

	/** Draws the clock ring: a white arc for what is left to run, closed by a dark arc for the rest. */
	private static void ring(final GuiGraphicsExtractor graphics, final int x, final int y, final float progress) {
		// The part already served, as an angle measured clockwise from twelve o'clock.
		double elapsed = 2.0 * Math.PI * (1.0F - Math.min(progress, 1.0F));
		float handX = (float) Math.sin(elapsed);
		float handY = (float) -Math.cos(elapsed);
		boolean reflex = elapsed > Math.PI;

		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(1.0F / SUBDIVISIONS, 1.0F / SUBDIVISIONS);

		// Only axis aligned rectangles can be filled, so the ring is walked a row at a time and
		// neighbouring cells of the same colour are merged into one fill. A run is flushed as soon as
		// the colour changes, and the column past the last one closes whatever is still open.
		for (int row = 0; row < GRID; row++) {
			float cellY = row + 0.5F - RADIUS;
			int runColour = 0;
			int start = 0;

			for (int column = 0; column <= GRID; column++) {
				int colour = column < GRID ? colourAt(column + 0.5F - RADIUS, cellY, handX, handY, reflex) : 0;

				if (colour == runColour) {
					continue;
				}

				if (runColour != 0) {
					graphics.fill(start, row, column, row + 1, runColour);
				}

				runColour = colour;
				start = column;
			}
		}

		graphics.pose().popMatrix();
	}

	/**
	 * The colour of a cell of the ring, given relative to the middle of the clock.
	 *
	 * @param handX  x of the unit vector along the sweeping hand
	 * @param handY  y of the same vector, pointing down the screen like every other gui coordinate
	 * @param reflex whether more than half the cooldown has already gone by
	 * @return the colour to fill, or zero for the hole in the middle and everything outside the ring
	 */
	private static int colourAt(final float cellX, final float cellY, final float handX, final float handY, final boolean reflex) {
		float distance = cellX * cellX + cellY * cellY;

		if (distance > RADIUS * RADIUS || distance < HOLE_RADIUS * HOLE_RADIUS) {
			return 0;
		}

		// The elapsed wedge runs from twelve o'clock to the hand. Its first half turn is everything
		// right of twelve; the hand cuts that down further, and once the wedge turns reflex the two
		// half plane tests stop intersecting and start unioning.
		boolean pastNoon = cellX >= 0.0F;
		boolean beforeHand = cellX * handY - cellY * handX >= 0.0F;

		return (reflex ? pastNoon || beforeHand : pastNoon && beforeHand) ? TRACK : REMAINING;
	}

	/** Prints the seconds left in the hole in the ring, shrunk if it would not otherwise fit. */
	private static void countdown(final GuiGraphicsExtractor graphics, final Font font, final int x, final int y, final float secondsLeft) {
		String text = format(secondsLeft);
		int width = font.width(text);
		float scale = Math.min(1.0F, COUNTDOWN_FIT / Math.max(1, width));

		graphics.pose().pushMatrix();
		graphics.pose().translate(x + SLOT_SIZE / 2.0F, y + SLOT_SIZE / 2.0F);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, -width / 2, -font.lineHeight / 2, COUNTDOWN, true);
		graphics.pose().popMatrix();
	}

	/** Whole seconds while there is more than one left, then tenths so the last second still moves. */
	private static String format(final float secondsLeft) {
		if (secondsLeft >= 1.0F) {
			return String.valueOf((int) Math.ceil(secondsLeft));
		}

		return String.format(Locale.ROOT, "%.1f", Math.max(0.0F, secondsLeft));
	}
}
