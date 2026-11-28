package com.copycatsplus.copycats.mixin.copycat.wall;

import com.copycatsplus.copycats.content.copycat.fence.CopycatFenceBlock;
import com.copycatsplus.copycats.content.copycat.wall.CopycatWallBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allow a copycat wall to attach to a copycat fence.
 * <p>
 * A vanilla wall only reaches other walls, iron bars and fence gates. The check itself lives in a
 * private method of the wall, which cannot be overridden by a subclass, so it is widened here. The
 * wall still decides on its own how the connection looks, only the set of accepted neighbours grows.
 */
@Mixin(WallBlock.class)
public class WallBlockMixin {

    @Inject(method = "connectsTo", at = @At("HEAD"), cancellable = true)
    private void copycats$connectToCopycatFence(BlockState state, boolean isSturdy, Direction direction,
                                               CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof CopycatWallBlock && state.getBlock() instanceof CopycatFenceBlock) {
            cir.setReturnValue(Boolean.TRUE);
        }
    }
}
