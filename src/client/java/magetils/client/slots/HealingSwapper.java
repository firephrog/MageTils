package magetils.client.slots;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * Toggles healing powder into and out of the hand.
 *
 * <p>The first press swaps whatever is in the selected hotbar slot with the first inventory item
 * whose name contains {@link #ITEM_NAME}; the second press puts both back where they were. Like
 * {@link LoadoutSwapper} it only sends {@link ContainerInput#SWAP} clicks, so the server validates
 * every move and nothing has to be installed server side.
 */
public final class HealingSwapper {
	/** Items whose display name contains this (ignoring case) count as healing powder. */
	public static final String ITEM_NAME = "Healing Powder";

	private static final String NEEDLE = ITEM_NAME.toLowerCase(Locale.ROOT);

	/** Hotbar menu slot the powder was swapped into, or -1 when nothing is swapped out. */
	private static int heldSlot = -1;
	/** Inventory menu slot the powder came from; it holds the displaced item while swapped. */
	private static int sourceSlot = -1;

	private HealingSwapper() {
	}

	public static boolean isSwappedIn() {
		return heldSlot >= 0;
	}

	/** Forgets the pending swap; call whenever the player leaves the world. */
	public static void reset() {
		heldSlot = -1;
		sourceSlot = -1;
	}

	/** Swaps the powder into the hand, or back out again if it is already there. */
	public static void toggle(final Minecraft client) {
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

		AbstractContainerMenu menu = player.inventoryMenu;

		if (heldSlot >= 0) {
			// Only undo the swap if the powder is still sitting where we left it; if it has been used
			// up or moved by hand, fall through and treat this press as a fresh one.
			if (isPowder(menu.getSlot(heldSlot).getItem())) {
				swap(client, player, sourceSlot, heldSlot);
				reset();
				player.sendOverlayMessage(Component.literal("Healing: stowed").withStyle(ChatFormatting.GRAY));
				return;
			}

			reset();
		}

		int held = SlotGroups.HOTBAR_START + player.getInventory().getSelectedSlot();

		if (isPowder(menu.getSlot(held).getItem())) {
			warn(player, "Already holding " + ITEM_NAME);
			return;
		}

		int source = find(menu, held);

		if (source < 0) {
			warn(player, "No " + ITEM_NAME + " in your inventory");
			return;
		}

		swap(client, player, source, held);
		heldSlot = held;
		sourceSlot = source;
		player.sendOverlayMessage(Component.literal("Healing: in hand").withStyle(ChatFormatting.GREEN));
	}

	/** First powder anywhere in the inventory or hotbar, skipping the slot we would swap it into. */
	private static int find(final AbstractContainerMenu menu, final int skip) {
		for (int menuSlot = SlotGroups.INV_START; menuSlot < SlotGroups.HOTBAR_END; menuSlot++) {
			if (menuSlot != skip && isPowder(menu.getSlot(menuSlot).getItem())) {
				return menuSlot;
			}
		}

		return -1;
	}

	/** Whether a stack counts as healing powder; used by the config screen to highlight them. */
	public static boolean isPowder(final ItemStack stack) {
		return !stack.isEmpty() && stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(NEEDLE);
	}

	private static void swap(final Minecraft client, final LocalPlayer player, final int menuSlot, final int hotbarMenuSlot) {
		client.gameMode.handleContainerInput(
			player.inventoryMenu.containerId, menuSlot, hotbarMenuSlot - SlotGroups.HOTBAR_START, ContainerInput.SWAP, player
		);
	}

	private static void warn(final LocalPlayer player, final String text) {
		player.sendOverlayMessage(Component.literal(text).withStyle(ChatFormatting.RED));
	}
}
