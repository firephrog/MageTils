package magetils.client.cooldowns;

/**
 * A cooldown that is currently running on an item.
 *
 * @param progress    how much of the cooldown is left, from 1 down to 0, the same way
 *                    {@code ItemCooldowns.getCooldownPercent} counts it
 * @param secondsLeft how long until the item is ready again
 */
public record ActiveCooldown(float progress, float secondsLeft) {
}
