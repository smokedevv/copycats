package com.copycatsplus.copycats.datagen.fabric;

import com.copycatsplus.copycats.datagen.recipes.CCStandardRecipes;
import com.simibubi.create.foundation.data.modelgen.ExistingFileHelper;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

public class CCDatagenImpl implements DataGeneratorEntrypoint {

    @Override
    public void onInitializeDataGenerator(FabricDataGenerator generator) {
        // The Create Fabric fork ships a reduced Registrate whose addDataGenerator is a no-op, so
        // the blockstates, models, lang entries, loot tables and tags are not generated here. Those
        // files are shipped as static resources in "src/main/resources" instead, and only the
        // recipes, which carry the Fabric resource conditions, are generated.
        FabricDataGenerator.Pack pack = generator.createPack();
        // The registry dependent factory hands the provider the registries of the running data
        // generation, which the recipe provider needs to write its recipes.
        pack.addProvider((output, registries) -> new CCStandardRecipes(output, registries));
    }
}
