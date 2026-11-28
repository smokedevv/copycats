package com.copycatsplus.copycats.mixin.foundation.copycat;

import com.copycatsplus.copycats.foundation.copycat.ICopycatBlock;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NeoForge resolves the sprite of a terrain particle a second time, from the state the particle was
 * built with, which would undo the material sprite of the copycat hit particles. Vanilla does not
 * have that second resolution, hence the injection is optional.
 */
@Mixin(TerrainParticle.class)
public class TerrainParticleMixin {
    @Inject(
            method = "updateSprite",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void copycats$keepMaterialSprite(BlockState state, BlockPos pos, CallbackInfoReturnable<TerrainParticle> cir) {
        if (state.getBlock() instanceof ICopycatBlock) {
            // the sprite was already resolved from the material of the copycat
            cir.setReturnValue((TerrainParticle) (Object) this);
        }
    }
}
