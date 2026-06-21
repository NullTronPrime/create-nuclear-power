package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.item.ExampleSwordItem;
import com.nulltronprime.createnuclearpower.item.GasBucketItem;
import com.nulltronprime.createnuclearpower.item.GasTankBlockItem;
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

    public static final DeferredItem<BlockItem> CREATIVE_GAS_TANK_ITEM =
            ITEMS.registerSimpleBlockItem("creative_gas_tank", ModBlocks.CREATIVE_GAS_TANK);

    // Gas bucket items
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
}
