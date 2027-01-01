package com.nulltronprime.createnuclearpower.datagen;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.PrecisionBurnerBlock;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.minecraft.data.PackOutput;

public class ModBlockStateProvider extends BlockStateProvider {

    public ModBlockStateProvider(PackOutput output, ExistingFileHelper fileHelper) {
        super(output, CreateNuclearPower.MOD_ID, fileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        simpleBlock(ModBlocks.EXAMPLE_ORE.get());
        simpleBlock(ModBlocks.EXAMPLE_BLOCK.get());
        simpleBlockWithItem(ModBlocks.TEST_HEATER.get(),
                models().cubeAll("test_heater", mcLoc("block/gray_concrete")));
        registerPrecisionBurner();
        registerReliefValve();
    }

    private void registerPrecisionBurner() {
        ModelFile off = burner("precision_burner", "block/blast_furnace_front");
        ModelFile lit = burner("precision_burner_lit", "block/blast_furnace_front_on");
        getVariantBuilder(ModBlocks.PRECISION_BURNER.get()).forAllStatesExcept(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(PrecisionBurnerBlock.LIT) ? lit : off).build(), PrecisionBurnerBlock.POWERED);
        simpleBlockItem(ModBlocks.PRECISION_BURNER.get(), off);
    }

    private ModelFile burner(String name, String side) {
        return models().cubeBottomTop(name, mcLoc(side), mcLoc("block/blast_furnace_top"),
                mcLoc("block/blast_furnace_top"));
    }

    private void registerReliefValve() {
        ModelFile valve = models().withExistingParent("relief_valve", mcLoc("block/block"))
                .texture("body", mcLoc("block/iron_block"))
                .texture("neck", mcLoc("block/copper_block"))
                .texture("particle", mcLoc("block/iron_block"))
                .element().from(3, 0, 3).to(13, 12, 13).allFaces((side, face) -> face.texture("#body")).end()
                .element().from(5, 12, 5).to(11, 16, 11).allFaces((side, face) -> face.texture("#neck")).end();
        directionalBlock(ModBlocks.RELIEF_VALVE.get(), valve);
        simpleBlockItem(ModBlocks.RELIEF_VALVE.get(), valve);
    }
}
