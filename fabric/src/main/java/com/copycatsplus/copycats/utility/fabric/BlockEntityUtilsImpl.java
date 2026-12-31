package com.copycatsplus.copycats.utility.fabric;

import com.copycatsplus.copycats.utility.BlockEntityUtils;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public class BlockEntityUtilsImpl {
    public static void requestModelDataUpdate(BlockEntity blockEntity) {
        blockEntity.requestModelDataUpdate();
    }

    /**
     * Stores the light in the level, as on NeoForge (this also checks the light if it changed). The light engine can't work it
     * out from the block entity: on the server it runs on its own thread, where the level doesn't hand out block entities.
     */
    public static void updateLight(BlockEntity blockEntity) {
        Level level = blockEntity.getLevel();
        if (level == null || level instanceof SchematicLevel || level.getChunkSource() == null)
            return;
        BlockPos pos = blockEntity.getBlockPos();
        level.getAuxLightManager(pos).setLightAt(pos, BlockEntityUtils.getLightEmission(blockEntity));
    }
}
