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
        addBlock(ModBlocks.ANDESITE_CENTRIFUGE, "Andesite Centrifuge");
        addBlock(ModBlocks.CREATIVE_GAS_TANK, "Creative Gas Tank");
        addBlock(ModBlocks.REACTION_CHAMBER, "Reaction Chamber");
        addBlock(ModBlocks.CENTRIFUGE_BASE, "Centrifuge Base");
        addBlock(ModBlocks.CENTRIFUGE_CYLINDER, "Centrifuge Cylinder");
        addBlock(ModBlocks.CENTRIFUGE_MANIFOLD, "Centrifuge Manifold");

        addItem(ModItems.EXAMPLE_GEM,     "Example Gem");
        addItem(ModItems.EXAMPLE_RAW_ORE, "Raw Example Ore");
        addItem(ModItems.EXAMPLE_SWORD,   "Example Sword");

        add("create_nuclear_power.gas_tank_tooltip.empty", "Empty");
        add("create_nuclear_power.gas_tank_tooltip.gas", "Gas");
        add("create_nuclear_power.reaction_chamber", "Reaction Chamber");
        add("create_nuclear_power.reaction_chamber.empty", "Empty");
        add("create_nuclear_power.reaction_chamber.pressure", "Pressure: %s / %s kPa");
        add("create_nuclear_power.reaction_chamber.volume", "Volume: %s dm\u00B3");
        add("create_nuclear_power.reaction_chamber.gas", "Gas: %s / %s dm\u00B3");
        add("create_nuclear_power.reaction_chamber.reacting", "Reacting: %s (%s%%)");

        add("fluid.create_nuclear_power.fluorine_gas", "Fluorine Gas");
        add("fluid.create_nuclear_power.hydrogen_gas", "Hydrogen Gas");
        add("fluid.create_nuclear_power.nitrogen_gas", "Nitrogen Gas");
        add("fluid.create_nuclear_power.nitrogen_dioxide_gas", "Nitrogen Dioxide");
        add("fluid.create_nuclear_power.uranium_hexafluoride_gas", "Uranium Hexafluoride Gas");

        add("fluid.create_nuclear_power.gas", "Gas");

        addItem(ModItems.FLUORINE_GAS_BUCKET, "Fluorine Gas Bucket");
        addItem(ModItems.HYDROGEN_GAS_BUCKET, "Hydrogen Gas Bucket");
        addItem(ModItems.NITROGEN_GAS_BUCKET, "Nitrogen Gas Bucket");
        addItem(ModItems.NITROGEN_DIOXIDE_GAS_BUCKET, "Nitrogen Dioxide Gas Bucket");
        addItem(ModItems.URANIUM_HEXAFLUORIDE_GAS_BUCKET, "Uranium Hexafluoride Gas Bucket");

        addItem(ModItems.ZIRCONIUM_SILICATE_DUST, "Zirconium Silicate Dust");
        addItem(ModItems.CADMIUM_DUST, "Cadmium Dust");
        addItem(ModItems.CALCIUM_FLUORIDE_DUST, "Calcium Fluoride Dust");
        addItem(ModItems.CALCIUM_SULFATE_DUST, "Calcium Sulfate Dust");
        addItem(ModItems.CRUSHED_INDIUM, "Crushed Indium");
        addItem(ModItems.LITHIUM_NITRATE, "Lithium Nitrate");
        addItem(ModItems.URANIUM_DIOXIDE_POWDER, "Uranium Dioxide Powder");
        addItem(ModItems.URANIUM_TETRAFLUORIDE_POWDER, "Uranium Tetrafluoride Powder");
        addItem(ModItems.URANIUM_TRIOXIDE_POWDER, "Uranium Trioxide Powder");
        addItem(ModItems.URANYL_NITRATE, "Uranyl Nitrate");
    }
}
