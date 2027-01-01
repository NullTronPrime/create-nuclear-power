package com.nulltronprime.createnuclearpower.datagen;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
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
    }
}
