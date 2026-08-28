package magetils.client.slots;

/**
 * An independent slot-swapping section.
 *
 * <p>Each section owns its own hotbar selection, its own groups and its own hotkey, so weapons and
 * dashes can be cycled without ever disturbing each other.
 */
public enum SlotSection {
	WEAPONS("weapons", "Weapons"),
	DASHES("dashes", "Dashes");

	private final String id;
	private final String label;

	SlotSection(final String id, final String label) {
		this.id = id;
		this.label = label;
	}

	/** Stable key used in the config file; never change it or saved setups are lost. */
	public String id() {
		return this.id;
	}

	public String label() {
		return this.label;
	}
}
