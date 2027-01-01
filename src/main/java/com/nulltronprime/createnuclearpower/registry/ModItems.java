package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.item.ExampleSwordItem;
import com.nulltronprime.createnuclearpower.item.GasBucketItem;
import com.nulltronprime.createnuclearpower.item.GasTankBlockItem;
import com.nulltronprime.createnuclearpower.item.PlaceableFluidBucketItem;
import com.nulltronprime.createnuclearpower.item.ReactionChamberBlockItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tiers;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(CreateNuclearPower.MOD_ID);

    public static final DeferredItem<BlockItem> EXAMPLE_ORE_ITEM =
            ITEMS.registerSimpleBlockItem("example_ore", ModBlocks.EXAMPLE_ORE);

    public static final DeferredItem<BlockItem> EXAMPLE_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem("example_block", ModBlocks.EXAMPLE_BLOCK);

    public static final DeferredItem<BlockItem> TEST_HEATER_ITEM =
            ITEMS.registerSimpleBlockItem("test_heater", ModBlocks.TEST_HEATER);

    public static final DeferredItem<BlockItem> PRECISION_BURNER_ITEM =
            ITEMS.registerSimpleBlockItem("precision_burner", ModBlocks.PRECISION_BURNER);

    public static final DeferredItem<BlockItem> RELIEF_VALVE_ITEM =
            ITEMS.registerSimpleBlockItem("relief_valve", ModBlocks.RELIEF_VALVE);

    public static final DeferredItem<Item> EXAMPLE_GEM = ITEMS.registerSimpleItem(
            "example_gem",
            new Item.Properties()
                    .stacksTo(64)
    );

    public static final DeferredItem<Item> EXAMPLE_RAW_ORE = ITEMS.registerSimpleItem(
            "example_raw_ore",
            new Item.Properties()
                    .stacksTo(64)
    );

    public static final DeferredItem<ExampleSwordItem> EXAMPLE_SWORD =
            ITEMS.register("example_sword",
                    () -> new ExampleSwordItem(
                            Tiers.DIAMOND,
                            new Item.Properties()
                    )
            );

    public static final DeferredItem<GasTankBlockItem> GAS_TANK_ITEM =
            ITEMS.register("gas_tank",
                    () -> new GasTankBlockItem(new Item.Properties()));

    public static final DeferredItem<BlockItem> GAS_PIPE_ITEM =
            ITEMS.registerSimpleBlockItem("gas_pipe", ModBlocks.GAS_PIPE);

    public static final DeferredItem<BlockItem> GAS_PUMP_ITEM =
            ITEMS.registerSimpleBlockItem("gas_pump", ModBlocks.GAS_PUMP);

    public static final DeferredItem<BlockItem> ANDESITE_CENTRIFUGE_ITEM =
            ITEMS.registerSimpleBlockItem("andesite_centrifuge", ModBlocks.ANDESITE_CENTRIFUGE);

    public static final DeferredItem<BlockItem> CREATIVE_GAS_TANK_ITEM =
            ITEMS.registerSimpleBlockItem("creative_gas_tank", ModBlocks.CREATIVE_GAS_TANK);

    public static final DeferredItem<ReactionChamberBlockItem> REACTION_CHAMBER_ITEM =
            ITEMS.register("reaction_chamber",
                    () -> new ReactionChamberBlockItem(new Item.Properties()));

    public static final DeferredItem<BlockItem> CENTRIFUGE_BASE_ITEM =
            ITEMS.registerSimpleBlockItem("centrifuge_base", ModBlocks.CENTRIFUGE_BASE);

    public static final DeferredItem<BlockItem> CENTRIFUGE_CYLINDER_ITEM =
            ITEMS.registerSimpleBlockItem("centrifuge_cylinder", ModBlocks.CENTRIFUGE_CYLINDER);

    public static final DeferredItem<BlockItem> CENTRIFUGE_MANIFOLD_ITEM =
            ITEMS.registerSimpleBlockItem("centrifuge_manifold", ModBlocks.CENTRIFUGE_MANIFOLD);

    public static final DeferredItem<GasBucketItem> FLUORINE_GAS_BUCKET =
            ITEMS.register("fluorine_gas_bucket",
                    () -> new GasBucketItem(ModFluids.FLUORINE_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> HYDROGEN_GAS_BUCKET =
            ITEMS.register("hydrogen_gas_bucket",
                    () -> new GasBucketItem(ModFluids.HYDROGEN_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> NITROGEN_GAS_BUCKET =
            ITEMS.register("nitrogen_gas_bucket",
                    () -> new GasBucketItem(ModFluids.NITROGEN_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> NITROGEN_DIOXIDE_GAS_BUCKET =
            ITEMS.register("nitrogen_dioxide_gas_bucket",
                    () -> new GasBucketItem(ModFluids.NITROGEN_DIOXIDE_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> URANIUM_HEXAFLUORIDE_GAS_BUCKET =
            ITEMS.register("uranium_hexafluoride_gas_bucket",
                    () -> new GasBucketItem(ModFluids.URANIUM_HEXAFLUORIDE_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> HELIUM_GAS_BUCKET =
            ITEMS.register("helium_gas_bucket",
                    () -> new GasBucketItem(ModFluids.HELIUM_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> AMMONIA_GAS_BUCKET =
            ITEMS.register("ammonia_gas_bucket",
                    () -> new GasBucketItem(ModFluids.AMMONIA_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> NITROGEN_MONOXIDE_GAS_BUCKET =
            ITEMS.register("nitrogen_monoxide_gas_bucket",
                    () -> new GasBucketItem(ModFluids.NITROGEN_MONOXIDE_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> OXYGEN_GAS_BUCKET =
            ITEMS.register("oxygen_gas_bucket",
                    () -> new GasBucketItem(ModFluids.OXYGEN_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> HYDROGEN_FLUORIDE_GAS_BUCKET =
            ITEMS.register("hydrogen_fluoride_gas_bucket",
                    () -> new GasBucketItem(ModFluids.HYDROGEN_FLUORIDE_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> SULFUR_DIOXIDE_GAS_BUCKET =
            ITEMS.register("sulfur_dioxide_gas_bucket",
                    () -> new GasBucketItem(ModFluids.SULFUR_DIOXIDE_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> SULFUR_TRIOXIDE_GAS_BUCKET =
            ITEMS.register("sulfur_trioxide_gas_bucket",
                    () -> new GasBucketItem(ModFluids.SULFUR_TRIOXIDE_GAS.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> SULFURIC_ACID_BUCKET =
            ITEMS.register("sulfuric_acid_bucket",
                    () -> new GasBucketItem(ModFluids.SULFURIC_ACID.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<GasBucketItem> NITRIC_ACID_BUCKET =
            ITEMS.register("nitric_acid_bucket",
                    () -> new GasBucketItem(ModFluids.NITRIC_ACID.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<PlaceableFluidBucketItem> DISTILLED_WATER_BUCKET =
            ITEMS.register("distilled_water_bucket",
                    () -> new PlaceableFluidBucketItem(ModFluids.DISTILLED_WATER.get(),
                            new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredItem<Item> ZIRCONIUM_SILICATE_DUST = ITEMS.registerSimpleItem(
            "zirconium_silicate_dust",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> CADMIUM_DUST = ITEMS.registerSimpleItem(
            "cadmium_dust",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> CALCIUM_FLUORIDE_DUST = ITEMS.registerSimpleItem(
            "calcium_fluoride_dust",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> CALCIUM_SULFATE_DUST = ITEMS.registerSimpleItem(
            "calcium_sulfate_dust",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> CRUSHED_INDIUM = ITEMS.registerSimpleItem(
            "crushed_indium",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> LITHIUM_NITRATE = ITEMS.registerSimpleItem(
            "lithium_nitrate",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> URANIUM_DIOXIDE_POWDER = ITEMS.registerSimpleItem(
            "uranium_dioxide_powder",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> URANIUM_TETRAFLUORIDE_POWDER = ITEMS.registerSimpleItem(
            "uranium_tetrafluoride_powder",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> URANIUM_TRIOXIDE_POWDER = ITEMS.registerSimpleItem(
            "uranium_trioxide_powder",
            new Item.Properties().stacksTo(64)
    );

    public static final DeferredItem<Item> URANYL_NITRATE = ITEMS.registerSimpleItem(
            "uranyl_nitrate",
            new Item.Properties().stacksTo(64)
    );
}
