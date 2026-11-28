package com.copycatsplus.copycats.utility.fabric;

import com.copycatsplus.copycats.utility.TagUtils;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public class TagUtilsImpl {
    public static TagKey<Item> getWrenchTag() {
        return TagKey.create(net.minecraft.core.registries.Registries.ITEM,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));
    }
}