package magetils.client.fishing;

import magetils.client.mixin.FishingHookAccessor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.projectile.FishingHook;

/**
 * Rings a bell the moment a fish takes the player's bobber, so the bite can be heard instead of
 * watched for.
 *
 * <p>Vanilla's only tell is the bobber being yanked under, alongside a splash played at a quarter
 * volume that is easy to lose in a fight or under music. The instant the bobber dips is the instant
 * the rod has to be pulled - the fish stays hooked for one to two seconds - so the ding is fired on
 * exactly that transition rather than on a timer of our own.
 *
 * <p>The bite is read off the hook's own tracked {@code biting} flag through
 * {@link FishingHookAccessor}. That flag is synced from the server, so this works on a real server
 * and not only in singleplayer, and it is the same value that drives the bobber's dip - the sound
 * cannot drift out of step with what is on screen.
 */
public final class FishingBiteAlert {
	/** How high the bell is pitched. Above the note block's natural pitch so it reads as a ding. */
	private static final float PITCH = 1.5F;
	private static final float VOLUME = 1.0F;

	/** Entity id of the bobber the state below belongs to, or 0 when no line is cast. */
	private static int hookId;
	/** Whether the tracked bobber was already biting last tick, so only the transition dings. */
	private static boolean wasBiting;

	private FishingBiteAlert() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(FishingBiteAlert::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
	}

	private static void tick(final Minecraft client) {
		LocalPlayer player = client.player;
		FishingHook hook = player == null ? null : player.fishing;

		if (hook == null || hook.isRemoved()) {
			clear();
			return;
		}

		// A recast is a different entity, so the previous bobber's state must not carry over. Left
		// as "not biting" rather than as whatever the new bobber reads, so logging back in mid-bite
		// still dings - the rod does need pulling in that case.
		if (hook.getId() != hookId) {
			hookId = hook.getId();
			wasBiting = false;
		}

		boolean biting = ((FishingHookAccessor) (Object) hook).magetils$biting();

		if (biting && !wasBiting) {
			play(client);
		}

		wasBiting = biting;
	}

	/** Plays the ding, as if a fish had just taken the bobber. */
	public static void play(final Minecraft client) {
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), PITCH, VOLUME));
	}

	private static void clear() {
		hookId = 0;
		wasBiting = false;
	}
}
