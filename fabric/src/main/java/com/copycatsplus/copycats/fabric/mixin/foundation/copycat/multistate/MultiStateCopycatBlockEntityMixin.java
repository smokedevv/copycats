package com.copycatsplus.copycats.fabric.mixin.foundation.copycat.multistate;

import com.copycatsplus.copycats.foundation.copycat.multistate.IMultiStateCopycatBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.multistate.MultiStateCopycatBlockEntity;
import com.copycatsplus.copycats.content.copycat.cogwheel.CopycatCogWheelBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.model.fabric.CopycatModelFabric;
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
 * Implement platform-specific methods for multi-state copycat block entities.
 * <p>
 * All multi-state copycats should register their block entities here instead of writing their own platform-specific implementations.
 */
@SuppressWarnings("deprecation")
public class MultiStateCopycatBlockEntityMixin {
    @Mixin({
            MultiStateCopycatBlockEntity.class,
            CopycatCogWheelBlockEntity.class
    })
    public static abstract class BlockEntityWithoutAttachmentData extends SmartBlockEntity implements IMultiStateCopycatBlockEntity, BlockEntityExtension, RenderDataBlockEntity {

        public BlockEntityWithoutAttachmentData(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Override
        @NotNull
        public ModelData getModelData() {
            return super.getModelData().derive()
                    .with(CopycatModelFabric.MATERIALS_PROPERTY, getMaterialItemStorage().getMaterialMap())
                    .build();
        }

        @Override
        public void onLoad() {
            super.onLoad();
            IMultiStateCopycatBlockEntity.super.onLoad();
        }
    }
}

