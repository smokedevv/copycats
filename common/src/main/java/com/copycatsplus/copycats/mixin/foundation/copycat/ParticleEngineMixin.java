package com.copycatsplus.copycats.mixin.foundation.copycat;

import com.copycatsplus.copycats.foundation.copycat.ICopycatBlock;
import com.simibubi.create.AllBlocks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The mining hit particles are built from the state of the block that is being hit - {@code
 * ParticleEngine#crack} reads that state from the level itself - so a copycat block would show
 * the missing texture sprite. The particle is built from the material of the copycat instead.
 */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
    @Redirect(
            method = "crack",
            at = @At(value = "NEW", target = "net/minecraft/client/particle/TerrainParticle")
    )
    private TerrainParticle copycats$materialHitParticle(ClientLevel level, double x, double y, double z,
                                                        double dx, double dy, double dz,
                                                        BlockState state, BlockPos pos) {
        return new TerrainParticle(level, x, y, z, dx, dy, dz, copycats$material(level, pos, state), pos);
    }

    private static BlockState copycats$material(ClientLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ICopycatBlock)) {
            return state;
        }
        BlockState material = ICopycatBlock.getMaterial(level, pos);
        if (material.isAir()) {
            // the block entity is already gone - fall back to the placeholder material
            material = AllBlocks.COPYCAT_BASE.getDefaultState();
        }
        return material;
    }
}
