package com.copycatsplus.copycats.foundation.copycat;

import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * A cat that has been turned into a copycat and can carry the texture of a material block.
 * <p>
 * The material is stored per cat in the synced entity data and in the cat's NBT, so it survives
 * saving, loading and travels to the client that draws the cat.
 */
public interface ICopycatCat {

    /**
     * The material whose texture the cat is drawn with.
     *
     * @return the material, or empty if the cat is a plain copycat without a texture
     */
    Optional<BlockState> getCopycatMaterial();

    /**
     * Sets the material whose texture the cat is drawn with.
     *
     * @param material the material, or empty to make the cat a plain copycat again
     */
    void setCopycatMaterial(Optional<BlockState> material);
}
