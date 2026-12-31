package com.copycatsplus.copycats.foundation.copycat;

import com.copycatsplus.copycats.CCBlockEntityTypes;
import com.copycatsplus.copycats.CCBlocks;
import com.copycatsplus.copycats.Copycats;
import com.copycatsplus.copycats.config.CCConfigs;
import com.copycatsplus.copycats.foundation.copycat.multistate.MultiStateCopycatBlock;
import com.copycatsplus.copycats.foundation.copycat.multistate.MultiStateCopycatBlockEntity;
import com.copycatsplus.copycats.utility.LogicalSidedProvider;
import com.copycatsplus.copycats.utility.Platform;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.copycat.CopycatBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

import java.util.stream.Collectors;

public class MigrationManager {
    public static boolean migrationDisabled() {
        return CCConfigs.safeGetter(() -> CCConfigs.common().disableMigration.get(), false).get();
    }

    private static HolderLookup.Provider getStructureRegistries() {
        Object serverLoop = LogicalSidedProvider.WORKQUEUE.get(Platform.Environment.SERVER);
        if (serverLoop instanceof MinecraftServer server) {
            return server.registryAccess();
        }
        return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    public static StructureBlockInfo migrateStructure(StructureBlockInfo info) {
        if (migrationDisabled()) return info;

        BlockState state = info.state();
        CompoundTag nbt = info.nbt();
        if (state.getBlock() instanceof MultiStateCopycatBlock && nbt != null && nbt.contains("Material")) {
            HolderLookup.Provider registries = getStructureRegistries();
            BlockPos pos = info.pos();
            CopycatBlockEntity be = AllBlockEntityTypes.COPYCAT.create(pos, AllBlocks.COPYCAT_PANEL.getDefaultState());
            if (be == null) return info;
            be.loadWithComponents(nbt, registries);
            MultiStateCopycatBlockEntity multiBe = CCBlockEntityTypes.MULTI_STATE_COPYCAT.create(pos, state);
            if (multiBe == null) return info;
            multiBe.migrateData((ICopycatBlockEntity) be);
            nbt = multiBe.saveWithId(registries);
            return new StructureTemplate.StructureBlockInfo(pos, state, nbt);
        } else if (state.getBlock() instanceof CCCopycatBlock &&
                nbt != null &&
                nbt.contains("id") &&
                nbt.getString("id").equals(AllBlockEntityTypes.COPYCAT.getId().toString())) {
            HolderLookup.Provider registries = getStructureRegistries();
            BlockPos pos = info.pos();
            CCCopycatBlockEntity be = CCBlockEntityTypes.COPYCAT.create(pos, state);
            if (be == null) return info;
            be.loadWithComponents(nbt, registries);
            nbt = be.saveWithId(registries);
            return new StructureTemplate.StructureBlockInfo(pos, state, nbt);
        }
        return info;
    }

    public static BlockEntity migrateBlockEntity(LevelChunk chunk, BlockEntity blockEntity) {
        if (migrationDisabled()) return blockEntity;

        BlockPos pos = blockEntity.getBlockPos();
        BlockState state = chunk.getBlockState(pos);
        if (isCopycatAndNeedingConversion(state, blockEntity)) {
            HolderLookup.Provider registries = chunk.getLevel().registryAccess();
            if (CCBlocks.getAllRegisteredMultiStateBlocks().stream().map(entry -> entry.get()).collect(Collectors.toSet()).contains(state.getBlock())) {
                CompoundTag oldTag = blockEntity.saveWithFullMetadata(registries);

                // Create and initialize the new BlockEntity
                MultiStateCopycatBlockEntity newBlockEntity = CCBlockEntityTypes.MULTI_STATE_COPYCAT.create(pos, state);
                if (newBlockEntity == null) return blockEntity;
                newBlockEntity.loadWithComponents(oldTag, registries);

                // Migrate data from the old BlockEntity
                newBlockEntity.migrateData((ICopycatBlockEntity) blockEntity);

                return newBlockEntity;
            } else {
                CompoundTag oldTag = blockEntity.saveWithFullMetadata(registries);

                CCCopycatBlockEntity newBlockEntity = CCBlockEntityTypes.COPYCAT.create(pos, state);
                if (newBlockEntity == null) return blockEntity;
                newBlockEntity.loadWithComponents(oldTag, registries);

                return newBlockEntity;
            }
        }
        return blockEntity;
    }

    private static boolean isCopycatAndNeedingConversion(BlockState state, BlockEntity blockEntity) {
        ResourceLocation id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType());
        if (id == null) return false;
        ResourceKey<Block> resourceKey = state.getBlock().builtInRegistryHolder().key();
        if (id.toString().equalsIgnoreCase("create:copycat")) {
            if (resourceKey.location().getNamespace().equalsIgnoreCase(Copycats.MODID)) {
                return true;
            }
        }
        return false;
    }
}
