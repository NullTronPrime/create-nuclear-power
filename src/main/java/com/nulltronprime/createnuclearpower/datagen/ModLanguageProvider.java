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
        add("itemGroup.create_nuclear_power.example_tab", "Create: Gasworks");

        addBlock(ModBlocks.EXAMPLE_ORE,   "Example Ore");
        addBlock(ModBlocks.EXAMPLE_BLOCK, "Example Block");
        addBlock(ModBlocks.GAS_TANK, "Gas Tank");
        addBlock(ModBlocks.GAS_PIPE, "Gas Pipe");
        addBlock(ModBlocks.GAS_PUMP, "Gas Pump");
        addBlock(ModBlocks.CREATIVE_GAS_TANK, "Creative Gas Tank");
        addBlock(ModBlocks.REACTION_CHAMBER, "Reaction Chamber");

        addItem(ModItems.EXAMPLE_GEM,     "Example Gem");
        addItem(ModItems.EXAMPLE_RAW_ORE, "Raw Example Ore");
        addItem(ModItems.EXAMPLE_SWORD,   "Example Sword");

        add("create_nuclear_power.gas_tank_tooltip.empty", "Empty");
        add("create_nuclear_power.gas_tank_tooltip.gas", "Gas");
        add("create_nuclear_power.reaction_chamber", "Reaction Chamber");
        add("create_nuclear_power.reaction_chamber.empty", "Empty");

        add("fluid.create_nuclear_power.fluorine_gas", "Fluorine Gas");
        add("fluid.create_nuclear_power.hydrogen_gas", "Hydrogen Gas");
        add("fluid.create_nuclear_power.nitrogen_gas", "Nitrogen Gas");
        add("fluid.create_nuclear_power.nitrogen_dioxide_gas", "Nitrogen Dioxide");

        add("fluid.create_nuclear_power.gas", "Gas");

        addItem(ModItems.FLUORINE_GAS_BUCKET, "Fluorine Gas Bucket");
        addItem(ModItems.HYDROGEN_GAS_BUCKET, "Hydrogen Gas Bucket");
        addItem(ModItems.NITROGEN_GAS_BUCKET, "Nitrogen Gas Bucket");
        addItem(ModItems.NITROGEN_DIOXIDE_GAS_BUCKET, "Nitrogen Dioxide Gas Bucket");
    }
}
