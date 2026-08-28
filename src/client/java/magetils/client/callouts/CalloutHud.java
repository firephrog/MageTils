package magetils.client.callouts;

import magetils.client.callouts.CalloutTracker.Active;
import magetils.client.gui.CalloutsScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

import java.util.List;

/**
 * Draws the boss callouts that {@link CalloutTracker} is holding.
 *
 * <p>The same drawing code backs the HUD and the draggable preview in {@link CalloutsScreen}, so
 * what you position in that screen is exactly what you get in a fight.
 */
public final class CalloutHud implements HudElement {
	public static final CalloutHud INSTANCE = new CalloutHud();

	/** The arrows the server puts between the boss and its attack (U+203A). */
	public static final String ARROWS = "››";

	/** Height of one callout box, and the gap between stacked boxes. */
	public static final int ENTRY_HEIGHT = 33;
	public static final int ENTRY_GAP = 3;

	private static final int PADDING_X = 6;
	private static final int NAME_Y = 5;
	private static final int ATTACK_Y = 17;
	private static final int BAR_Y = 28;
	private static final int BAR_HEIGHT = 2;
	/** Space between the boss name and its level. */
	private static final int NAME_GAP = 6;
	/** Content width a box never shrinks below, so short attack names still look deliberate. */
	private static final int MIN_CONTENT_WIDTH = 108;

	private static final int BACKGROUND = 0x0B0A12;
	private static final int BORDER = 0xC8A24B;
	private static final int NAME = 0xFFD24A;
	private static final int LEVEL = 0x9A9AA5;
	private static final int ARROW = 0xFF5555;
	private static final int ATTACK = 0xFFFFFF;
	private static final int BAR_TRACK = 0xFFFFFF;
	private static final int BAR_FILL = 0xFFC03A;

	private CalloutHud() {
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
		CalloutConfig config = CalloutConfig.get();

		if (!config.enabled()) {
			return;
		}

		Minecraft client = Minecraft.getInstance();

		// The configuration screen draws its own draggable copy; drawing both would double up.
		if (client.gui.screen() instanceof CalloutsScreen) {
			return;
		}

		render(graphics, client.font, CalloutTracker.active(), config, graphics.guiWidth(), graphics.guiHeight(), Util.getMillis());
	}

	// --- geometry --------------------------------------------------------------------------------

	/** Unscaled width of the box holding the given callouts. */
	public static int boxWidth(final Font font, final List<Active> entries) {
		int width = MIN_CONTENT_WIDTH;

		for (Active entry : entries) {
			BossCallout callout = entry.callout();
			width = Math.max(width, font.width(callout.boss()) + NAME_GAP + font.width(levelText(callout)));
			width = Math.max(width, font.width(ARROWS + " ") + font.width(callout.attack()));
		}

		return width + PADDING_X * 2;
	}

	/** Unscaled height of a stack of the given number of callouts. */
	public static int boxHeight(final int count) {
		return count <= 0 ? 0 : count * ENTRY_HEIGHT + (count - 1) * ENTRY_GAP;
	}

	/** Screen x of the box's left edge, kept inside the screen. */
	public static int left(final CalloutConfig config, final int scaledWidth, final int screenWidth) {
		return Math.clamp(Math.round(config.x() * screenWidth - scaledWidth / 2.0F), 0, Math.max(0, screenWidth - scaledWidth));
	}

	/** Screen y of the box's top edge, kept inside the screen. */
	public static int top(final CalloutConfig config, final int scaledHeight, final int screenHeight) {
		return Math.clamp(Math.round(config.y() * screenHeight), 0, Math.max(0, screenHeight - scaledHeight));
	}

	// --- drawing ---------------------------------------------------------------------------------

	public static void render(
		final GuiGraphicsExtractor graphics,
		final Font font,
		final List<Active> entries,
		final CalloutConfig config,
		final int screenWidth,
		final int screenHeight,
		final long now
	) {
		if (entries.isEmpty()) {
			return;
		}

		int width = boxWidth(font, entries);
		int height = boxHeight(entries.size());
		float scale = config.scale();
		int x = left(config, Math.round(width * scale), screenWidth);
		int y = top(config, Math.round(height * scale), screenHeight);

		graphics.pose().pushMatrix();
		graphics.pose().translate((float) x, (float) y);
		graphics.pose().scale(scale, scale);

		int offset = 0;

		for (Active entry : entries) {
			renderEntry(graphics, font, entry, width, offset, now);
			offset += ENTRY_HEIGHT + ENTRY_GAP;
		}

		graphics.pose().popMatrix();
	}

	private static void renderEntry(
		final GuiGraphicsExtractor graphics, final Font font, final Active entry, final int width, final int y, final long now
	) {
		float alpha = entry.alpha(now);

		// Below this the text renderer drops the draw call anyway.
		if (alpha <= 0.03F) {
			return;
		}

		BossCallout callout = entry.callout();

		graphics.fill(0, y, width, y + ENTRY_HEIGHT, argb(alpha * 0.78F, BACKGROUND));
		graphics.outline(0, y, width, ENTRY_HEIGHT, argb(alpha * 0.85F, BORDER));

		String level = levelText(callout);
		int nameWidth = font.width(callout.boss());
		int nameX = (width - (nameWidth + NAME_GAP + font.width(level))) / 2;
		graphics.text(font, callout.boss(), nameX, y + NAME_Y, argb(alpha, NAME), true);
		graphics.text(font, level, nameX + nameWidth + NAME_GAP, y + NAME_Y, argb(alpha, LEVEL), true);

		int arrowsWidth = font.width(ARROWS + " ");
		int attackX = (width - (arrowsWidth + font.width(callout.attack()))) / 2;
		graphics.text(font, ARROWS, attackX, y + ATTACK_Y, argb(alpha, ARROW), true);
		graphics.text(font, callout.attack(), attackX + arrowsWidth, y + ATTACK_Y, argb(alpha, ATTACK), true);

		int barWidth = width - PADDING_X * 2;
		graphics.fill(PADDING_X, y + BAR_Y, PADDING_X + barWidth, y + BAR_Y + BAR_HEIGHT, argb(alpha * 0.25F, BAR_TRACK));

		int filled = Math.round(barWidth * entry.remaining(now));

		if (filled > 0) {
			graphics.fill(PADDING_X, y + BAR_Y, PADDING_X + filled, y + BAR_Y + BAR_HEIGHT, argb(alpha, BAR_FILL));
		}
	}

	private static String levelText(final BossCallout callout) {
		return "Lvl " + callout.level();
	}

	private static int argb(final float alpha, final int rgb) {
		return (Math.clamp(Math.round(alpha * 255.0F), 0, 255) << 24) | rgb;
	}
}
