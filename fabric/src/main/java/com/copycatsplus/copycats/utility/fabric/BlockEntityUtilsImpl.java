package com.copycatsplus.copycats.utility.fabric;

import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public class BlockEntityUtilsImpl {
    public static void requestModelDataUpdate(BlockEntity blockEntity) {
        blockEntity.requestModelDataUpdate();
    }

    public static void updateLight(BlockEntity blockEntity) {
        Level level = blockEntity.getLevel();
        if (level == null || level instanceof SchematicLevel || level.getChunkSource() == null)
            return;
        BlockPos pos = blockEntity.getBlockPos();
        level.getChunkSource().getLightEngine().checkBlock(pos);
    }
}
