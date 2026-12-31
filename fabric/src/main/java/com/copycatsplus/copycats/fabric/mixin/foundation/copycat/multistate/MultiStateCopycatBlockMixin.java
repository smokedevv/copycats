package com.copycatsplus.copycats.fabric.mixin.foundation.copycat.multistate;

import com.copycatsplus.copycats.foundation.copycat.ICopycatBlock;
import com.copycatsplus.copycats.foundation.copycat.multistate.IMultiStateCopycatBlock;
import com.copycatsplus.copycats.foundation.copycat.multistate.IMultiStateCopycatBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.multistate.MaterialItemStorage;
import com.copycatsplus.copycats.foundation.copycat.multistate.MultiStateCopycatBlock;
import com.copycatsplus.copycats.content.copycat.cogwheel.CopycatCogWheelBlock;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.extension.IBlockExtension;
import net.fabricmc.fabric.api.block.BlockPickInteractionAware;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Implement platform-specific methods for multi-state copycat blocks.
 * <p>
 * All multi-state copycats should register their blocks here instead of writing their own platform-specific implementations.
 */
@Mixin({
        MultiStateCopycatBlock.class,
        CopycatCogWheelBlock.class
})
public abstract class MultiStateCopycatBlockMixin extends Block implements IBlockExtension, BlockPickInteractionAware {

    public MultiStateCopycatBlockMixin(Properties properties) {
        super(properties);
    }

