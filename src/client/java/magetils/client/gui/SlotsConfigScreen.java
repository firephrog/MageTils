package magetils.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import magetils.client.MageTilsClient;
import magetils.client.slots.HealingSwapper;
import magetils.client.slots.LoadoutSwapper;
import magetils.client.slots.SlotGroups;
import magetils.client.slots.SlotSection;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The player inventory with a swapper configuration panel bolted onto its right hand side.
 *
 * <p>The panel has one tab per swapper: Weapons and Dashes both pick hotbar slots and groups of
 * inventory slots, while Healing only needs a hotkey because it finds its item by name.
 *
 * <p>While nothing is being edited the inventory behaves exactly like the vanilla one. Pressing
 * "Select" or "Edit" switches slot clicks over to picking slots instead of moving items.
 */
public class SlotsConfigScreen extends AbstractContainerScreen<InventoryMenu> {
	private static final Component CRAFTING_LABEL = Component.translatable("container.crafting");

	private static final int PANEL_WIDTH = 158;
	private static final int PANEL_HEIGHT = 236;
	private static final int PANEL_GAP = 6;
	private static final int ROW_HEIGHT = 18;
	private static final int TABS_TOP = 17;
	private static final int TAB_WIDTH = 47;
	private static final int TAB_STEP = 49;
	private static final int ROWS_TOP = 86;

	private static final int PANEL_BACKGROUND = 0xE0100C14;
	private static final int PANEL_BORDER = 0xFF6B6B78;
	private static final int RULE_COLOR = 0x40FFFFFF;
	private static final int LABEL_COLOR = 0xFFE0E0E0;
	private static final int MUTED_COLOR = 0xFF9A9AA5;
	private static final int HOTBAR_COLOR = 0xFFD24A;
	private static final int HEALING_COLOR = 0xFF66AA;
	private static final int[] GROUP_COLORS = {0x55FF55, 0x55AAFF, 0xFF8855, 0xFF66DD, 0xFFFF55};

	private static final int HINT_MILLIS = 2500;

	/** One panel tab per swapper; healing has no slot configuration, hence the null section. */
	private enum Tab {
		WEAPONS(SlotSection.WEAPONS),
		DASHES(SlotSection.DASHES),
		HEALING(null);

		final @Nullable SlotSection section;

		Tab(final @Nullable SlotSection section) {
			this.section = section;
		}

		String label() {
			return this.section == null ? "Healing" : this.section.label();
		}
	}

	private int panelLeft;
	private int panelTop;

	private Tab tab = Tab.WEAPONS;
	/** Index of the group whose slots are being picked, or -1. */
	private int editingGroup = -1;
	private boolean editingHotbar;
	private boolean awaitingHotkey;

	private String hint = "";
	private long hintUntil;

	public SlotsConfigScreen(final Player player) {
		super(player.inventoryMenu, player.getInventory(), Component.literal("MageTils Swappers"));
	}

	@Override
	protected void init() {
		super.init();
		// Centre the inventory and the side panel together rather than the inventory on its own.
		this.leftPos = (this.width - (this.imageWidth + PANEL_GAP + PANEL_WIDTH)) / 2;
		this.panelLeft = this.leftPos + this.imageWidth + PANEL_GAP;
		this.panelTop = (this.height - PANEL_HEIGHT) / 2;
		this.buildPanel();
	}

	/** The configuration the current tab edits, or null on the healing tab. */
	private @Nullable SlotGroups config() {
		return this.tab.section == null ? null : SlotGroups.get(this.tab.section);
	}

