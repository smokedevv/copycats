package com.copycatsplus.copycats.foundation.copycat.model.fabric;

import com.copycatsplus.copycats.foundation.copycat.model.ScaledBlockAndTintGetter;
import dev.engine_room.flywheel.api.visualization.VisualizationLevel;
import net.fabricmc.fabric.api.blockview.v2.FabricBlockView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.LevelWriter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.WritableLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelTickAccess;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.level.entity.EntityTypeTest;

@SuppressWarnings("deprecation")
public class ScaledBlockAndTintGetterFabric extends ScaledBlockAndTintGetter implements FabricBlockView {

    private final Object renderData;

    private ScaledBlockAndTintGetterFabric(String renderingProperty, Object renderData, BlockAndTintGetter wrapped, BlockPos origin, Vec3i originInner, Vec3i scale, Predicate<BlockPos> filter) {
        super(renderingProperty, wrapped, origin, originInner, scale, filter);
        this.renderData = renderData;
    }

    @Override
    public @Nullable Object getBlockEntityRenderData(BlockPos pos) {
        BlockPos truePos = getTruePos(pos);
        if (truePos.equals(origin))
            return renderData;
        if (!filter.test(pos))
            return null;
        if (wrapped instanceof FabricBlockView blockView) {
            return blockView.getBlockEntityRenderData(truePos);
        }
        return null;
    }

    public static ScaledBlockAndTintGetterFabric create(boolean isVirtual, String renderingProperty, Object renderData, BlockAndTintGetter wrapped, BlockPos origin, Vec3i originInner, Vec3i scale, Predicate<BlockPos> filter) {
        if (isVirtual)
            return new Virtual(renderingProperty, renderData, wrapped, origin, originInner, scale, filter) {
                @SuppressWarnings({"rawtypes", "unchecked"})
                @Override
                public <T extends Entity> List<T> getEntities(EntityTypeTest<Entity, T> entityTypeTest, AABB box, Predicate<? super T> predicate) {
                    return List.of();
                }

                @Override
                public List<Entity> getEntities(Entity entity, AABB box, Predicate<? super Entity> predicate) {
                    return List.of();
                }
            };
        else
            return new ScaledBlockAndTintGetterFabric(renderingProperty, renderData, wrapped, origin, originInner, scale, filter);
    }

    public static abstract class Virtual extends ScaledBlockAndTintGetterFabric implements VisualizationLevel {
        private final BlockAndTintGetter virtualWrapped;

        public Virtual(String renderingProperty, Object renderData, BlockAndTintGetter wrapped, BlockPos origin, Vec3i originInner, Vec3i scale, Predicate<BlockPos> filter) {
            super(renderingProperty, renderData, wrapped, origin, originInner, scale, filter);
            this.virtualWrapped = wrapped;
        }

        public void gameEvent(Holder<GameEvent> event, Vec3 pos, GameEvent.Context context) {
            // No-op for virtual level
        }

        public void levelEvent(Player player, int id, BlockPos pos, int data) {
            // No-op for virtual level
        }

        public void addParticle(ParticleOptions options, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            // No-op for virtual level
        }

        public void addAlwaysVisibleParticle(ParticleOptions options, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            // No-op for virtual level
        }

        public void playSound(@Nullable Player player, BlockPos pos, SoundEvent soundEvent, SoundSource soundSource, float volume, float pitch) {
            // No-op for virtual level
        }

        @Override
        public RandomSource getRandom() {
            return RandomSource.create();
        }

        @Override
        public ChunkSource getChunkSource() {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.getChunkSource() : null;
        }

        @Override
        public MinecraftServer getServer() {
            return null;
        }

        @Override
        public DifficultyInstance getCurrentDifficultyAt(BlockPos pos) {
            return new DifficultyInstance(Difficulty.NORMAL, 0L, 0L, 0.0F);
        }

        @Override
        public LevelData getLevelData() {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.getLevelData() : null;
        }

        @Override
        public LevelTickAccess<net.minecraft.world.level.block.Block> getBlockTicks() {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.getBlockTicks() : null;
        }

        @Override
        public LevelTickAccess<net.minecraft.world.level.material.Fluid> getFluidTicks() {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.getFluidTicks() : null;
        }

        @Override
        public net.minecraft.world.flag.FeatureFlagSet enabledFeatures() {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.enabledFeatures() : net.minecraft.world.flag.FeatureFlagSet.of();
        }

        public net.minecraft.world.item.alchemy.PotionBrewing potionBrewing() {
            return virtualWrapped instanceof Level accessor ? accessor.potionBrewing() : null;
        }

        public net.minecraft.world.item.crafting.RecipeManager getRecipeManager() {
            return virtualWrapped instanceof Level accessor ? accessor.getRecipeManager() : null;
        }

        public net.minecraft.world.scores.Scoreboard getScoreboard() {
            return virtualWrapped instanceof Level accessor ? accessor.getScoreboard() : null;
        }