    /*
     * useItemOn / useWithoutItem / rotate / mirror are deliberately NOT declared here.
     *
     * Every target of this mixin already implements IMultiStateCopycatBlock and provides its own
     * (connected-texture aware) implementation of those four methods, so the mixin neither has to
     * implement that interface nor to reference the methods at all. Declaring them would break the
     * boot in two ways:
     *   - as a remappable @Shadow, because Mixin rejects a remappable @Shadow in a mixin with more
     *     than one target (MixinInfo$State#validateRemappables -> InvalidMixinException),
     *   - as a @Unique stub, because Mixin then logs "Discarding @Unique public method ..." on
     *     every single boot.
     * Leaving them undeclared keeps the targets' own implementations in place, exactly as the
     * discarded @Unique stubs did.
     */

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        if (state.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(level, pos);
            if (copycatBE == null)
                return state.getSoundType();
            for (MaterialItemStorage.MaterialItem materialItem : copycatBE.getMaterialItemStorage().getAllMaterialItems()) {
                if (materialItem.hasCustomMaterial()) {
                    return maybeMaterialAs(level, pos, IBlockExtension.class, materialItem.material(),
                            (mat, block) -> block.getSoundType(mat, level, pos, entity),
                            BlockStateBase::getSoundType
                    );
                }
            }
            return maybeMaterialAs(level, pos, IBlockExtension.class, ICopycatBlock.getMaterial(level, pos),
                    (mat, block) -> block.getSoundType(mat, level, pos, entity),
                    BlockStateBase::getSoundType
            );
        } else {
            return state.getSoundType();
        }
    }

    @Override
    public float getFriction(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        if (state.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            float bonus = 0f;
            int count = 0;

            IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(level, pos);
            if (copycatBE == null)
                return super.getFriction();
            for (String property : copycatBE.getMaterialItemStorage().getAllProperties()) {
                if (!copycatBlock.partExists(state, property)) continue;
                BlockState mat = copycatBE.getMaterialItemStorage().getMaterialItem(property).material();
                count++;
                bonus += maybeMaterialAs(level, pos, IBlockExtension.class, mat,
                        (material, block) -> block.getFriction(material, level, pos, entity),
                        (material) -> material.is(Blocks.AIR)
                                ? super.getFriction()
                                : material.getBlock().getFriction()
                );
            }
            return count == 0 ? super.getFriction() : bonus / count;
        } else {
            return super.getFriction();
        }
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            AtomicInteger light = new AtomicInteger(0);

            IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(level, pos);
            if (copycatBE == null)
                return state.getLightEmission();
            for (String property : copycatBE.getMaterialItemStorage().getAllProperties()) {
                if (!copycatBlock.partExists(state, property)) continue;
                BlockState bs = copycatBE.getMaterialItemStorage().getMaterialItem(property).material();
                Block block = bs.getBlock();
                if (block instanceof IBlockExtension ext) {
                    light.accumulateAndGet(ext.getLightEmission(bs, level, pos), Math::max);
                } else {
                    light.accumulateAndGet(bs.getLightEmission(), Math::max);
                }
            }
            return light.get();
        } else {
            return state.getLightEmission();
        }
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
        if (state.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            AtomicReference<Float> explosionResistance = new AtomicReference<>(0f);

            IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(level, pos);
            if (copycatBE == null)
                return super.getExplosionResistance();
            for (String property : copycatBE.getMaterialItemStorage().getAllProperties()) {
                if (!copycatBlock.partExists(state, property)) continue;
                BlockState bs = copycatBE.getMaterialItemStorage().getMaterialItem(property).material();
                Block block = bs.getBlock();
                if (block instanceof IBlockExtension ext) {
                    explosionResistance.accumulateAndGet(ext.getExplosionResistance(bs, level, pos, explosion), Math::max);
                } else {
                    explosionResistance.accumulateAndGet(bs.getBlock().getExplosionResistance(), Math::max);
                }
            }
            return explosionResistance.get();
        } else {
            return super.getExplosionResistance();
        }
    }

    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult target, net.minecraft.world.level.LevelReader level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
        if (state.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            String property = target == null
                    ? null
                    : copycatBlock.getPropertyFromInteraction(state, level, pos, target.getLocation(), target instanceof BlockHitResult blockHit ? blockHit.getDirection() : Direction.UP, true);
            BlockState material = property == null ? ICopycatBlock.getMaterial(level, pos) : IMultiStateCopycatBlock.getMaterial(level, pos, property);
            if (AllBlocks.COPYCAT_BASE.has(material) || player != null && player.isShiftKeyDown())
                return new ItemStack((Block) copycatBlock);
            return maybeMaterialAs(
                    level, pos, IBlockExtension.class, material,
                    (mat, block) -> block.getCloneItemStack(mat, target, level, pos, player),
                    mat -> mat.getBlock().getCloneItemStack(level, pos, mat)
            );
        } else {
            return new ItemStack(state.getBlock());
        }
    }

    @Override
    public ItemStack getPickedStack(BlockState state, BlockGetter level, BlockPos pos, @Nullable Player player, @Nullable HitResult result) {
        if (state.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            String property = result == null
                    ? null
                    : copycatBlock.getPropertyFromInteraction(state, level, pos, result.getLocation(), result instanceof BlockHitResult blockHit ? blockHit.getDirection() : Direction.UP, true);
            BlockState material = property == null ? ICopycatBlock.getMaterial(level, pos) : IMultiStateCopycatBlock.getMaterial(level, pos, property);
            if (AllBlocks.COPYCAT_BASE.has(material) || player != null && player.isShiftKeyDown())
                return new ItemStack((Block) copycatBlock);
            return maybeMaterialAs(
                    level, pos, BlockPickInteractionAware.class, material,
                    (mat, block) -> block.getPickedStack(mat, level, pos, player, result),
                    mat -> level instanceof LevelReader lr ? mat.getBlock().getCloneItemStack(lr, pos, mat) : new ItemStack(mat.getBlock())
            );
        } else {
            return new ItemStack(state.getBlock());
        }
    }

    @Override
    public boolean addLandingEffects(BlockState state1, ServerLevel level, BlockPos pos, BlockState state2, LivingEntity entity, int numberOfParticles) {
        if (state1.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            BlockHitResult hitResult = level.clip(new ClipContext(entity.position(), entity.position().add(0, -2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, entity));
            String property = copycatBlock.getPropertyFromInteraction(state1, level, pos, hitResult, true);

            IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(level, pos);
            if (copycatBE == null)
                return false;
            BlockState mat = copycatBE.getMaterialItemStorage().getMaterialItem(property).material();
            if (maybeMaterialAs(level, pos, IBlockExtension.class,
                    mat, (material, block) -> block.addLandingEffects(material, level, pos, material, entity, numberOfParticles),
                    (material) -> false)) {
                return true;
            }
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, mat), entity.getX(), entity.getY(), entity.getZ(), numberOfParticles, 0.0f, 0.0f, 0.0f, 0.15f);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean addRunningEffects(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (state.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            BlockHitResult hitResult = level.clip(new ClipContext(entity.position(), entity.position().add(0, -2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, entity));
            String property = copycatBlock.getPropertyFromInteraction(state, level, pos, hitResult, true);

            IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(level, pos);
            if (copycatBE == null)
                return false;
            BlockState mat = copycatBE.getMaterialItemStorage().getMaterialItem(property).material();
            return maybeMaterialAs(level, pos, IBlockExtension.class,
                    mat, (material, block) -> block.addRunningEffects(material, level, pos, entity),
                    (material) -> false);
        } else {
            return false;
        }
    }

    @Override
    public float getEnchantPowerBonus(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            AtomicReference<Float> bonus = new AtomicReference<>(0f);

            IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(level, pos);
            if (copycatBE == null)
                return state.is(BlockTags.ENCHANTMENT_POWER_PROVIDER) ? 1f : 0f;
            for (String property : copycatBE.getMaterialItemStorage().getAllProperties()) {
                if (!copycatBlock.partExists(state, property)) continue;
                BlockState mat = copycatBE.getMaterialItemStorage().getMaterialItem(property).material();
                Block block = mat.getBlock();
                if (block instanceof IBlockExtension ext) {
                    bonus.accumulateAndGet(
                            ext.getEnchantPowerBonus(mat, level, pos),
                            Float::max
                    );
                } else {
                    bonus.accumulateAndGet(
                            mat.is(BlockTags.ENCHANTMENT_POWER_PROVIDER) ? 1f : 0f,
                            Float::max
                    );
                }
            }
            return bonus.get();
        }
        return state.is(BlockTags.ENCHANTMENT_POWER_PROVIDER) ? 1f : 0f;
    }

    @Override
    public void fallOn(@NotNull Level pLevel, @NotNull BlockState pState, @NotNull BlockPos pPos, @NotNull Entity pEntity, float p_152430_) {
        if (pState.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
            BlockHitResult hitResult = pLevel.clip(new ClipContext(pEntity.position(), pEntity.position().add(0, -2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, pEntity));
            String property = copycatBlock.getPropertyFromInteraction(pState, pLevel, pPos, hitResult, true);

            IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(pLevel, pPos);
            if (copycatBE == null) {
                super.fallOn(pLevel, pState, pPos, pEntity, p_152430_);
                return;
            }
            BlockState material = copycatBE.getMaterialItemStorage().getMaterialItem(property).material();
            material.getBlock().fallOn(pLevel, material, pPos, pEntity, p_152430_);
        } else {
            super.fallOn(pLevel, pState, pPos, pEntity, p_152430_);
        }
    }

    @Override
    public float getDestroyProgress(@NotNull BlockState pState, @NotNull Player pPlayer, @NotNull BlockGetter pLevel, @NotNull BlockPos pPos) {
        // It is more convenient to always use a pickaxe than to guess what tool is needed for the copycat
        return super.getDestroyProgress(pState, pPlayer, pLevel, pPos);
//        if (pState.getBlock() instanceof IMultiStateCopycatBlock copycatBlock) {
//            String property = copycatBlock.getPropertyFromInteraction(pState, pLevel, pPos, new BlockHitResult(Vec3.atCenterOf(pPos), Direction.UP, pPos, true), true);
//
//            IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(pLevel, pPos);
//            if (copycatBE == null)
//                return super.getDestroyProgress(pState, pPlayer, pLevel, pPos);
//            BlockState material = copycatBE.getMaterialItemStorage().getMaterialItem(property).material();
//            return material.getDestroyProgress(pPlayer, pLevel, pPos);
//        } else {
//            return super.getDestroyProgress(pState, pPlayer, pLevel, pPos);
//        }
    }

    @Unique
    private static <T, R> R maybeMaterialAs(BlockGetter level, BlockPos pos, Class<T> clazz, BlockState material,
                                            BiFunction<BlockState, T, R> ifType, Function<BlockState, R> ifNot) {
        Block block = material.getBlock();
        if (clazz.isInstance(block))
            return ifType.apply(material, clazz.cast(block));
        return ifNot.apply(material);
    }

    @Override
    public BlockState getAppearance(BlockState state, BlockAndTintGetter renderView, BlockPos pos, Direction side, @Nullable BlockState sourceState, @Nullable BlockPos sourcePos) {
        return IMultiStateCopycatBlock.getAppearance((IMultiStateCopycatBlock) (Object) this, state, renderView, pos, side, sourceState, sourcePos);
    }
}
