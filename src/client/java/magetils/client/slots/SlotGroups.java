package magetils.client.slots;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import magetils.MageTils;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;

/**
 * Client-side configuration for one {@link SlotSection} of the loadout swapper.
 *
 * <p>Every slot number stored here is an index into {@link net.minecraft.world.inventory.InventoryMenu}:
 * 9..35 are the three main inventory rows and 36..44 are the hotbar. For the main inventory those
 * indices happen to match the {@code Inventory} indices as well; hotbar buttons are derived by
 * subtracting {@link #HOTBAR_START}.
 *
 * <p>All sections live in a single file, so {@link #save()} always writes every one of them.
 */
public final class SlotGroups {
	/** First main-inventory menu slot (inclusive). */
	public static final int INV_START = 9;
	/** Last main-inventory menu slot (exclusive). */
	public static final int INV_END = 36;
	/** First hotbar menu slot (inclusive). */
	public static final int HOTBAR_START = 36;
	/** Last hotbar menu slot (exclusive). */
	public static final int HOTBAR_END = 45;
	/** How many groups the side panel has room for. */
	public static final int MAX_GROUPS = 5;

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(MageTils.MOD_ID).resolve("slots.json");
	/** Where this config lived before the mod was renamed to MageTils; still read if {@link #FILE} is absent. */
	private static final Path LEGACY_FILE = FabricLoader.getInstance().getConfigDir().resolve("slotsconfig.json");

	private static EnumMap<SlotSection, SlotGroups> sections;

	private final SlotSection section;
	/** Hotbar menu slots, in the order they were picked. */
	private final List<Integer> hotbar = new ArrayList<>();
	/** Each group is a list of main-inventory menu slots, in the order they were picked. */
	private final List<List<Integer>> groups = new ArrayList<>();

	private SlotGroups(final SlotSection section) {
		this.section = section;
	}

	public static SlotGroups get(final SlotSection section) {
		if (sections == null) {
			sections = load();
		}

		return sections.get(section);
	}

	public SlotSection section() {
		return this.section;
	}

	/** Number of slots a complete loadout holds, i.e. how many hotbar slots are picked. */
	public int loadoutSize() {
		return this.hotbar.size();
	}

	public List<Integer> hotbarSlots() {
		return Collections.unmodifiableList(this.hotbar);
	}

	public int groupCount() {
		return this.groups.size();
	}

	public List<Integer> group(final int index) {
		return Collections.unmodifiableList(this.groups.get(index));
	}

	/** A group can only be swapped in once it holds exactly as many slots as the hotbar selection. */
	public boolean isComplete(final int index) {
		return this.loadoutSize() > 0 && this.groups.get(index).size() == this.loadoutSize();
	}

	public List<Integer> completeGroups() {
		List<Integer> ready = new ArrayList<>();

		for (int i = 0; i < this.groups.size(); i++) {
			if (this.isComplete(i)) {
				ready.add(i);
			}
		}

		return ready;
	}

	public boolean isInHotbarSelection(final int menuSlot) {
		return this.hotbar.contains(menuSlot);
	}

	/** Index of the group holding the given slot, or -1. */
	public int groupOf(final int menuSlot) {
		for (int i = 0; i < this.groups.size(); i++) {
			if (this.groups.get(i).contains(menuSlot)) {
				return i;
			}
		}

		return -1;
	}

	/**
	 * Adds or removes a hotbar slot.
	 *
	 * @return an error to show the player, or null on success
	 */
	public String toggleHotbar(final int menuSlot) {
		if (menuSlot < HOTBAR_START || menuSlot >= HOTBAR_END) {
			return "Pick slots from the hotbar row";
		}

		if (!this.hotbar.remove((Integer)menuSlot)) {
			this.hotbar.add(menuSlot);
		}

		return null;
	}

