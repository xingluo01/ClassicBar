package tfar.classicbar.impl.overlays.mod;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Adapter for <b>Thirst Was Taken 2</b> (mod id {@code thirstwastaken2}, package root
 * {@code com.thirstwastaken2.api}).
 * <p>
 * Unlike Thirst Was Taken and Thirst Was Reclaimed it does not reuse the {@code thirst} mod id.
 * All reads go through its public {@code ThirstApi}: {@code isEnabled} mirrors the native HUD's
 * visibility guard, {@code thirst}/{@code quenched} provide the bar values, and
 * {@code thirstValues} returns the {@code {thirst, quenched}} pair used for the held-drink preview.
 */
final class ThirstTaken2Source implements ThirstSource {

    static final String ID = "thirst_was_taken_2";

    private static final String API_CLASS = "com.thirstwastaken2.api.ThirstApi";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean isPresent() {
        return ThirstSource.isClassPresent(API_CLASS);
    }

    @Override
    public ThirstData read(Player player) {
        if (player == null) {
            return null;
        }
        try {
            if (!com.thirstwastaken2.api.ThirstApi.isEnabled(player)) {
                return null;
            }
            return new ThirstData(
                    com.thirstwastaken2.api.ThirstApi.thirst(player),
                    com.thirstwastaken2.api.ThirstApi.quenched(player),
                    0);
        } catch (Throwable t) {
            ThirstSources.noteReadFailure(ID, t);
            return null;
        }
    }

    @Override
    public ThirstData previewDrink(ItemStack stack) {
        try {
            int[] values = com.thirstwastaken2.api.ThirstApi.thirstValues(stack);
            if (values == null || values.length < 2) {
                return null;
            }
            return new ThirstData(values[0], values[1], 0);
        } catch (Throwable t) {
            ThirstSources.noteReadFailure(ID, t);
            return null;
        }
    }
}
