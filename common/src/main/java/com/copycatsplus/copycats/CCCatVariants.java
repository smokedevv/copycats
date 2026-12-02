package com.copycatsplus.copycats;

import dev.architectury.injectables.annotations.ExpectPlatform;
import net.createmod.catnip.data.Pair;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.CatVariant;

import java.util.LinkedList;
import java.util.List;

public class CCCatVariants {
    protected static final List<Pair<Holder.Reference<CatVariant>, ResourceLocation>> ENTRIES = new LinkedList<>();

    public static final ResourceKey<CatVariant> COPY_CAT_KEY = ResourceKey.create(Registries.CAT_VARIANT, Copycats.asResource("copy_cat"));

    public static final Holder.Reference<CatVariant> COPY_CAT = register(COPY_CAT_KEY, Copycats.asResource("textures/entity/cat/copy_cat.png"));

    /**
     * Checks whether a cat variant is the copycat variant.
     * <p>
     * A variant that was restored from NBT is held by the holder of the registry, which is a
     * different object than the standalone holder of {@link #COPY_CAT}. Holders do not implement
     * {@link Object#equals(Object)}, so they have to be compared by their registry key instead.
     */
    public static boolean isCopyCat(Holder<CatVariant> variant) {
        return variant != null && variant.unwrapKey().map(COPY_CAT_KEY::equals).orElse(false);
    }

    private static Holder.Reference<CatVariant> register(ResourceKey<CatVariant> key, ResourceLocation texture) {
        Pair<Holder.Reference<CatVariant>, ResourceLocation> pair = Pair.of(Holder.Reference.createStandAlone(
                BuiltInRegistries.CAT_VARIANT.holderOwner(),
                key
        ), texture);
        ENTRIES.add(pair);
        return pair.getFirst();
    }

    @ExpectPlatform
    public static void register() {

    }
}