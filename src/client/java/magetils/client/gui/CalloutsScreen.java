package magetils.client.gui;

import magetils.client.callouts.BossCallout;
import magetils.client.callouts.CalloutConfig;
import magetils.client.callouts.CalloutHud;
import magetils.client.callouts.CalloutTracker;
import magetils.client.callouts.CalloutTracker.Active;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.List;

/**
 * The screen behind {@code /magetils callouts}: drag the boss callout HUD where you want it and
 * tune how it behaves.
 *
 * <p>The preview is the real HUD renderer, positioned from the same configuration, so dragging it
 * here moves the thing you see in a fight. Live callouts are previewed if any are on screen,
 * otherwise a sample boss stands in.
 */
public class CalloutsScreen extends Screen {
	private static final BossCallout SAMPLE = new BossCallout("Fallen Mineran", 100, "Fallen Judgement");

	/** How close to the middle of the screen the box snaps while dragging. */
	private static final int SNAP_PIXELS = 4;

	private static final int TITLE_COLOR = 0xFFFFFFFF;
	private static final int HINT_COLOR = 0xFFA0A0A8;
	private static final int VALUE_COLOR = 0xFFE0E0E0;
	private static final int GUIDE_COLOR = 0x40FFD24A;

	private static final int BLOCK_WIDTH = 110;
	private static final int BLOCK_GAP = 12;
	private static final int STEPPER_WIDTH = 18;
	private static final int BUTTON_HEIGHT = 20;

	private final int[] blockX = new int[3];
	private int controlsY;

	private boolean dragging;
	private int grabX;
	private int grabY;

	public CalloutsScreen() {
		super(Component.literal("MageTils Callouts"));
	}

	/** The box the preview occupies on screen, in real pixels. */
	private record Rect(int x, int y, int width, int height) {
		boolean contains(final double mouseX, final double mouseY) {
			return mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
		}
	}

	@Override
	protected void init() {
		CalloutConfig config = CalloutConfig.get();

		int row = BLOCK_WIDTH * 3 + BLOCK_GAP * 2;
		int rowLeft = (this.width - row) / 2;
		this.controlsY = this.height - 58;

		for (int i = 0; i < this.blockX.length; i++) {
			this.blockX[i] = rowLeft + i * (BLOCK_WIDTH + BLOCK_GAP);
		}

		this.addStepper(0, () -> config.setScale(config.scale() - CalloutConfig.SCALE_STEP), () -> config.setScale(config.scale() + CalloutConfig.SCALE_STEP));
		this.addStepper(
			1,
			() -> config.setDurationMillis(config.durationMillis() - CalloutConfig.DURATION_STEP),
			() -> config.setDurationMillis(config.durationMillis() + CalloutConfig.DURATION_STEP)
		);
		this.addStepper(2, () -> config.setMaxVisible(config.maxVisible() - 1), () -> config.setMaxVisible(config.maxVisible() + 1));

		int bottomY = this.height - 28;
		int[] widths = {72, 88, 96, 60};
		int bottomWidth = widths[0] + widths[1] + widths[2] + widths[3] + 18;
		int x = (this.width - bottomWidth) / 2;

		this.addRenderableWidget(
			Button.builder(Component.literal("HUD: " + (config.enabled() ? "On" : "Off")), button -> {
					config.setEnabled(!config.enabled());
					config.save();
					this.rebuildWidgets();
				})
				.bounds(x, bottomY, widths[0], BUTTON_HEIGHT)
				.build()
		);
		x += widths[0] + 6;

		this.addRenderableWidget(
			Button.builder(Component.literal("Test callout"), button -> CalloutTracker.show(SAMPLE))
				.bounds(x, bottomY, widths[1], BUTTON_HEIGHT)
				.build()
		);
		x += widths[1] + 6;

		this.addRenderableWidget(
			Button.builder(Component.literal("Reset position"), button -> {
					config.resetPosition();
					config.save();
				})
				.bounds(x, bottomY, widths[2], BUTTON_HEIGHT)
				.build()
		);
		x += widths[2] + 6;

		this.addRenderableWidget(
			Button.builder(Component.literal("Done"), button -> this.onClose()).bounds(x, bottomY, widths[3], BUTTON_HEIGHT).build()
		);
	}

	private void addStepper(final int block, final Runnable minus, final Runnable plus) {
		CalloutConfig config = CalloutConfig.get();
		int left = this.blockX[block];

		this.addRenderableWidget(
			Button.builder(Component.literal("-"), button -> {
					minus.run();
					config.save();
				})
				.bounds(left, this.controlsY, STEPPER_WIDTH, BUTTON_HEIGHT)
				.build()
		);

		this.addRenderableWidget(
			Button.builder(Component.literal("+"), button -> {
					plus.run();
					config.save();
				})
				.bounds(left + BLOCK_WIDTH - STEPPER_WIDTH, this.controlsY, STEPPER_WIDTH, BUTTON_HEIGHT)
				.build()
		);
	}

