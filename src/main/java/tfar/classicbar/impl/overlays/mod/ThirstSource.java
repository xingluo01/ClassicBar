package tfar.classicbar.impl.overlays.mod;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Adapter for one supported third-party thirst mod.
 * <p>
 * Every reference to an upstream mod type lives in an implementation of this interface. That keeps
 * the blast radius of an API change to a single file and makes sure a mod that is missing at runtime
 * can only fail inside its own adapter instead of taking the whole overlay class down with it.
 */
public interface ThirstSource {

    /** Stable id used in diagnostics. */
    String id();

    /**
     * Guarded availability probe.
     * <p>
     * Thirst Was Taken and Thirst Was Reclaimed share the {@code thirst} mod id, so detection cannot
     * rely on {@code ModList.isLoaded} and must look at the classes an adapter actually calls.
     *
     * @return whether the classes this adapter needs are loadable
     */
    boolean isPresent();

    /**
     * @return normalized thirst data, or {@code null} when this source cannot serve the player
     */
    ThirstData read(Player player);

    /**
     * Preview of the restoration a held item would grant.
     *
     * @return preview data, or {@code null} when the item restores nothing or the mod exposes no such API
     */
    default ThirstData previewDrink(ItemStack stack) {
        return null;
    }

    /**
     * Loads a class without initializing it.
     * <p>
     * Initialization is skipped on purpose: upstream classes build their static state from config
     * files, which is not safe to trigger during compatibility probing.
     *
     * @return whether the class is present and linkable
     */
    static boolean isClassPresent(String className) {
        try {
            Class.forName(className, false, ThirstSource.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException absent) {
            // Expected whenever the mod simply is not installed; not worth reporting.
            return false;
        } catch (Throwable broken) {
            // Present but unlinkable: wrong version or a missing transitive dependency.
            ThirstSources.noteProbeFailure(className, broken);
            return false;
        }
    }
}
