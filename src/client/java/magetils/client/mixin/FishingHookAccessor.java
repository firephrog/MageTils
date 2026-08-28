package magetils.client.mixin;

import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the bobber's bite flag, which has no getter of its own.
 *
 * <p>The field is set from {@code FishingHook.onSyncedDataUpdated} off the {@code DATA_BITING}
 * tracked value, so it is filled in on the client from the server's sync rather than only existing
 * server-side - which is what makes the bite readable at all on a remote server.
 */
@Mixin(FishingHook.class)
public interface FishingHookAccessor {
	@Accessor("biting")
	boolean magetils$biting();
}
