package com.copycatsplus.copycats.datagen.fabric;

import com.copycatsplus.copycats.Copycats;
import com.copycatsplus.copycats.datagen.CCDatagen;
import com.simibubi.create.foundation.data.modelgen.ExistingFileHelper;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

public class CCDatagenImpl extends CCDatagen implements DataGeneratorEntrypoint {

    @Override
    public void onInitializeDataGenerator(FabricDataGenerator generator) {
        addExtraRegistrateData();

        FabricDataGenerator.Pack pack = generator.createPack();
        Copycats.gatherData(pack, null);
    }
}
