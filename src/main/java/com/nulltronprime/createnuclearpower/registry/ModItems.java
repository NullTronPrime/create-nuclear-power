package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.item.ExampleSwordItem;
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
}