        @Override
        public net.minecraft.world.level.biome.BiomeManager getBiomeManager() {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.getBiomeManager() : null;
        }

        @Override
        public net.minecraft.core.RegistryAccess registryAccess() {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.registryAccess() : null;
        }

        @Override
        public int getSeaLevel() {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.getSeaLevel() : 63;
        }

        public net.minecraft.core.Holder<net.minecraft.world.level.dimension.DimensionType> dimensionTypeRegistration() {
            return virtualWrapped instanceof Level accessor ? accessor.dimensionTypeRegistration() : null;
        }

        @Override
        public net.minecraft.world.level.dimension.DimensionType dimensionType() {
            if (virtualWrapped instanceof Level accessor) {
                return accessor.dimensionType();
            }
            // Create a default overworld dimension type
            return new net.minecraft.world.level.dimension.DimensionType(
                java.util.OptionalLong.empty(),
                true, false, false, true, 1.0, true, false, 0, 256, 0,
                net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD,
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("overworld"),
                1.0f,
                new net.minecraft.world.level.dimension.DimensionType.MonsterSettings(false, false, net.minecraft.util.valueproviders.ConstantInt.of(0), 0)
            );
        }

        @Override
        public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> getUncachedNoiseBiome(int x, int y, int z) {
            if (virtualWrapped instanceof Level accessor) {
                return accessor.getUncachedNoiseBiome(x, y, z);
            }
            // Return a default biome holder from the registry
            if (virtualWrapped instanceof LevelAccessor accessor) {
                RegistryAccess registryAccess = accessor.registryAccess();
                return registryAccess.registryOrThrow(Registries.BIOME)
                    .getHolderOrThrow(ResourceKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace("plains")));
            }
            // Fallback should not happen - return plains from a default registry access
            throw new IllegalStateException("Cannot get biome without registry access");
        }

        @Override
        public boolean destroyBlock(BlockPos pos, boolean dropResources, @Nullable Entity entity, int dropExperience) {
            // Virtual level doesn't actually destroy blocks
            return false;
        }

        @Override
        public boolean removeBlock(BlockPos pos, boolean dropResources) {
            // Virtual level doesn't actually remove blocks
            return false;
        }

        @Override
        public boolean setBlock(BlockPos pos, net.minecraft.world.level.block.state.BlockState state, int flags, int recursionLeft) {
            // Virtual level doesn't actually set blocks
            return false;
        }

        @Override
        public int getSkyDarken() {
            return virtualWrapped instanceof Level accessor ? accessor.getSkyDarken() : 15;
        }

        @Override
        public boolean isClientSide() {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.isClientSide() : false;
        }

        @Override
        public long nextSubTickCount() {
            return 0L;
        }

        @Override
        public int getSectionIndex(int y) {
            return net.minecraft.core.SectionPos.blockToSectionCoord(y);
        }

        @Override
        public List<Player> players() {
            return List.of();
        }

        @Override
        public int getHeight(Heightmap.Types type, int x, int z) {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.getHeight(type, x, z) : 256;
        }

        @Override
        public BlockPos getHeightmapPos(Heightmap.Types type, BlockPos pos) {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.getHeightmapPos(type, pos) : pos;
        }

        @Override
        public net.minecraft.world.level.chunk.ChunkAccess getChunk(int x, int z, net.minecraft.world.level.chunk.status.ChunkStatus status, boolean nonnull) {
            return virtualWrapped instanceof LevelAccessor accessor ? accessor.getChunk(x, z, status, nonnull) : null;
        }

        @Override
        public net.minecraft.world.level.border.WorldBorder getWorldBorder() {
            return virtualWrapped instanceof Level accessor ? accessor.getWorldBorder() : new net.minecraft.world.level.border.WorldBorder();
        }

        @Override
        public boolean isFluidAtPosition(BlockPos pos, Predicate<net.minecraft.world.level.material.FluidState> predicate) {
            return virtualWrapped instanceof LevelSimulatedReader accessor ? accessor.isFluidAtPosition(pos, predicate) : false;
        }

        @Override
        public boolean isStateAtPosition(BlockPos pos, Predicate<net.minecraft.world.level.block.state.BlockState> predicate) {
            return virtualWrapped instanceof LevelSimulatedReader accessor ? accessor.isStateAtPosition(pos, predicate) : false;
        }

        @Override
        public <T extends net.minecraft.world.level.block.entity.BlockEntity> java.util.Optional<T> getBlockEntity(BlockPos pos, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
            if (virtualWrapped instanceof LevelSimulatedReader accessor) {
                return accessor.getBlockEntity(pos, type);
            }
            return java.util.Optional.empty();
        }

        // Abstract method implemented by anonymous inner class in create()
        public abstract <T extends Entity> List<T> getEntities(EntityTypeTest<Entity, T> entityTypeTest, AABB box, Predicate<? super T> predicate);

    }
}