	private void buildPanel() {
		int px = this.panelLeft;
		int py = this.panelTop;

		for (int i = 0; i < Tab.values().length; i++) {
			final Tab target = Tab.values()[i];

			Button button = Button.builder(Component.literal(target.label()), ignored -> {
					this.tab = target;
					this.editingGroup = -1;
					this.editingHotbar = false;
					this.awaitingHotkey = false;
					this.rebuildWidgets();
				})
				.bounds(px + 6 + i * TAB_STEP, py + TABS_TOP, TAB_WIDTH, 14)
				.build();
			// The tab you are already on reads as pressed in rather than clickable.
			button.active = this.tab != target;
			this.addRenderableWidget(button);
		}

		SlotGroups config = this.config();

		if (config != null) {
			this.buildSectionPanel(config, px, py);
		}

		this.addRenderableWidget(
			Button.builder(this.hotkeyLabel(), button -> {
					this.awaitingHotkey = true;
					this.rebuildWidgets();
				})
				.bounds(px + 6, py + PANEL_HEIGHT - 20, PANEL_WIDTH - 12, 14)
				.build()
		);
	}

	private void buildSectionPanel(final SlotGroups config, final int px, final int py) {
		this.addRenderableWidget(
			Button.builder(Component.literal(this.editingHotbar ? "Done" : "Select"), button -> {
					this.editingHotbar = !this.editingHotbar;
					this.editingGroup = -1;
					this.rebuildWidgets();
				})
				.bounds(px + PANEL_WIDTH - 52, py + 38, 46, 14)
				.build()
		);

		for (int i = 0; i < config.groupCount(); i++) {
			final int index = i;
			int rowY = py + ROWS_TOP + i * ROW_HEIGHT;

			this.addRenderableWidget(
				Button.builder(Component.literal(this.editingGroup == index ? "Done" : "Edit"), button -> {
						this.editingGroup = this.editingGroup == index ? -1 : index;
						this.editingHotbar = false;
						this.rebuildWidgets();
					})
					.bounds(px + PANEL_WIDTH - 52, rowY, 32, 14)
					.build()
			);

			this.addRenderableWidget(
				Button.builder(Component.literal("x"), button -> {
						config.removeGroup(index);
						this.editingGroup = -1;
						this.configChanged();
						this.rebuildWidgets();
					})
					.bounds(px + PANEL_WIDTH - 18, rowY, 12, 14)
					.build()
			);
		}

		Button addGroup = Button.builder(Component.literal("+ Add group"), button -> {
				if (config.addGroup()) {
					this.editingGroup = config.groupCount() - 1;
					this.editingHotbar = false;
					this.configChanged();
					this.rebuildWidgets();
				}
			})
			.bounds(px + 6, py + ROWS_TOP + SlotGroups.MAX_GROUPS * ROW_HEIGHT + 6, PANEL_WIDTH - 12, 14)
			.build();
		addGroup.active = config.groupCount() < SlotGroups.MAX_GROUPS;
		this.addRenderableWidget(addGroup);
	}

	private KeyMapping currentKey() {
		return this.tab.section == null ? MageTilsClient.HEALING_KEY : MageTilsClient.keyFor(this.tab.section);
	}

	private Component hotkeyLabel() {
		if (this.awaitingHotkey) {
			return Component.literal("> Press a key <").withStyle(ChatFormatting.YELLOW);
		}

		return Component.literal("Hotkey: ").append(this.currentKey().getTranslatedKeyMessage());
	}

	private boolean isEditing() {
		return this.editingHotbar || this.editingGroup >= 0;
	}

	private void configChanged() {
		SlotGroups config = this.config();

		if (config != null) {
			config.save();
		}

		LoadoutSwapper.reset();
	}

	private void setHint(final String text) {
		this.hint = text;
		this.hintUntil = Util.getMillis() + HINT_MILLIS;
	}

	// --- rendering -------------------------------------------------------------------------------

	@Override
	protected void extractLabels(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		graphics.text(this.font, CRAFTING_LABEL, 97, 6, -12566464, false);
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float delta) {
		super.extractBackground(graphics, mouseX, mouseY, delta);
		graphics.blit(
			RenderPipelines.GUI_TEXTURED, INVENTORY_LOCATION, this.leftPos, this.topPos, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256
		);
		InventoryScreen.extractEntityInInventoryFollowsMouse(
			graphics, this.leftPos + 26, this.topPos + 8, this.leftPos + 75, this.topPos + 78, 30, 0.0625F, mouseX, mouseY, this.minecraft.player
		);
		this.extractPanel(graphics);
	}

