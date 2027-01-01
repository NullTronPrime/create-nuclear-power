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
        addBlock(ModBlocks.TEST_HEATER, "Test Heater");
        addBlock(ModBlocks.PRECISION_BURNER, "Precision Burner");
        addBlock(ModBlocks.RELIEF_VALVE, "Relief Valve");
        addBlock(ModBlocks.DISTILLED_WATER, "Distilled Water");
        addBlock(ModBlocks.CENTRIFUGE_BASE, "Centrifuge Base");
        addBlock(ModBlocks.CENTRIFUGE_CYLINDER, "Centrifuge Cylinder");
        addBlock(ModBlocks.CENTRIFUGE_MANIFOLD, "Centrifuge Manifold");

        addItem(ModItems.EXAMPLE_GEM,     "Example Gem");
        addItem(ModItems.EXAMPLE_RAW_ORE, "Raw Example Ore");
        addItem(ModItems.EXAMPLE_SWORD,   "Example Sword");

        add("create_nuclear_power.temperature", "Vessel temperature: %s \u00B0C");
        add("create_nuclear_power.gas_temperature", "Gas temperature: %s \u00B0C");
        add("create_nuclear_power.test_heater.temperature", "Temperature in \u00B0C");
        add("create_nuclear_power.overpressure", "Overpressure, about to burst!");
        add("create_nuclear_power.precision_burner.setting", "Target temperature");
        add("create_nuclear_power.precision_burner.celsius", "\u00B0C");
        add("create_nuclear_power.precision_burner.target", "Target: %s \u00B0C");
        add("create_nuclear_power.precision_burner.fuel", "Fuel: %s x %s");
        add("create_nuclear_power.precision_burner.no_fuel", "No fuel");
        add("create_nuclear_power.precision_burner.last_fuel", "Burning its last fuel");
        add("create_nuclear_power.precision_burner.powered", "Turned off by redstone");
        add("create_nuclear_power.precision_burner.fuel_limit", "This fuel reaches %s \u00B0C at most");
        add("create_nuclear_power.precision_burner.needs_fan", "Needs a fan above %s \u00B0C");
        add("create_nuclear_power.relief_valve.setting", "Opening pressure");
        add("create_nuclear_power.relief_valve.opens", "Opens at %s kPa");
        add("create_nuclear_power.gas_tank_tooltip.empty", "Empty");
        add("create_nuclear_power.gas_tank_tooltip.gas", "Gas");
        add("create_nuclear_power.reaction_chamber", "Reaction Chamber");
        add("create_nuclear_power.reaction_chamber.empty", "Empty");
        add("create_nuclear_power.reaction_chamber.pressure", "Pressure: %s / %s kPa");
        add("create_nuclear_power.reaction_chamber.volume", "Volume: %s dm\u00B3");
        add("create_nuclear_power.reaction_chamber.solid_volume", "Solid volume: %s dm\u00B3");
        add("create_nuclear_power.reaction_chamber.headspace", "Gas space: %s dm\u00B3");
        add("create_nuclear_power.reaction_chamber.compression", "Compression: \u00D7%s");
        add("create_nuclear_power.reaction_chamber.gas", "Total fluids: %s dm\u00B3");
        add("create_nuclear_power.reaction_chamber.gas_amount", "Gas amount: %s dm\u00B3");
        add("create_nuclear_power.reaction_chamber.gas_entry", "  %s: %s dm\u00B3 at %s \u00B0C");
        add("create_nuclear_power.reaction_chamber.gases", "Gases");
        add("create_nuclear_power.reaction_chamber.liquids", "Liquids");
        add("create_nuclear_power.reaction_chamber.liquid_entry", "  %s: %s dm\u00B3");
        add("create_nuclear_power.reaction_chamber.solids", "Solids");
        add("create_nuclear_power.reaction_chamber.rates", "Reaction rates");
        add("create_nuclear_power.reaction_chamber.rate_none", "No active reactions");
        add("create_nuclear_power.reaction_chamber.rate_value",
                "%s: %s batches/tick (%s/s), ETA ~%s");
        add("create_nuclear_power.jei.reaction_chamber.time", "Time: %s (%s ticks)");
        add("create_nuclear_power.jei.reaction_chamber.temperature", "Temperature: %s K");
        add("create_nuclear_power.jei.reaction_chamber.pressure", "Pressure: %s kPa");
        add("create_nuclear_power.jei.reaction_chamber.rate", "Rate: %s batches/tick");
        add("create_nuclear_power.jei.reaction_chamber.rate_second", "Rate: %s batches/s");
        add("create_nuclear_power.jei.reaction_chamber.conditions",
                "Stoichiometric gas mix; Ea %s kJ/mol");
        add("create_nuclear_power.jei.reaction_chamber.conditions_no_gas",
                "No gaseous reactants; Ea %s kJ/mol");
        add("create_nuclear_power.jei.reaction_chamber.cap",
                "Non-gases activity 1; conc. cap 4\u00D7");
        add("create_nuclear_power.jei.reaction_chamber.pressure_inactive",
                "Pressure inactive; concentration cap 4\u00D7");
        add("create_nuclear_power.jei.reaction_chamber.temperature_tooltip",
                "Heat speeds up reactions with a high activation energy Ea, at most 64\u00D7. The effect is weaker than in reality (server config). The reference is 298.15 K. Click the value and type a number, press Enter, or use +/- and the mouse wheel.");
        add("create_nuclear_power.jei.reaction_chamber.pressure_tooltip",
                "Gaseous reactant pressure enters as (P / 101.325 kPa)^(sum of gaseous reactant orders). Non-gaseous reactants stay at activity 1 in this calculator.");
        add("create_nuclear_power.jei.reaction_chamber.pressure_inactive_tooltip",
                "This recipe has no gaseous reactants, so pressure does not affect its rate.");
        add("create_nuclear_power.jei.reaction_chamber.enthalpy",
                "\u0394H %s kJ/batch (%s)");
        add("create_nuclear_power.jei.reaction_chamber.exothermic", "exothermic");
        add("create_nuclear_power.jei.reaction_chamber.endothermic", "endothermic");
        add("create_nuclear_power.jei.reaction_chamber.gibbs",
                "\u0394G\u00B0 %s kJ/batch; T0 %s K");
        add("create_nuclear_power.jei.reaction_chamber.gibbs_no_transition",
                "\u0394G\u00B0 %s kJ/batch; T0 none");
        add("create_nuclear_power.jei.reaction_chamber.gibbs_driven",
                "\u0394G\u00B0 %s kJ/batch; externally driven");
        add("create_nuclear_power.jei.reaction_chamber.no_thermodynamics",
                "Thermodynamics: unavailable");
        add("create_nuclear_power.jei.reaction_chamber.thermodynamics_tooltip",
                "Standard-state quantities for one full recipe batch. \u0394G\u00B0 = \u0394H\u00B0 \u2212 T\u0394S\u00B0 using 298.15 K formation data; \u0394H\u00B0 and \u0394S\u00B0 are treated as constant with temperature. T0 = \u0394H\u00B0 / \u0394S\u00B0 is the standard-state zero crossing, or none when it lies below 0 K. The in-game rate also uses the chamber's actual gas partial pressures through the reaction quotient.");
        add("create_nuclear_power.jei.reaction_chamber.rate_tooltip",
                "Rate for a stoichiometric charge at the selected temperature and gas pressure. Gaseous reactants follow (P / 101.325 kPa)^(sum of their orders); non-gases are held at activity 1. Concentration acceleration is capped at 4\u00D7 and temperature scaling at 64\u00D7; pressure scaling is not capped. The what-if rate also includes the standard-state Gibbs factor; the chamber adds the actual reaction quotient. In-game, gas-reactant compression is nominal chamber volume / actual gas headspace, the chamber uses its own temperature, and each gas presses with its own temperature.");
        add("create_nuclear_power.reaction_chamber.recipe.nitrogen_dioxide", "Nitrogen Dioxide");
        add("create_nuclear_power.reaction_chamber.recipe.sulfur_trioxide", "Sulfur Trioxide");
        add("create_nuclear_power.reaction_chamber.recipe.uranium_hexafluoride", "Uranium Hexafluoride");
        add("create_nuclear_power.reaction_chamber.recipe.sulfuric_acid", "Sulfuric Acid");
        add("create_nuclear_power.reaction_chamber.recipe.nitric_acid", "Nitric Acid");
        add("create_nuclear_power.reaction_chamber.recipe.nitrogen_monoxide", "Nitrogen Monoxide");
        add("create_nuclear_power.reaction_chamber.recipe.fluorine_electrolysis", "Fluorine Electrolysis");
        add("create_nuclear_power.reaction_chamber.recipe.hydrogen_fluoride_from_fluorite",
                "Fluorite + Sulfuric Acid");
        add("create_nuclear_power.reaction_chamber.recipe.uranium_dioxide", "Uranium Dioxide");
        add("create_nuclear_power.reaction_chamber.recipe.uranium_tetrafluoride", "Uranium Tetrafluoride");
        add("create_nuclear_power.reaction_chamber.recipe.uranyl_nitrate", "Uranyl Nitrate");
        add("create_nuclear_power.reaction_chamber.recipe.uranium_trioxide", "Uranium Trioxide");
        add("create_nuclear_power.reaction_chamber.recipe.water_from_hydrogen",
                "Water from Hydrogen and Oxygen");
        add("create_nuclear_power.reaction_chamber.recipe.sulfur_trioxide_from_nitrogen_dioxide",
                "Sulfur Trioxide from Nitrogen Dioxide");
        add("create_nuclear_power.reaction_chamber.recipe.ammonia_synthesis", "Ammonia Synthesis");
        add("create_nuclear_power.reaction_chamber.recipe.nitrogen_monoxide_from_elements",
                "Nitrogen Monoxide from Elements");
        add("create_nuclear_power.reaction_chamber.recipe.sulfur_dioxide_from_sulfur_trioxide",
                "Sulfur Dioxide from Sulfur Trioxide");

        add("fluid.create_nuclear_power.fluorine_gas", "Fluorine Gas");
        add("fluid.create_nuclear_power.hydrogen_gas", "Hydrogen Gas");
        add("fluid.create_nuclear_power.nitrogen_gas", "Nitrogen Gas");
        add("fluid.create_nuclear_power.nitrogen_dioxide_gas", "Nitrogen Dioxide");
        add("fluid.create_nuclear_power.uranium_hexafluoride_gas", "Uranium Hexafluoride Gas");
        add("fluid.create_nuclear_power.helium_gas", "Helium Gas");
        add("fluid.create_nuclear_power.ammonia_gas", "Ammonia Gas");
        add("fluid.create_nuclear_power.nitrogen_monoxide_gas", "Nitrogen Monoxide Gas");
        add("fluid.create_nuclear_power.oxygen_gas", "Oxygen Gas");
        add("fluid.create_nuclear_power.hydrogen_fluoride_gas", "Hydrogen Fluoride Gas");
        add("fluid.create_nuclear_power.sulfur_dioxide_gas", "Sulfur Dioxide Gas");
        add("fluid.create_nuclear_power.sulfur_trioxide_gas", "Sulfur Trioxide Gas");
        add("fluid.create_nuclear_power.sulfuric_acid", "Sulfuric Acid");
        add("fluid.create_nuclear_power.nitric_acid", "Nitric Acid");
        add("fluid.create_nuclear_power.distilled_water", "Distilled Water");
        add("fluid.create_nuclear_power.water_vapor_gas", "Water Vapor");
        add("fluid.create_nuclear_power.distilled_water_gas", "Distilled Water Vapor");
        add("fluid.create_nuclear_power.sulfuric_acid_gas", "Sulfuric Acid Vapor");
        add("fluid.create_nuclear_power.nitric_acid_gas", "Nitric Acid Vapor");
        add("fluid.create_nuclear_power.lava_gas", "Lava Gas");
        add("fluid.create_nuclear_power.liquid_fluorine", "Liquid Fluorine");
        add("fluid.create_nuclear_power.liquid_hydrogen", "Liquid Hydrogen");
        add("fluid.create_nuclear_power.liquid_nitrogen", "Liquid Nitrogen");
        add("fluid.create_nuclear_power.liquid_nitrogen_dioxide", "Liquid Nitrogen Dioxide");
        add("fluid.create_nuclear_power.liquid_uranium_hexafluoride", "Liquid Uranium Hexafluoride");
        add("fluid.create_nuclear_power.liquid_helium", "Liquid Helium");
        add("fluid.create_nuclear_power.liquid_ammonia", "Liquid Ammonia");
        add("fluid.create_nuclear_power.liquid_nitrogen_monoxide", "Liquid Nitrogen Monoxide");
        add("fluid.create_nuclear_power.liquid_oxygen", "Liquid Oxygen");
        add("fluid.create_nuclear_power.liquid_hydrogen_fluoride", "Liquid Hydrogen Fluoride");
        add("fluid.create_nuclear_power.liquid_sulfur_dioxide", "Liquid Sulfur Dioxide");
        add("fluid.create_nuclear_power.liquid_sulfur_trioxide", "Liquid Sulfur Trioxide");
        add("create_nuclear_power.jei.phase_change", "Phase Change");
        add("create_nuclear_power.jei.phase.vaporizes", "Vaporizes at %s °C at 2 kPa");
        add("create_nuclear_power.jei.phase.condenses", "Condenses below %s °C at 2 kPa");
        add("create_nuclear_power.jei.freezing", "Freezing");
        add("create_nuclear_power.jei.phase.freezes", "Freezes at or below %s °C");
        add("create_nuclear_power.jei.melting", "Melting");
        add("create_nuclear_power.jei.phase.melts", "Melts above %s °C");

        add("fluid.create_nuclear_power.gas", "Gas");

        addItem(ModItems.FLUORINE_GAS_BUCKET, "Fluorine Gas Bucket");
        addItem(ModItems.HYDROGEN_GAS_BUCKET, "Hydrogen Gas Bucket");
        addItem(ModItems.NITROGEN_GAS_BUCKET, "Nitrogen Gas Bucket");
        addItem(ModItems.NITROGEN_DIOXIDE_GAS_BUCKET, "Nitrogen Dioxide Gas Bucket");
        addItem(ModItems.URANIUM_HEXAFLUORIDE_GAS_BUCKET, "Uranium Hexafluoride Gas Bucket");
        addItem(ModItems.HELIUM_GAS_BUCKET, "Helium Gas Bucket");
        addItem(ModItems.AMMONIA_GAS_BUCKET, "Ammonia Gas Bucket");
        addItem(ModItems.NITROGEN_MONOXIDE_GAS_BUCKET, "Nitrogen Monoxide Gas Bucket");
        addItem(ModItems.OXYGEN_GAS_BUCKET, "Oxygen Gas Bucket");
        addItem(ModItems.HYDROGEN_FLUORIDE_GAS_BUCKET, "Hydrogen Fluoride Gas Bucket");
        addItem(ModItems.SULFUR_DIOXIDE_GAS_BUCKET, "Sulfur Dioxide Gas Bucket");
        addItem(ModItems.SULFUR_TRIOXIDE_GAS_BUCKET, "Sulfur Trioxide Gas Bucket");
        addItem(ModItems.SULFURIC_ACID_BUCKET, "Sulfuric Acid Bucket");
        addItem(ModItems.NITRIC_ACID_BUCKET, "Nitric Acid Bucket");
        addItem(ModItems.DISTILLED_WATER_BUCKET, "Distilled Water Bucket");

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
