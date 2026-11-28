package com.copycatsplus.copycats.utility.fabric;

import com.simibubi.create.foundation.model.data.ModelData;
import com.simibubi.create.foundation.model.data.ModelProperty;

/**
 * Helpers for merging Create's own {@link ModelData} (the Fabric port's stand-in for NeoForge's).
 * <p>
 * {@link ModelProperty} is compared by identity, so properties can only be carried over by handing the
 * very same property instance to the target builder.
 */
public class ModelDataUtils {

    public static ModelData.Builder mergeData(ModelData data1, ModelData data2) {
        ModelData.Builder builder = ModelData.builder();
        copyModelData(data1, builder);
        copyModelData(data2, builder);
        return builder;
    }

    public static void copyModelData(ModelData from, ModelData.Builder to) {
        if (from == null) return;
        for (ModelProperty<?> property : from.getProperties()) {
            copyModelProperty(to, from, property);
        }
    }

    static <T> void copyModelProperty(ModelData.Builder to, ModelData from, ModelProperty<T> property) {
        to.with(property, from.get(property));
    }
}
