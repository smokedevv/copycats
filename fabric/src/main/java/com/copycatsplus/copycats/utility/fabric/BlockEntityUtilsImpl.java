package com.copycatsplus.copycats.utility.fabric;

import com.copycatsplus.copycats.utility.BlockEntityUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

public class BlockEntityUtilsImpl {
    public static void requestModelDataUpdate(BlockEntity blockEntity) {
        blockEntity.requestModelDataUpdate();
    }

    public static void updateLight(BlockEntity blockEntity) {
        Level level = blockEntity.getLevel();
        if (level != null) {
            BlockPos pos = blockEntity.getBlockPos();
            LevelChunk chunk = level.getChunkAt(pos);
            if (chunk != null) {
                chunk.markPosForPostprocessing(pos);
                level.getChunkSource().getLightEngine().checkBlock(pos);
            }
        }
    }
}
