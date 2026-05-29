package com.nulltronprime.createnuclearpower.datagen;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class ModLanguageProvider extends LanguageProvider {

    public ModLanguageProvider(PackOutput output) {
        super(output, CreateNuclearPower.MOD_ID, "en_us");
    }

    @Override
    protected void addTranslations() {
        add("itemGroup.create_nuclear_power.example_tab", "Create Nuclear Power");

        addBlock(ModBlocks.EXAMPLE_ORE,   "Example Ore");
        addBlock(ModBlocks.EXAMPLE_BLOCK, "Example Block");
        addBlock(ModBlocks.NUCLEAR_FLUID_TANK, "Nuclear Fluid Tank");

        addItem(ModItems.EXAMPLE_GEM,     "Example Gem");
        addItem(ModItems.EXAMPLE_RAW_ORE, "Raw Example Ore");
        addItem(ModItems.EXAMPLE_SWORD,   "Example Sword");
    }
}
