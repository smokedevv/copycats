package com.copycatsplus.copycats.fabric.mixin.foundation.copycat;

import com.copycatsplus.copycats.foundation.copycat.ICopycatBlock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.extension.LightEngineLevelAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create's Fabric port only asks a block for its position-dependent light if the block's class file has that method. Copycats get
 * theirs from {@link CopycatBlockMixin} and its multi-state counterpart at runtime, which Create doesn't see.
 */
@Mixin(BlockLightEngine.class)
public abstract class BlockLightEngineMixin {
    @WrapOperation(method = "getEmission", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getLightEmission()I"))
    private int copycats$lightEmission(BlockState state, Operation<Integer> original, long packedPos, BlockState argState) {
        if (state.getBlock() instanceof ICopycatBlock) {
            BlockGetter level = ((LightEngineLevelAccess) this).create$level();
            if (level != null)
                return state.getLightEmission(level, BlockPos.of(packedPos));
        }
        return original.call(state);
    }
}
