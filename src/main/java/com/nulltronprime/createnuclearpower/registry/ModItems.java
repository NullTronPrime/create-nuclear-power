package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.item.ExampleSwordItem;
import com.nulltronprime.createnuclearpower.item.NuclearTankBlockItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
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

    public static final DeferredItem<NuclearTankBlockItem> NUCLEAR_FLUID_TANK_ITEM =
            ITEMS.register("nuclear_fluid_tank",
                    () -> new NuclearTankBlockItem(new Item.Properties()));

    public static final DeferredItem<BlockItem> NUCLEAR_FLUID_PIPE_ITEM =
            ITEMS.registerSimpleBlockItem("nuclear_fluid_pipe", ModBlocks.NUCLEAR_FLUID_PIPE);

    public static final DeferredItem<BlockItem> NUCLEAR_PUMP_ITEM =
            ITEMS.registerSimpleBlockItem("nuclear_pump", ModBlocks.NUCLEAR_PUMP);
}
