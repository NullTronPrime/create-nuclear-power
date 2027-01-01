package com.nulltronprime.createnuclearpower;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public class CNPConfig {

    public static final ModConfigSpec SPEC;
    public static final CNPConfig INSTANCE;
    public static final ModConfigSpec SERVER_SPEC;
    public static final Server SERVER;

    static {
        Pair<CNPConfig, ModConfigSpec> specPair = new ModConfigSpec.Builder()
                .configure(CNPConfig::new);
        INSTANCE = specPair.getLeft();
        SPEC = specPair.getRight();

        Pair<Server, ModConfigSpec> serverPair = new ModConfigSpec.Builder().configure(Server::new);
        SERVER = serverPair.getLeft();
        SERVER_SPEC = serverPair.getRight();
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

    public static class Server {

        public final ModConfigSpec.DoubleValue activationEnergyScale;
        public final ModConfigSpec.DoubleValue reactionHeatPerKj;
        public final ModConfigSpec.IntValue burnerCelsiusWithoutFan;

        Server(ModConfigSpec.Builder builder) {
            builder.push("reactions");

            activationEnergyScale = builder
                    .comment("How strongly temperature changes reaction speed. 1 is the real strength, 0 turns it off (default: 0.15)")
                    .defineInRange("activationEnergyScale", 0.15, 0.0, 1.0);

            reactionHeatPerKj = builder
                    .comment("Heat units a reaction gives off or takes in for each kJ of its reaction heat. 0 turns it off (default: 1)")
                    .defineInRange("reactionHeatPerKj", 1.0, 0.0, 1000.0);

            builder.pop().push("heating");

            burnerCelsiusWithoutFan = builder
                    .comment("Hottest temperature in Celsius a precision burner reaches without a fan blowing at it (default: 800)")
                    .defineInRange("burnerCelsiusWithoutFan", 800, 50, 1400);

            builder.pop();
        }
    }
}
