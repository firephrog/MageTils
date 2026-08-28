package magetils.client.callouts;

import org.jspecify.annotations.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One boss attack announcement, as the server shouts it in chat:
 *
 * <pre>
 * [BOSS] Fallen Mineran [Lvl 100] &#x203A;&#x203A; Fallen Judgement
 * [BOSS] Fallen Mineran [Lvl 100]: Fallen Judgement
 * </pre>
 *
 * @param boss   the boss's display name, e.g. "Fallen Mineran"
 * @param level  the level printed between the brackets
 * @param attack the attack name after the separator, e.g. "Fallen Judgement"
 */
public record BossCallout(String boss, int level, String attack) {
	/**
	 * Bosses separate the level from the attack with either arrows or a colon. The arrows the server
	 * uses are U+203A; U+00BB and a plain {@code >} are accepted too so a server tweaking its
	 * formatting does not silently switch the HUD off. Only the separator directly after the level
	 * bracket counts, so a colon inside the attack name itself is left alone, and the level is capped
	 * at nine digits so a silly number cannot overflow the parse.
	 */
	private static final Pattern PATTERN = Pattern.compile(
		"^\\[BOSS]\\s*(\\S.*?)\\s*\\[Lvl\\.?\\s*(\\d{1,9})]\\s*(?:[›»>]+|:)\\s*(\\S.*)$"
	);

	/** Legacy section-sign colour codes, in case the server sends them as literal text. */
	private static final Pattern FORMATTING_CODES = Pattern.compile("§.");

	/**
	 * Reads a callout out of a chat line.
	 *
	 * @param message the message as plain text, without styling
	 * @return the callout, or null if the line is not a boss callout
	 */
	public static @Nullable BossCallout parse(final String message) {
		String plain = FORMATTING_CODES.matcher(message).replaceAll("").trim();
		Matcher matcher = PATTERN.matcher(plain);

		if (!matcher.matches()) {
			return null;
		}

		return new BossCallout(matcher.group(1), Integer.parseInt(matcher.group(2)), matcher.group(3).trim());
	}
}
