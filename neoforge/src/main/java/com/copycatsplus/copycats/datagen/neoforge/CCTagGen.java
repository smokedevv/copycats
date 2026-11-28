package com.copycatsplus.copycats.datagen.neoforge;

import com.copycatsplus.copycats.CCBlocks;
import com.copycatsplus.copycats.Copycats;
import com.copycatsplus.copycats.compat.Mods;
import com.simibubi.create.foundation.data.TagGen;
import com.tterrag.registrate.providers.ProviderType;
import com.tterrag.registrate.providers.RegistrateTagsProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * Generates the block tags of the mods Copycats is compatible with.
 * <p>
 * This lives in the NeoForge module on purpose: the upstream Registrate tags the provider with
 * {@code RegistrateTagsProvider$IntrinsicImpl}, a class that only exists in the upstream Registrate.
 * The Create Fabric fork ships a reduced Registrate without it, so a provider compiled against the
 * upstream one cannot be loaded on Fabric. The Fabric side vendors the generated tags instead.
 */
public class CCTagGen {

    public static void addGenerators() {
        Copycats.getRegistrate().addDataGenerator(ProviderType.BLOCK_TAGS, CCTagGen::genBlockTags);
    }

    private static void genBlockTags(RegistrateTagsProvider<Block> provIn) {
        TagGen.CreateTagsProvider<Block> prov = new TagGen.CreateTagsProvider<>(provIn, Block::builtInRegistryHolder);
        prov.tag(TagKey.create(BuiltInRegistries.BLOCK.key(), ResourceLocation.fromNamespaceAndPath(Mods.DIAGONAL_FENCES.id(), "non_diagonal_fences")))
                .add(CCBlocks.COPYCAT_FENCE.get());
        prov.tag(TagKey.create(BuiltInRegistries.BLOCK.key(), ResourceLocation.fromNamespaceAndPath(Mods.DIAGONAL_WALLS.id(), "non_diagonal_walls")))
                .add(CCBlocks.COPYCAT_WALL.get());
//        prov.tag(AllTags.AllBlockTags.COPYCAT_DENY.tag)
//                .addTag(AllTags.AllBlockTags.TRACKS.tag);
    }
}