	// --- rendering -------------------------------------------------------------------------------

	/** Live callouts if there are any, otherwise a stand-in so there is always something to drag. */
	private List<Active> preview() {
		List<Active> entries = CalloutTracker.active();

		if (!entries.isEmpty()) {
			return entries;
		}

		long now = Util.getMillis();
		return List.of(new Active(SAMPLE, now, now + CalloutConfig.get().durationMillis()));
	}

	private Rect box() {
		CalloutConfig config = CalloutConfig.get();
		List<Active> entries = this.preview();
		int width = Math.round(CalloutHud.boxWidth(this.font, entries) * config.scale());
		int height = Math.round(CalloutHud.boxHeight(entries.size()) * config.scale());

		return new Rect(CalloutHud.left(config, width, this.width), CalloutHud.top(config, height, this.height), width, height);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);

		CalloutConfig config = CalloutConfig.get();

		graphics.centeredText(this.font, this.title, this.width / 2, 14, TITLE_COLOR);
		graphics.centeredText(
			this.font,
			Component.literal("Drag the callout to move it. Arrow keys nudge, shift for larger steps.").withStyle(ChatFormatting.GRAY),
			this.width / 2,
			28,
			HINT_COLOR
		);

		this.extractControlLabels(graphics, config);

		Rect box = this.box();

		// A centre guide while dragging, so lining the HUD up with the crosshair is easy.
		if (this.dragging) {
			graphics.fill(this.width / 2, 0, this.width / 2 + 1, this.height, GUIDE_COLOR);
		}

		CalloutHud.render(graphics, this.font, this.preview(), config, this.width, this.height, Util.getMillis());
		graphics.outline(box.x() - 1, box.y() - 1, box.width() + 2, box.height() + 2, this.dragging ? 0xFFFFD24A : 0x80FFFFFF);
	}

	private void extractControlLabels(final GuiGraphicsExtractor graphics, final CalloutConfig config) {
		String[] titles = {"Scale", "Duration", "Max shown"};
		String[] values = {
			String.format("%.2fx", config.scale()),
			config.durationMillis() / 1000L + "s",
			String.valueOf(config.maxVisible())
		};

		for (int i = 0; i < titles.length; i++) {
			int centre = this.blockX[i] + BLOCK_WIDTH / 2;
			graphics.centeredText(this.font, Component.literal(titles[i]), centre, this.controlsY - 12, HINT_COLOR);
			graphics.centeredText(this.font, Component.literal(values[i]), centre, this.controlsY + 6, VALUE_COLOR);
		}
	}

	@Override
	public boolean isInGameUi() {
		// Dim the world rather than covering it, so the HUD can be lined up against a real scene.
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		// Keep the world ticking so real callouts can be positioned as they come in.
		return false;
	}

	// --- input -----------------------------------------------------------------------------------

	/** Moves the box so its top-left corner sits at the given screen position, then stores that. */
	private void moveTo(final double left, final double top, final boolean snap) {
		Rect box = this.box();
		int maxX = Math.max(0, this.width - box.width());
		int maxY = Math.max(0, this.height - box.height());
		int x = Math.clamp(Math.round(left), 0, maxX);
		int y = Math.clamp(Math.round(top), 0, maxY);

		if (snap && Math.abs(x + box.width() / 2 - this.width / 2) <= SNAP_PIXELS) {
			x = Math.clamp((this.width - box.width()) / 2, 0, maxX);
		}

		CalloutConfig.get().setPosition((x + box.width() / 2.0F) / this.width, (float) y / this.height);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		Rect box = this.box();

		if (event.button() == 0 && box.contains(event.x(), event.y())) {
			this.dragging = true;
			this.grabX = (int) Math.round(event.x()) - box.x();
			this.grabY = (int) Math.round(event.y()) - box.y();
			return true;
		}

		return false;
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dragX, final double dragY) {
		if (this.dragging) {
			this.moveTo(event.x() - this.grabX, event.y() - this.grabY, !event.hasShiftDown());
			return true;
		}

		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.dragging && event.button() == 0) {
			this.dragging = false;
			CalloutConfig.get().save();
			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (super.keyPressed(event)) {
			return true;
		}

		int step = event.hasShiftDown() ? 10 : 1;
		int dx = event.isLeft() ? -step : event.isRight() ? step : 0;
		int dy = event.isUp() ? -step : event.isDown() ? step : 0;

		if (dx == 0 && dy == 0) {
			return false;
		}

		Rect box = this.box();
		this.moveTo(box.x() + dx, box.y() + dy, false);
		CalloutConfig.get().save();
		return true;
	}

	@Override
	public void onClose() {
		CalloutConfig.get().save();
		super.onClose();
	}
}
