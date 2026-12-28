package tfar.classicbar.impl.overlays.mod;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Adapter for <b>Thirst Was Taken</b> (mod id {@code thirst}, package root {@code dev.ghen.thirst}).
 * <p>
 * Thirst Was Reclaimed reuses the same mod id under {@code cn.mlus.thirst}, so this adapter can only
 * be selected through its API classes, never through the mod id alone.
 */
final class ThirstTakenSource implements ThirstSource {

    static final String ID = "thirst_was_taken";

    private static final String HELPER_CLASS = "dev.ghen.thirst.api.ThirstHelper";
    private static final String ATTACHMENT_CLASS = "dev.ghen.thirst.foundation.common.capability.ModAttachment";
    private static final String THIRST_CLASS = "dev.ghen.thirst.foundation.common.capability.IThirst";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean isPresent() {
        return ThirstSource.isClassPresent(HELPER_CLASS)
                && ThirstSource.isClassPresent(ATTACHMENT_CLASS)
                && ThirstSource.isClassPresent(THIRST_CLASS);
    }

    @Override
    public ThirstData read(Player player) {
        try {
            dev.ghen.thirst.foundation.common.capability.IThirst thirst =
                    (dev.ghen.thirst.foundation.common.capability.IThirst)
                            player.getData(dev.ghen.thirst.foundation.common.capability.ModAttachment.PLAYER_THIRST);
            if (thirst == null) {
                return null;
            }
            return new ThirstData(thirst.getThirst(), thirst.getQuenched(), thirst.getExhaustion());
        } catch (Throwable t) {
            ThirstSources.noteReadFailure(ID, t);
            return null;
        }
    }

    @Override
    public ThirstData previewDrink(ItemStack stack) {
        try {
            if (!dev.ghen.thirst.api.ThirstHelper.itemRestoresThirst(stack)) {
                return null;
            }
            return new ThirstData(
                    dev.ghen.thirst.api.ThirstHelper.getThirst(stack),
                    dev.ghen.thirst.api.ThirstHelper.getQuenched(stack),
                    0);
        } catch (Throwable t) {
            ThirstSources.noteReadFailure(ID, t);
            return null;
        }
    }
}
