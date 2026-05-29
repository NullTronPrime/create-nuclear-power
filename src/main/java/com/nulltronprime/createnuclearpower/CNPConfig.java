package com.nulltronprime.createnuclearpower;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public class CNPConfig {

    public static final ModConfigSpec SPEC;
    public static final CNPConfig INSTANCE;

    static {
        Pair<CNPConfig, ModConfigSpec> specPair = new ModConfigSpec.Builder()
                .configure(CNPConfig::new);
        INSTANCE = specPair.getLeft();
        SPEC = specPair.getRight();
    }

    public final ModConfigSpec.BooleanValue enableExampleFeature;
    public final ModConfigSpec.IntValue exampleItemDropChance;

    CNPConfig(ModConfigSpec.Builder builder) {
        builder.comment("Create Nuclear Power Configuration").push("general");

        enableExampleFeature = builder
                .comment("Enable the example feature (default: true)")
                .define("enableExampleFeature", true);

        exampleItemDropChance = builder
                .comment("Drop chance out of 100 for the example item (default: 10)")
                .defineInRange("exampleItemDropChance", 10, 0, 100);

        builder.pop();
    }
}
