package tfar.classicbar.impl.overlays.mod;

import net.minecraft.world.entity.player.Player;

/**
 * Adapter for <b>Tough As Nails</b> (mod id {@code toughasnails}).
 * <p>
 * Kept as a compile-only adapter: it only ever runs when the player actually has the mod installed,
 * and it offers no drink preview API, so the held-drink overlay stays limited to the thirst mods.
 */
final class ToughAsNailsSource implements ThirstSource {

    static final String ID = "tough_as_nails";

    private static final String HELPER_CLASS = "toughasnails.api.thirst.ThirstHelper";
    private static final String THIRST_CLASS = "toughasnails.api.thirst.IThirst";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean isPresent() {
        return ThirstSource.isClassPresent(HELPER_CLASS) && ThirstSource.isClassPresent(THIRST_CLASS);
    }

    @Override
    public ThirstData read(Player player) {
        try {
            toughasnails.api.thirst.IThirst thirst = toughasnails.api.thirst.ThirstHelper.getThirst(player);
            if (thirst == null) {
                return null;
            }
            return new ThirstData(thirst.getThirst(), (int) thirst.getHydration(), thirst.getExhaustion());
        } catch (Throwable t) {
            ThirstSources.noteReadFailure(ID, t);
            return null;
        }
    }
}