	/**
	 * Adds or removes a slot in the given group. Groups are capped at the hotbar selection size so
	 * that every group stays the same size.
	 *
	 * @return an error to show the player, or null on success
	 */
	public String toggleGroupSlot(final int groupIndex, final int menuSlot) {
		if (menuSlot < INV_START || menuSlot >= INV_END) {
			return "Pick slots from the main inventory";
		}

		List<Integer> slots = this.groups.get(groupIndex);

		if (slots.remove((Integer)menuSlot)) {
			return null;
		}

		if (this.loadoutSize() == 0) {
			return "Select hotbar slots first";
		}

		if (slots.size() >= this.loadoutSize()) {
			return "Group is full (" + this.loadoutSize() + " slots)";
		}

		int owner = this.groupOf(menuSlot);

		if (owner != -1) {
			return "Already used by group " + (owner + 1);
		}

		// A slot claimed by another section would be dragged around by two hotkeys at once.
		for (SlotSection other : SlotSection.values()) {
			if (other != this.section && get(other).groupOf(menuSlot) != -1) {
				return "Already used by " + other.label();
			}
		}

		slots.add(menuSlot);
		return null;
	}

	public boolean addGroup() {
		if (this.groups.size() >= MAX_GROUPS) {
			return false;
		}

		this.groups.add(new ArrayList<>());
		return true;
	}

	public void removeGroup(final int index) {
		this.groups.remove(index);
	}

	/** Writes every section, since they all share one file. */
	public void save() {
		JsonObject sectionsJson = new JsonObject();

		for (SlotSection each : SlotSection.values()) {
			sectionsJson.add(each.id(), get(each).write());
		}

		JsonObject root = new JsonObject();
		root.add("sections", sectionsJson);

		try {
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, root.toString(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			MageTils.LOGGER.error("Could not write {}", FILE, e);
		}
	}

	private JsonObject write() {
		JsonArray hotbarJson = new JsonArray();
		this.hotbar.forEach(hotbarJson::add);

		JsonArray groupsJson = new JsonArray();

		for (List<Integer> slots : this.groups) {
			JsonArray slotsJson = new JsonArray();
			slots.forEach(slotsJson::add);
			groupsJson.add(slotsJson);
		}

		JsonObject json = new JsonObject();
		json.add("hotbarSlots", hotbarJson);
		json.add("groups", groupsJson);
		return json;
	}

	private void read(final JsonObject json) {
		for (JsonElement slot : json.getAsJsonArray("hotbarSlots")) {
			int menuSlot = slot.getAsInt();

			if (menuSlot >= HOTBAR_START && menuSlot < HOTBAR_END && !this.hotbar.contains(menuSlot)) {
				this.hotbar.add(menuSlot);
			}
		}

		for (JsonElement groupElement : json.getAsJsonArray("groups")) {
			if (this.groups.size() >= MAX_GROUPS) {
				break;
			}

			List<Integer> slots = new ArrayList<>();

			for (JsonElement slot : groupElement.getAsJsonArray()) {
				int menuSlot = slot.getAsInt();

				if (menuSlot >= INV_START && menuSlot < INV_END && !slots.contains(menuSlot) && this.groupOf(menuSlot) == -1) {
					slots.add(menuSlot);
				}
			}

			this.groups.add(slots);
		}
	}

	private static EnumMap<SlotSection, SlotGroups> empty() {
		EnumMap<SlotSection, SlotGroups> map = new EnumMap<>(SlotSection.class);

		for (SlotSection section : SlotSection.values()) {
			map.put(section, new SlotGroups(section));
		}

		return map;
	}

	private static EnumMap<SlotSection, SlotGroups> load() {
		EnumMap<SlotSection, SlotGroups> loaded = empty();
		Path source = Files.isRegularFile(FILE) ? FILE : LEGACY_FILE;

		if (!Files.isRegularFile(source)) {
			return loaded;
		}

		try {
			JsonObject root = JsonParser.parseString(Files.readString(source, StandardCharsets.UTF_8)).getAsJsonObject();

			if (root.has("sections")) {
				JsonObject sectionsJson = root.getAsJsonObject("sections");

				for (SlotSection section : SlotSection.values()) {
					if (sectionsJson.has(section.id())) {
						loaded.get(section).read(sectionsJson.getAsJsonObject(section.id()));
					}
				}
			} else {
				// Config from before sections existed: everything at the root was the weapon swapper.
				loaded.get(SlotSection.WEAPONS).read(root);
			}
		} catch (Exception e) {
			MageTils.LOGGER.error("Could not read {}, starting from an empty config", source, e);
			return empty();
		}

		return loaded;
	}
}
