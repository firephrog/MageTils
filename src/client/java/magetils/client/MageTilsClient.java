package magetils.client;

import com.mojang.blaze3d.platform.InputConstants;
import magetils.MageTils;
import magetils.client.callouts.BossCallout;
import magetils.client.callouts.CalloutHud;
import magetils.client.callouts.CalloutTracker;
import magetils.client.fishing.FishingBiteAlert;
import magetils.client.gui.CalloutsScreen;
import magetils.client.gui.SlotsConfigScreen;
import magetils.client.plasmastrike.PlasmastrikeHud;
import magetils.client.plasmastrike.PlasmastrikeTracker;
import magetils.client.semiramis.SemiramisGauntlet;
import magetils.client.slots.HealingSwapper;
import magetils.client.slots.LoadoutSwapper;
import magetils.client.slots.SlotSection;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MageTilsClient implements ClientModInitializer {
	/** Cycles the configured weapon groups through the hotbar. Unbound until set in /magetils slots. */
	public static KeyMapping CYCLE_WEAPONS_KEY;
	/** Same as {@link #CYCLE_WEAPONS_KEY} but for the dash groups. */
	public static KeyMapping CYCLE_DASHES_KEY;
	/** Toggles healing powder into and out of the selected hotbar slot. */
	public static KeyMapping HEALING_KEY;

	/** The cycle hotkey belonging to a slot section. */
	public static KeyMapping keyFor(final SlotSection section) {
		return section == SlotSection.DASHES ? CYCLE_DASHES_KEY : CYCLE_WEAPONS_KEY;
	}

	@Override
	public void onInitializeClient() {
		// The translation key is the old one so existing bindings survive the rename to "weapons".
		CYCLE_WEAPONS_KEY = registerKey("key.magetils.cycle_loadout");
		CYCLE_DASHES_KEY = registerKey("key.magetils.cycle_dashes");
		HEALING_KEY = registerKey("key.magetils.healing");

		CalloutTracker.register();
		SemiramisGauntlet.register();
		PlasmastrikeTracker.register();
		FishingBiteAlert.register();

		// Above the rest of the HUD but below chat, and hidden along with the HUD when F1 is pressed.
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, MageTils.id("boss_callouts"), CalloutHud.INSTANCE);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, MageTils.id("plasmastrike"), PlasmastrikeHud.INSTANCE);

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(
				ClientCommands.literal("magetils")
					.executes(context -> help(context.getSource()))
					.then(
						ClientCommands.literal("callouts")
							.executes(context -> open(context.getSource(), new CalloutsScreen()))
							.then(ClientCommands.literal("test").executes(context -> testCallout(context.getSource())))
					)
					.then(ClientCommands.literal("slots").executes(context -> openSlots(context.getSource())))
					.then(
						ClientCommands.literal("plasmastrike")
							.then(ClientCommands.literal("test").executes(context -> testPlasmastrike(context.getSource())))
					)
					.then(
						ClientCommands.literal("gauntlet")
							.then(ClientCommands.literal("test").executes(context -> testGauntlet(context.getSource())))
					)
					.then(
						ClientCommands.literal("fish")
							.then(ClientCommands.literal("test").executes(context -> testFishDing(context.getSource())))
					)
			);

			// Kept from before the rename so muscle memory still works.
			dispatcher.register(ClientCommands.literal("slotsconfig").executes(context -> openSlots(context.getSource())));
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null) {
				LoadoutSwapper.reset();
				HealingSwapper.reset();
				return;
			}

			while (CYCLE_WEAPONS_KEY.consumeClick()) {
				LoadoutSwapper.cycle(client, SlotSection.WEAPONS);
			}

			while (CYCLE_DASHES_KEY.consumeClick()) {
				LoadoutSwapper.cycle(client, SlotSection.DASHES);
			}

			while (HEALING_KEY.consumeClick()) {
				HealingSwapper.toggle(client);
			}
		});
	}

	private static KeyMapping registerKey(final String translationKey) {
		return KeyMappingHelper.registerKeyMapping(
			new KeyMapping(translationKey, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), KeyMapping.Category.INVENTORY)
		);
	}

	private static int help(final FabricClientCommandSource source) {
		source.sendFeedback(Component.literal("MageTils").withStyle(ChatFormatting.GOLD));
		source.sendFeedback(Component.literal("/magetils callouts - move and configure the boss callout HUD").withStyle(ChatFormatting.GRAY));
		source.sendFeedback(Component.literal("/magetils callouts test - show a sample callout").withStyle(ChatFormatting.GRAY));
		source.sendFeedback(Component.literal("/magetils slots - configure the weapon, dash and healing swappers").withStyle(ChatFormatting.GRAY));
		source.sendFeedback(Component.literal("/magetils gauntlet test - start the Semiramis Gauntlet heal cooldown").withStyle(ChatFormatting.GRAY));
		source.sendFeedback(Component.literal("/magetils plasmastrike test - arm the Plasmastrike drift readout").withStyle(ChatFormatting.GRAY));
		source.sendFeedback(Component.literal("/magetils fish test - play the fishing bite ding").withStyle(ChatFormatting.GRAY));
		return 1;
	}

	private static int openSlots(final FabricClientCommandSource source) {
		return open(source, new SlotsConfigScreen(source.getPlayer()));
	}

	/** Screens have to be opened on the client thread, not from inside the command dispatch. */
	private static int open(final FabricClientCommandSource source, final Screen screen) {
		Minecraft client = source.getClient();
		client.execute(() -> client.setScreenAndShow(screen));
		return 1;
	}

	private static int testCallout(final FabricClientCommandSource source) {
		CalloutTracker.show(new BossCallout("Fallen Mineran", 100, "Fallen Judgement"));
		source.sendFeedback(Component.literal("Showing a sample callout.").withStyle(ChatFormatting.GRAY));
		return 1;
	}

	private static int testPlasmastrike(final FabricClientCommandSource source) {
		PlasmastrikeTracker.arm();
		source.sendFeedback(
			Component.literal("Plasmastrike armed; the readout appears in " + PlasmastrikeTracker.WINDUP_MILLIS / 1000.0F + "s.")
				.withStyle(ChatFormatting.GRAY)
		);
		return 1;
	}

	private static int testFishDing(final FabricClientCommandSource source) {
		FishingBiteAlert.play(source.getClient());
		source.sendFeedback(Component.literal("Played the fishing bite ding.").withStyle(ChatFormatting.GRAY));
		return 1;
	}

	private static int testGauntlet(final FabricClientCommandSource source) {
		SemiramisGauntlet.startHealCooldown();
		source.sendFeedback(
			Component.literal("Started the " + SemiramisGauntlet.HEAL_COOLDOWN_SECONDS + "s heal cooldown; hold the gauntlet to watch it.")
				.withStyle(ChatFormatting.GRAY)
		);
		return 1;
	}
}
