package magetils.client.mixin;

import magetils.client.cooldowns.CooldownOverlay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Swaps the vanilla cooldown overlay - the white bar that wipes up the slot - for the clock face in
 * {@link CooldownOverlay}. Every slot that draws item decorations goes through here, so the hotbar,
 * the inventory and any other container all get the same treatment.
 */
@Mixin(GuiGraphicsExtractor.class)
public class GuiGraphicsExtractorMixin {
	@Inject(method = "itemCooldown", at = @At("HEAD"), cancellable = true)
	private void magetils$drawCooldownClock(final ItemStack itemStack, final int x, final int y, final CallbackInfo info) {
		info.cancel();
		CooldownOverlay.render((GuiGraphicsExtractor) (Object) this, itemStack, x, y);
	}
}
