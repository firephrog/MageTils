package magetils.client.mixin;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * Opens up the running cooldowns so the clock overlay can work out the seconds left; the public API
 * only hands out the fraction remaining.
 *
 * <p>The values are {@code ItemCooldowns.CooldownInstance}, which is private - read them through
 * {@link CooldownInstanceAccessor}.
 */
@Mixin(ItemCooldowns.class)
public interface ItemCooldownsAccessor {
	@Accessor("cooldowns")
	Map<Identifier, ?> magetils$cooldowns();

	@Accessor("tickCount")
	int magetils$tickCount();
}
