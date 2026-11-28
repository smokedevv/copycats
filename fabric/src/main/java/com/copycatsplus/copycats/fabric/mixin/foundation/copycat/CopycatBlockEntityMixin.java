package com.copycatsplus.copycats.fabric.mixin.foundation.copycat;

import com.copycatsplus.copycats.content.copycat.sliding_door.CopycatSlidingDoorBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.CCCopycatBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.ICopycatBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.model.fabric.CopycatModelFabric;
import com.copycatsplus.copycats.content.copycat.fluid_pipe.CopycatFluidPipeBlockEntity;
import com.copycatsplus.copycats.content.copycat.fluid_pipe.CopycatStraightPipeBlockEntity;
import com.copycatsplus.copycats.content.copycat.shaft.CopycatShaftBlockEntity;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.content.fluids.pipes.StraightPipeBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.extension.BlockEntityExtension;
import com.simibubi.create.foundation.model.data.ModelData;
import net.fabricmc.fabric.api.blockview.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Implement platform-specific methods for copycat block entities.
 * <p>
 * All non-multi-state copycats should register their block entities here instead of writing their own platform-specific implementations.
 */
@SuppressWarnings("deprecation")
public class CopycatBlockEntityMixin {
    @Mixin({
            CCCopycatBlockEntity.class,
            CopycatShaftBlockEntity.class,
            CopycatSlidingDoorBlockEntity.class
    })
    public static abstract class BlockEntityWithoutAttachmentData extends SmartBlockEntity implements ICopycatBlockEntity, BlockEntityExtension, RenderDataBlockEntity {

        public BlockEntityWithoutAttachmentData(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Override
        @NotNull
        public ModelData getModelData() {
            return super.getModelData().derive()
                    .with(CopycatModelFabric.MATERIAL_PROPERTY, getMaterial())
                    .build();
        }

        @Override
        public void onLoad() {
            super.onLoad();
            ICopycatBlockEntity.super.onLoad();
        }
    }

    @Mixin({
            CopycatFluidPipeBlockEntity.class,
    })
    public static abstract class FluidPipeData extends FluidPipeBlockEntity implements ICopycatBlockEntity, BlockEntityExtension, RenderDataBlockEntity {

        public FluidPipeData(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Override
        @NotNull
        public ModelData getModelData() {
            return super.getModelData().derive()
                    .with(CopycatModelFabric.MATERIAL_PROPERTY, getMaterial())
                    .build();
        }

        @Override
        public void onLoad() {
            super.onLoad();
            ICopycatBlockEntity.super.onLoad();
        }

            }

    @Mixin({
            CopycatStraightPipeBlockEntity.class,
    })
    public static abstract class StraightPipeData extends StraightPipeBlockEntity implements ICopycatBlockEntity, BlockEntityExtension, RenderDataBlockEntity {

        public StraightPipeData(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Override
        @NotNull
        public ModelData getModelData() {
            return super.getModelData().derive()
                    .with(CopycatModelFabric.MATERIAL_PROPERTY, getMaterial())
                    .build();
        }

        @Override
        public void onLoad() {
            super.onLoad();
            ICopycatBlockEntity.super.onLoad();
        }

            }
}

