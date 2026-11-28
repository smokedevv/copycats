package com.copycatsplus.copycats.fabric;

import com.copycatsplus.copycats.CCBlocks;
import com.copycatsplus.copycats.CCCreativeTabs;
import com.copycatsplus.copycats.Copycats;
import com.copycatsplus.copycats.config.FeatureToggle;
import com.tterrag.registrate.util.entry.ItemProviderEntry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class CCCreativeTabsImpl extends CCCreativeTabs {

    public static CreativeModeTab MAIN_TAB;
    public static CreativeModeTab FUNCTIONAL_TAB;
    public static ResourceKey<CreativeModeTab> MAIN_TAB_KEY;
    public static ResourceKey<CreativeModeTab> FUNCTIONAL_TAB_KEY;

    private static final Logger LOGGER = LoggerFactory.getLogger("Copycats+ Creative Tabs");

    public static void setCreativeTab() {
        // Fabric doesn't need Registrate tab setting like NeoForge
    }

    public static void register() {
        LOGGER.info("Registering Copycats creative tabs on Fabric...");

        // Register creative tabs directly with vanilla registry on Fabric
        MAIN_TAB = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(Component.translatable("itemGroup.copycats.main"))
                .icon(CCBlocks.COPYCAT_SLAB::asStack)
                .displayItems((params, output) -> {
                    for (ItemProviderEntry<?, ?> entry : DECORATIVE) {
                        if (FeatureToggle.isEnabled(entry.getId())) {
                            output.accept(entry.asItem());
                        }
                    }
                })
                .build();

        FUNCTIONAL_TAB = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(Component.translatable("itemGroup.copycats.functional"))
                .icon(CCBlocks.COPYCAT_COGWHEEL::asStack)
                .displayItems((params, output) -> {
                    for (ItemProviderEntry<?, ?> entry : FUNCTIONAL) {
                        if (FeatureToggle.isEnabled(entry.getId())) {
                            output.accept(entry.asItem());
                        }
                    }
                })
                .build();

        MAIN_TAB_KEY = Registry.registerForHolder(BuiltInRegistries.CREATIVE_MODE_TAB,
                ResourceLocation.fromNamespaceAndPath(Copycats.MODID, "main"), MAIN_TAB).key();
        FUNCTIONAL_TAB_KEY = Registry.registerForHolder(BuiltInRegistries.CREATIVE_MODE_TAB,
                ResourceLocation.fromNamespaceAndPath(Copycats.MODID, "functional"), FUNCTIONAL_TAB).key();

        LOGGER.info("Registered Copycats creative tabs: MAIN_TAB={}, FUNCTIONAL_TAB={}",
            MAIN_TAB_KEY, FUNCTIONAL_TAB_KEY);
    }

    // Search tab filtering - remove disabled items from search tab
    public static void modifySearchTabEntries(net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent component) {
        // This is handled differently on Fabric - we filter in displayItems lambda
    }

    public static CreativeModeTab getBaseTab() {
        return MAIN_TAB;
    }

    public static ResourceKey<CreativeModeTab> getBaseTabKey() {
        return MAIN_TAB_KEY;
    }

    public static CreativeModeTab getFunctionalTab() {
        return FUNCTIONAL_TAB;
    }

    public static ResourceKey<CreativeModeTab> getFunctionalTabKey() {
        return FUNCTIONAL_TAB_KEY;
    }

}
