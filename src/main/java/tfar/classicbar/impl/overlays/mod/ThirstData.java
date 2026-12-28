package tfar.classicbar.impl.overlays.mod;

/**
 * Player thirst state normalized across the supported thirst mods.
 * <p>
 * Boundary contract: the adapter classes in this package translate upstream mod types into this
 * record, so the overlay, config and rendering code never handles a third-party type directly.
 *
 * @param thirst     current thirst level, on the same 0..{@code MAX_STAT} scale as hunger
 * @param hydration quenched/hydration value drawn as the sub-bar of the thirst bar
 * @param exhaustion progress towards losing one thirst point; cached for a future overlay
 */
public record ThirstData(int thirst, int hydration, float exhaustion) {

    /** Neutral value used when no thirst system serves the player. */
    public static final ThirstData EMPTY = new ThirstData(0, 0, 0);
}
