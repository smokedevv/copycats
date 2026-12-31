package com.copycatsplus.copycats.neoforge.mixin.foundation.copycat;

import com.copycatsplus.copycats.content.copycat.button.CopycatButtonBlock;
import com.copycatsplus.copycats.content.copycat.door.CopycatDoorBlock;
import com.copycatsplus.copycats.content.copycat.fence.CopycatFenceBlock;
import com.copycatsplus.copycats.content.copycat.fence_gate.CopycatFenceGateBlock;
import com.copycatsplus.copycats.content.copycat.fluid_pipe.CopycatFluidPipeBlock;
import com.copycatsplus.copycats.content.copycat.fluid_pipe.CopycatGlassFluidPipeBlock;
import com.copycatsplus.copycats.content.copycat.ladder.CopycatLadderBlock;
import com.copycatsplus.copycats.content.copycat.pane.CopycatPaneBlock;
import com.copycatsplus.copycats.content.copycat.pressure_plate.CopycatPressurePlateBlock;
import com.copycatsplus.copycats.content.copycat.pressure_plate.CopycatWeightedPressurePlate;
import com.copycatsplus.copycats.content.copycat.shaft.CopycatShaftBlock;
import com.copycatsplus.copycats.content.copycat.sliding_door.CopycatSlidingDoorBlock;
import com.copycatsplus.copycats.content.copycat.stairs.CopycatStairsBlock;
import com.copycatsplus.copycats.content.copycat.trapdoor.CopycatTrapdoorBlock;
import com.copycatsplus.copycats.content.copycat.wall.CopycatWallBlock;
import com.copycatsplus.copycats.foundation.copycat.CCCopycatBlock;
import com.copycatsplus.copycats.foundation.copycat.ICopycatBlock;
import com.simibubi.create.AllBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.world.AuxiliaryLightManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

import static com.copycatsplus.copycats.foundation.copycat.ICopycatBlock.getMaterial;

/**
 * Implement platform-specific methods for copycat blocks.
 * <p>
 * All non-multi-state copycats should register their blocks here instead of writing their own platform-specific implementations.
 */
@Mixin({
        CCCopycatBlock.class,
        CopycatButtonBlock.class,
        CopycatFenceBlock.class,
        CopycatFenceGateBlock.class,
        CopycatLadderBlock.class,
        CopycatPressurePlateBlock.class,
        CopycatWeightedPressurePlate.class,
        CopycatStairsBlock.class,
        CopycatDoorBlock.class,
        CopycatTrapdoorBlock.class,
        CopycatWallBlock.class,
        CopycatShaftBlock.class,
        CopycatFluidPipeBlock.class,
        CopycatGlassFluidPipeBlock.class,
        CopycatSlidingDoorBlock.class,
        CopycatPaneBlock.class
})
public abstract class CopycatBlockMixin extends Block {

    public CopycatBlockMixin(Properties properties) {
        super(properties);
    }

    /*
     * useItemOn / useWithoutItem / rotate / mirror are deliberately NOT declared here.
     *
     * Every target of this mixin already implements ICopycatBlock and provides its own
     * implementation of those four methods, so the mixin neither has to implement that interface
     * nor to reference the methods at all. Declaring them would break the boot in two ways:
     *   - as a remappable @Shadow, because Mixin rejects a remappable @Shadow in a mixin with more
     *     than one target (MixinInfo$State#validateRemappables -> InvalidMixinException),
     *   - as a @Unique stub, because Mixin then logs "Discarding @Unique public method ..." on
     *     every single boot.
     * Leaving them undeclared keeps the targets' own implementations in place, exactly as the
     * discarded @Unique stubs did.
     */

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, Entity entity) {
        return getMaterial(level, pos).getSoundType();
    }

    @Override
    public float getFriction(BlockState state, LevelReader level, BlockPos pos, Entity entity) {
        return getMaterial(level, pos).getFriction(level, pos, entity);
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        AuxiliaryLightManager lightManager = level.getAuxLightManager(pos);
        if (lightManager != null)
            return lightManager.getLightAt(pos);

        return super.getLightEmission(state, level, pos);
    }

    @Override
    public boolean canHarvestBlock(BlockState state, BlockGetter level, BlockPos pos, Player player) {
        return getMaterial(level, pos).canHarvestBlock(level, pos, player);
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return getMaterial(level, pos).getExplosionResistance(level, pos, explosion);
    }

    @SuppressWarnings("deprecation")
    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
                                       Player player) {
        BlockState material = getMaterial(level, pos);
        if (AllBlocks.COPYCAT_BASE.has(material) || player != null && player.isShiftKeyDown())
            return this.getCloneItemStack(level, pos, state);
        return material.getCloneItemStack(target, level, pos, player);
    }

    @Override
    public boolean addLandingEffects(BlockState state1, ServerLevel level, BlockPos pos, BlockState state2,
                                     LivingEntity entity, int numberOfParticles) {
        BlockState material = getMaterial(level, pos);

        // addLandingEffect is true if a *custom* fall block particle is defined
        // for the material.
        if (material.addLandingEffects(level, pos, state2, entity, numberOfParticles))
            return true;

        // As there isn't a custom effect, this copies how vanilla makes the particles,
        // but as a custom landing effect. See LivingEntity#checkFallDamage
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, material).setPos(pos), entity.getX(), entity.getY(), entity.getZ(), numberOfParticles, 0.0f, 0.0f, 0.0f, 0.15f);
        return true;
    }

    @Override
    public boolean addRunningEffects(BlockState state, Level level, BlockPos pos, Entity entity) {
        return getMaterial(level, pos).addRunningEffects(level, pos, entity);
    }

    @Override
    public float getEnchantPowerBonus(BlockState state, LevelReader level, BlockPos pos) {
        return getMaterial(level, pos).getEnchantPowerBonus(level, pos);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return getMaterial(level, pos).canEntityDestroy(level, pos, entity);
    }

    @Override
    public void fallOn(@NotNull Level pLevel, @NotNull BlockState pState, @NotNull BlockPos pPos, @NotNull Entity pEntity, float p_152430_) {
        BlockState material = getMaterial(pLevel, pPos);
        material.getBlock()
                .fallOn(pLevel, material, pPos, pEntity, p_152430_);
    }

    @SuppressWarnings("deprecation")
    @Override
    public float getDestroyProgress(@NotNull BlockState pState, @NotNull Player pPlayer, @NotNull BlockGetter pLevel, @NotNull BlockPos pPos) {
        return getMaterial(pLevel, pPos).getDestroyProgress(pPlayer, pLevel, pPos);
    }

    @Override
    public BlockState getAppearance(BlockState state, BlockAndTintGetter level, BlockPos pos, Direction side, @Nullable BlockState queryState, @Nullable BlockPos queryPos) {
        return ICopycatBlock.getAppearance((ICopycatBlock) (Object) this, state, level, pos, side, queryState, queryPos);
    }
}
