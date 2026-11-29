package com.copycatsplus.copycats.neoforge.mixin.foundation.copycat;

import com.copycatsplus.copycats.content.copycat.sliding_door.CopycatSlidingDoorBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.CCCopycatBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.ICopycatBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.model.neoforge.CopycatModelNeoForge;
import com.copycatsplus.copycats.content.copycat.fluid_pipe.CopycatFluidPipeBlockEntity;
import com.copycatsplus.copycats.content.copycat.fluid_pipe.CopycatStraightPipeBlockEntity;
import com.copycatsplus.copycats.content.copycat.shaft.CopycatShaftBlockEntity;
import com.copycatsplus.copycats.utility.neoforge.ModelDataUtils;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Implement platform-specific methods for copycat block entities.
 * <p>
 * All non-multi-state copycats should register their block entities here instead of writing their own platform-specific implementations.
 */
@Mixin({
        CCCopycatBlockEntity.class,
        CopycatFluidPipeBlockEntity.class,
        CopycatStraightPipeBlockEntity.class,
        CopycatShaftBlockEntity.class,
        CopycatSlidingDoorBlockEntity.class
})
public abstract class CopycatBlockEntityMixin extends SmartBlockEntity implements ICopycatBlockEntity {

    public CopycatBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /**
     * Every copycat block entity declares {@code onLoad} itself. The shadow only resolves the
     * conflict between the two unrelated interface defaults ({@link ICopycatBlockEntity} and
     * NeoForge's {@code IBlockEntityExtension}) at compile time — the targets keep their own
     * implementation, exactly as they did when this was a {@code @Unique} stub that Mixin
     * discarded.
     * <p>
     * {@code remap = false} is mandatory here: this mixin targets several block entities at once and
     * Mixin rejects a remappable {@code @Shadow} in a multi-target mixin
     * ({@code MixinInfo$State#validateRemappables}). {@code onLoad} is a Copycats/NeoForge API name
     * that no Minecraft mapping touches, so it must not be remapped.
     */
    @Shadow(remap = false)
    public abstract void onLoad();

    @Override
    public @NotNull ModelData getModelData() {
        return ModelDataUtils.mergeData(
                super.getModelData(),
                ModelData.builder()
                        .with(CopycatModelNeoForge.MATERIAL_PROPERTY, getMaterial())
                        .build()
        ).build();
    }
}
