package magetils.client.callouts;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import magetils.MageTils;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Client-side settings for the boss callout HUD, stored in {@code config/magetils/callouts.json}. */
public final class CalloutConfig {
	public static final float MIN_SCALE = 0.5F;
	public static final float MAX_SCALE = 3.0F;
	public static final float SCALE_STEP = 0.25F;

	public static final long MIN_DURATION = 1000L;
	public static final long MAX_DURATION = 30_000L;
	public static final long DURATION_STEP = 1000L;

	public static final int MIN_VISIBLE = 1;
	public static final int MAX_VISIBLE = 5;

	private static final float DEFAULT_X = 0.5F;
	private static final float DEFAULT_Y = 0.16F;

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(MageTils.MOD_ID).resolve("callouts.json");

	private static CalloutConfig instance;

	private boolean enabled = true;
	/** Horizontal position of the box's centre, as a fraction of the screen width. */
	private float x = DEFAULT_X;
	/** Vertical position of the box's top edge, as a fraction of the screen height. */
	private float y = DEFAULT_Y;
	private float scale = 1.0F;
	/** How long a callout stays on the HUD. */
	private long durationMillis = 6000L;
	/** How many bosses can be shown at once. */
	private int maxVisible = 3;

	private CalloutConfig() {
	}

	public static CalloutConfig get() {
		if (instance == null) {
			instance = load();
		}

		return instance;
	}

	public boolean enabled() {
		return this.enabled;
	}

	public void setEnabled(final boolean enabled) {
		this.enabled = enabled;
	}

	public float x() {
		return this.x;
	}

	public float y() {
		return this.y;
	}

	public void setPosition(final float x, final float y) {
		this.x = clamp(x, 0.0F, 1.0F);
		this.y = clamp(y, 0.0F, 1.0F);
	}

	public void resetPosition() {
		this.x = DEFAULT_X;
		this.y = DEFAULT_Y;
	}

	public float scale() {
		return this.scale;
	}

	public void setScale(final float scale) {
		this.scale = clamp(scale, MIN_SCALE, MAX_SCALE);
	}

	public long durationMillis() {
		return this.durationMillis;
	}

	public void setDurationMillis(final long durationMillis) {
		this.durationMillis = Math.clamp(durationMillis, MIN_DURATION, MAX_DURATION);
	}

	public int maxVisible() {
		return this.maxVisible;
	}

	public void setMaxVisible(final int maxVisible) {
		this.maxVisible = Math.clamp(maxVisible, MIN_VISIBLE, MAX_VISIBLE);
	}

	private static float clamp(final float value, final float min, final float max) {
		return Math.max(min, Math.min(max, value));
	}

	public void save() {
		JsonObject root = new JsonObject();
		root.addProperty("enabled", this.enabled);
		root.addProperty("x", this.x);
		root.addProperty("y", this.y);
		root.addProperty("scale", this.scale);
		root.addProperty("durationMillis", this.durationMillis);
		root.addProperty("maxVisible", this.maxVisible);

		try {
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, root.toString(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			MageTils.LOGGER.error("Could not write {}", FILE, e);
		}
	}

	private static CalloutConfig load() {
		CalloutConfig config = new CalloutConfig();

		if (!Files.isRegularFile(FILE)) {
			return config;
		}

		try {
			JsonObject root = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();

			if (root.has("enabled")) {
				config.enabled = root.get("enabled").getAsBoolean();
			}

			if (root.has("x") && root.has("y")) {
				config.setPosition(root.get("x").getAsFloat(), root.get("y").getAsFloat());
			}

			if (root.has("scale")) {
				config.setScale(root.get("scale").getAsFloat());
			}

			if (root.has("durationMillis")) {
				config.setDurationMillis(root.get("durationMillis").getAsLong());
			}

			if (root.has("maxVisible")) {
				config.setMaxVisible(root.get("maxVisible").getAsInt());
			}
		} catch (Exception e) {
			MageTils.LOGGER.error("Could not read {}, using the default callout settings", FILE, e);
			return new CalloutConfig();
		}

		return config;
	}
}
