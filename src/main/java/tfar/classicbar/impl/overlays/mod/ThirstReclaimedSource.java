package tfar.classicbar.impl.overlays.mod;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Adapter for <b>Thirst Was Reclaimed</b> (mod id {@code thirst}, package root {@code cn.mlus.thirst}).
 * <p>
 * The successor of Thirst Was Taken keeps the same mod id, the same {@code ThirstHelper} method names
 * and the same attachment key, but moved to a new package and registers its attachment through a
 * {@code DeferredRegister} supplier, hence the {@code .get()} when reading player data.
 */
final class ThirstReclaimedSource implements ThirstSource {

    static final String ID = "thirst_was_reclaimed";

    private static final String HELPER_CLASS = "cn.mlus.thirst.api.ThirstHelper";
    private static final String ATTACHMENT_CLASS = "cn.mlus.thirst.foundation.common.capability.ModAttachment";
    private static final String THIRST_CLASS = "cn.mlus.thirst.foundation.common.capability.IThirst";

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
            cn.mlus.thirst.foundation.common.capability.IThirst thirst =
                    (cn.mlus.thirst.foundation.common.capability.IThirst)
                            player.getData(cn.mlus.thirst.foundation.common.capability.ModAttachment.PLAYER_THIRST.get());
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
            if (!cn.mlus.thirst.api.ThirstHelper.itemRestoresThirst(stack)) {
                return null;
            }
            return new ThirstData(
                    cn.mlus.thirst.api.ThirstHelper.getThirst(stack),
                    cn.mlus.thirst.api.ThirstHelper.getQuenched(stack),
                    0);
        } catch (Throwable t) {
            ThirstSources.noteReadFailure(ID, t);
            return null;
        }
    }
}
