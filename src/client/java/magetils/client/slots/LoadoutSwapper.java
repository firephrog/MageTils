package magetils.client.slots;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;

import java.util.EnumMap;
import java.util.List;

/**
 * Swaps configured groups of inventory slots into the configured hotbar slots.
 *
 * <p>This is purely client side: each pair of slots is exchanged by sending the same container
 * click the vanilla screen sends when you hover a slot and press a hotbar number key
 * ({@link ContainerInput#SWAP}), so the server performs and validates every move and the mod works
 * in survival without anything installed server side.
 *
 * <p>Every {@link SlotSection} cycles on its own hotkey and remembers its own equipped group.
 */
public final class LoadoutSwapper {
	/** Index of the group currently sitting in the hotbar per section; absent means the base loadout. */
	private static final EnumMap<SlotSection, Integer> ACTIVE = new EnumMap<>(SlotSection.class);

	private LoadoutSwapper() {
	}

	public static int activeGroup(final SlotSection section) {
		return ACTIVE.getOrDefault(section, -1);
	}

	/** Forgets which groups are equipped; call whenever the configuration changes or the player leaves. */
	public static void reset() {
		ACTIVE.clear();
	}

	/**
	 * Puts the section's equipped group back where it came from and swaps the next one in, cycling
	 * base loadout -> group 1 -> group 2 -> ... -> base loadout.
	 */
	public static void cycle(final Minecraft client, final SlotSection section) {
		LocalPlayer player = client.player;

		if (player == null || client.gameMode == null) {
			return;
		}

		if (player.isSpectator()) {
			return;
		}

		if (player.containerMenu != player.inventoryMenu) {
			warn(player, "Close the open container first");
			return;
		}

		SlotGroups config = SlotGroups.get(section);

		if (config.loadoutSize() == 0) {
			warn(player, "No " + section.label() + " hotbar slots picked yet - run /magetils slots");
			return;
		}

		List<Integer> ready = config.completeGroups();

		if (ready.isEmpty()) {
			warn(player, "No " + section.label() + " group has " + config.loadoutSize() + " slots yet - run /magetils slots");
			return;
		}

		int active = activeGroup(section);

		// Take the equipped group back out first, so each group keeps hold of its own items.
		if (active >= 0 && active < config.groupCount() && config.isComplete(active)) {
			swap(client, player, config, active);
		}

		int position = ready.indexOf(active);
		int next;

		if (position < 0) {
			next = ready.get(0);
		} else if (position + 1 < ready.size()) {
			next = ready.get(position + 1);
		} else {
			next = -1;
		}

		if (next >= 0) {
			swap(client, player, config, next);
		}

		ACTIVE.put(section, next);
		player.sendOverlayMessage(
			next < 0
				? Component.literal(section.label() + ": base").withStyle(ChatFormatting.GRAY)
				: Component.literal(section.label() + ": group " + (next + 1)).withStyle(ChatFormatting.GREEN)
		);
	}

	private static void swap(final Minecraft client, final LocalPlayer player, final SlotGroups config, final int groupIndex) {
		List<Integer> slots = config.group(groupIndex);
		List<Integer> hotbar = config.hotbarSlots();

		for (int i = 0; i < slots.size(); i++) {
			int menuSlot = slots.get(i);
			int hotbarButton = hotbar.get(i) - SlotGroups.HOTBAR_START;
			client.gameMode.handleContainerInput(player.inventoryMenu.containerId, menuSlot, hotbarButton, ContainerInput.SWAP, player);
		}
	}

	private static void warn(final LocalPlayer player, final String text) {
		player.sendOverlayMessage(Component.literal(text).withStyle(ChatFormatting.RED));
	}
}
