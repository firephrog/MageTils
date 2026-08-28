package magetils.client.plasmastrike;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;

/**
 * Draws the drift readout {@link PlasmastrikeTracker} is measuring, in the middle of the screen.
 *
 * <p>The box is centred horizontally and sits {@value #CENTRE_OFFSET_Y} pixels below the middle, far
 * enough that it does not sit on top of the crosshair while the cannon is firing. Set that to zero
 * for a box centred dead on the middle of the screen.
 */
public final class PlasmastrikeHud implements HudElement {
	public static final PlasmastrikeHud INSTANCE = new PlasmastrikeHud();

	/** How far below the middle of the screen the box's centre sits, to keep the crosshair clear. */
	private static final int CENTRE_OFFSET_Y = 20;

	private static final int BOX_HEIGHT = 44;
	private static final int PADDING_X = 6;
	/** Content width the box never shrinks below, so the box does not jitter as digits come and go. */
	private static final int MIN_CONTENT_WIDTH = 100;

	private static final int TITLE_Y = 5;
	private static final int NUMBER_Y = 16;
	private static final int BAR_Y = 36;
	private static final int BAR_HEIGHT = 2;
	/** The distance is drawn at this many times the normal text size. */
	private static final float NUMBER_SCALE = 2.0F;
	/** Gap between the distance and its unit. */
	private static final int UNIT_GAP = 3;

	private static final String TITLE = "PLASMASTRIKE";
	private static final String UNIT = "blocks";

	private static final int BACKGROUND = 0x0B0A12;
	private static final int BORDER = 0xC8A24B;
	private static final int TITLE_COLOUR = 0xFF5555;
	private static final int NUMBER = 0xFFFFFF;
	private static final int UNIT_COLOUR = 0x9A9AA5;
	private static final int BAR_TRACK = 0xFFFFFF;
	private static final int BAR_FILL = 0xFFC03A;

	private static final int OPAQUE = 0xFF000000;
	/** The box is see-through enough to fight through, matching the callout boxes. */
	private static final int BACKGROUND_ALPHA = 0xC7000000;
	private static final int BORDER_ALPHA = 0xD9000000;
	private static final int TRACK_ALPHA = 0x40000000;

	private PlasmastrikeHud() {
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
		if (!PlasmastrikeTracker.visible()) {
			return;
		}

		render(
			graphics,
			Minecraft.getInstance().font,
			PlasmastrikeTracker.distance(),
			PlasmastrikeTracker.windowRemaining(),
			graphics.guiWidth(),
			graphics.guiHeight()
		);
	}

	/** The distance as it is written on the HUD. */
	public static String format(final double distance) {
		return String.format(Locale.ROOT, "%.2f", distance);
	}

	public static void render(
		final GuiGraphicsExtractor graphics,
		final Font font,
		final double distance,
		final float windowRemaining,
		final int screenWidth,
		final int screenHeight
	) {
		String number = format(distance);
		int numberWidth = Math.round(font.width(number) * NUMBER_SCALE);
		int readoutWidth = numberWidth + UNIT_GAP + font.width(UNIT);
		int width = Math.max(MIN_CONTENT_WIDTH, Math.max(readoutWidth, font.width(TITLE))) + PADDING_X * 2;

		int x = (screenWidth - width) / 2;
		int y = (screenHeight - BOX_HEIGHT) / 2 + CENTRE_OFFSET_Y;

		graphics.pose().pushMatrix();
		graphics.pose().translate((float) x, (float) y);

		graphics.fill(0, 0, width, BOX_HEIGHT, BACKGROUND_ALPHA | BACKGROUND);
		graphics.outline(0, 0, width, BOX_HEIGHT, BORDER_ALPHA | BORDER);

		graphics.text(font, TITLE, (width - font.width(TITLE)) / 2, TITLE_Y, OPAQUE | TITLE_COLOUR, true);

		// The distance is drawn scaled up, with its unit left at normal size beside it.
		int readoutX = (width - readoutWidth) / 2;

		graphics.pose().pushMatrix();
		graphics.pose().translate((float) readoutX, (float) NUMBER_Y);
		graphics.pose().scale(NUMBER_SCALE, NUMBER_SCALE);
		graphics.text(font, number, 0, 0, OPAQUE | NUMBER, true);
		graphics.pose().popMatrix();

		// Sat on the bottom of the scaled number so the two read as one line.
		int unitY = NUMBER_Y + Math.round(font.lineHeight * NUMBER_SCALE) - font.lineHeight;
		graphics.text(font, UNIT, readoutX + numberWidth + UNIT_GAP, unitY, OPAQUE | UNIT_COLOUR, true);

		int barWidth = width - PADDING_X * 2;
		graphics.fill(PADDING_X, BAR_Y, PADDING_X + barWidth, BAR_Y + BAR_HEIGHT, TRACK_ALPHA | BAR_TRACK);

		int filled = Math.round(barWidth * windowRemaining);

		if (filled > 0) {
			graphics.fill(PADDING_X, BAR_Y, PADDING_X + filled, BAR_Y + BAR_HEIGHT, OPAQUE | BAR_FILL);
		}

		graphics.pose().popMatrix();
	}
}