	private void extractPanel(final GuiGraphicsExtractor graphics) {
		int px = this.panelLeft;
		int py = this.panelTop;

		graphics.fill(px, py, px + PANEL_WIDTH, py + PANEL_HEIGHT, PANEL_BACKGROUND);
		graphics.outline(px, py, PANEL_WIDTH, PANEL_HEIGHT, PANEL_BORDER);
		graphics.centeredText(this.font, Component.literal("MageTils Swappers"), px + PANEL_WIDTH / 2, py + 5, 0xFFFFFFFF);

		SlotGroups config = this.config();

		if (config == null) {
			this.extractHealingPanel(graphics, px, py);
		} else {
			this.extractSectionPanel(graphics, config, px, py);
		}

		graphics.fill(px + 6, py + PANEL_HEIGHT - 36, px + PANEL_WIDTH - 6, py + PANEL_HEIGHT - 35, RULE_COLOR);
		graphics.text(this.font, this.statusLine(), px + 6, py + PANEL_HEIGHT - 31, MUTED_COLOR, false);
	}

	private void extractSectionPanel(final GuiGraphicsExtractor graphics, final SlotGroups config, final int px, final int py) {
		int size = config.loadoutSize();
		graphics.text(this.font, Component.literal("Hotbar slots: " + size), px + 6, py + 55, LABEL_COLOR, false);

		graphics.fill(px + 6, py + 68, px + PANEL_WIDTH - 6, py + 69, RULE_COLOR);
		graphics.text(this.font, Component.literal("Groups"), px + 6, py + 74, LABEL_COLOR, false);

		for (int i = 0; i < config.groupCount(); i++) {
			int rowY = py + ROWS_TOP + i * ROW_HEIGHT;
			graphics.fill(px + 6, rowY + 2, px + 12, rowY + 12, 0xFF000000 | GROUP_COLORS[i % GROUP_COLORS.length]);
			graphics.text(this.font, Component.literal("Group " + (i + 1)), px + 16, rowY + 3, LABEL_COLOR, false);

			String count = config.group(i).size() + "/" + size;
			graphics.text(this.font, count, px + 68, rowY + 3, config.isComplete(i) ? 0xFF55FF55 : 0xFFFF5555, false);
		}

		if (config.groupCount() == 0) {
			graphics.text(this.font, Component.literal("none yet"), px + 6, py + ROWS_TOP + 3, MUTED_COLOR, false);
		}
	}

	private void extractHealingPanel(final GuiGraphicsExtractor graphics, final int px, final int py) {
		String[] lines = {
			"Swaps your held item with",
			"the first inventory item",
			"named \"" + HealingSwapper.ITEM_NAME + "\".",
			"",
			"Press the hotkey again to",
			"put both items back.",
		};

		for (int i = 0; i < lines.length; i++) {
			graphics.text(this.font, Component.literal(lines[i]), px + 6, py + 42 + i * 11, LABEL_COLOR, false);
		}

		graphics.text(this.font, Component.literal("Matching items are outlined."), px + 6, py + 42 + (lines.length + 1) * 11, MUTED_COLOR, false);
	}

	private Component statusLine() {
		if (Util.getMillis() < this.hintUntil) {
			return Component.literal(this.hint).withStyle(ChatFormatting.RED);
		}

		if (this.isEditing()) {
			return Component.literal("Click slots to pick them").withStyle(ChatFormatting.YELLOW);
		}

		if (this.tab.section == null) {
			return Component.literal(HealingSwapper.isSwappedIn() ? "Powder: in hand" : "Powder: stowed");
		}

		int active = LoadoutSwapper.activeGroup(this.tab.section);
		return Component.literal(active < 0 ? "Equipped: base" : "Equipped: group " + (active + 1));
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);

