package net.minecraft.world.level.entity;

import net.minecraft.world.entity.Entity;

/**
 * Stub for EntityTypeTest which is not available in 1.21.1 mojang mappings.
 * This matches Flywheel's expected signature: EntityTypeTest<Entity, T extends Entity>
 * Added in Minecraft 1.21.2, but required by Flywheel's VisualizationLevel interface.
 */
@FunctionalInterface
public interface EntityTypeTest<E, T extends Entity> {
    /**
     * Tests if the given entity matches this type test.
     */
    boolean test(E entity);

    /**
     * Constant EntityTypeTest for Entity class.
     */
    EntityTypeTest<Entity, Entity> ENTITY = e -> true;

    /**
     * Creates an EntityTypeTest for a specific entity class.
     */
    static <T extends Entity> EntityTypeTest<Entity, T> forClass(Class<T> clazz) {
        return clazz::isInstance;
    }
}