		// Above the items so the pairing numbers stay readable.
		graphics.nextStratum();
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.leftPos, this.topPos);
		this.extractSlotMarks(graphics);
		graphics.pose().popMatrix();
	}

	private void extractSlotMarks(final GuiGraphicsExtractor graphics) {
		SlotGroups config = this.config();

		if (config == null) {
			this.extractHealingMarks(graphics);
			return;
		}

		List<Integer> hotbar = config.hotbarSlots();

		for (int i = 0; i < hotbar.size(); i++) {
			this.extractSlotMark(graphics, hotbar.get(i), HOTBAR_COLOR, i + 1, this.editingHotbar);
		}

		for (int group = 0; group < config.groupCount(); group++) {
			List<Integer> slots = config.group(group);
			int color = GROUP_COLORS[group % GROUP_COLORS.length];
			boolean editing = this.editingGroup == group;

			for (int i = 0; i < slots.size(); i++) {
				this.extractSlotMark(graphics, slots.get(i), color, i + 1, editing);
			}
		}
	}

	/** Shows which stacks the healing hotkey would reach for, so the name match can be eyeballed. */
	private void extractHealingMarks(final GuiGraphicsExtractor graphics) {
		for (int menuSlot = SlotGroups.INV_START; menuSlot < SlotGroups.HOTBAR_END; menuSlot++) {
			if (HealingSwapper.isPowder(this.menu.slots.get(menuSlot).getItem())) {
				this.extractSlotMark(graphics, menuSlot, HEALING_COLOR, 0, false);
			}
		}
	}

	private void extractSlotMark(final GuiGraphicsExtractor graphics, final int menuSlot, final int rgb, final int position, final boolean editing) {
		Slot slot = this.menu.slots.get(menuSlot);
		int x = slot.x;
		int y = slot.y;

		graphics.fill(x, y, x + 16, y + 16, (editing ? 0x66000000 : 0x33000000) | rgb);
		graphics.outline(x - 1, y - 1, 18, 18, (editing ? 0xFF000000 : 0x99000000) | rgb);

		if (editing) {
			graphics.text(this.font, String.valueOf(position), x + 1, y + 1, 0xFFFFFFFF, true);
		}
	}

	// --- input -----------------------------------------------------------------------------------

	private @Nullable Slot slotAt(final double mouseX, final double mouseY) {
		for (Slot slot : this.menu.slots) {
			if (slot.isActive() && this.isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
				return slot;
			}
		}

		return null;
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.isEditing()) {
			Slot slot = this.slotAt(event.x(), event.y());

			// Swallow every button over a slot so picking cannot move items around by accident.
			if (slot != null) {
				if (event.button() == 0) {
					this.toggleSlot(slot.index);
				}

				return true;
			}
		}

		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dragX, final double dragY) {
		if (this.isEditing() && this.slotAt(event.x(), event.y()) != null) {
			return true;
		}

		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.isEditing() && this.slotAt(event.x(), event.y()) != null) {
			return true;
		}

		return super.mouseReleased(event);
	}

	private void toggleSlot(final int menuSlot) {
		SlotGroups config = this.config();

		if (config == null) {
			return;
		}

		String error = this.editingHotbar ? config.toggleHotbar(menuSlot) : config.toggleGroupSlot(this.editingGroup, menuSlot);

		if (error != null) {
			this.setHint(error);
		} else {
			this.configChanged();
		}
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.awaitingHotkey) {
			KeyMapping mapping = this.currentKey();
			mapping.setKey(event.isEscape() ? InputConstants.UNKNOWN : InputConstants.getKey(event));
			KeyMapping.resetMapping();
			this.minecraft.options.save();
			this.awaitingHotkey = false;
			this.rebuildWidgets();
			return true;
		}

		if (this.isEditing()) {
			if (event.isEscape()) {
				this.editingGroup = -1;
				this.editingHotbar = false;
				this.rebuildWidgets();
				return true;
			}

			// Hide the hovered slot so number/drop/pick keys cannot move items while picking slots.
			Slot hovered = this.hoveredSlot;
			this.hoveredSlot = null;

			try {
				return super.keyPressed(event);
			} finally {
				this.hoveredSlot = hovered;
			}
		}

		return super.keyPressed(event);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return !this.awaitingHotkey && !this.isEditing();
	}
}
