package com.nulltronprime.createnuclearpower.registry;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.CreativeGasTankBlock;
import com.nulltronprime.createnuclearpower.block.ExampleBlock;
import com.nulltronprime.createnuclearpower.block.GasPipeBlock;
import com.nulltronprime.createnuclearpower.block.GasTankBlock;
import com.nulltronprime.createnuclearpower.block.GasPumpBlock;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(CreateNuclearPower.MOD_ID);

    public static final DeferredBlock<Block> EXAMPLE_ORE = BLOCKS.registerSimpleBlock(
            "example_ore",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .requiresCorrectToolForDrops()
                    .strength(3.0f, 3.0f)
                    .sound(SoundType.STONE)
    );

    public static final DeferredBlock<ExampleBlock> EXAMPLE_BLOCK = BLOCKS.register(
            "example_block",
            () -> new ExampleBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .requiresCorrectToolForDrops()
                            .strength(5.0f, 6.0f)
                            .sound(SoundType.METAL)
            )
    );

    public static final DeferredBlock<GasTankBlock> GAS_TANK = BLOCKS.register(
            "gas_tank",
            () -> new GasTankBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(5.0f, 6.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final DeferredBlock<GasPipeBlock> GAS_PIPE = BLOCKS.register(
            "gas_pipe",
            () -> new GasPipeBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(5.0f, 6.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final DeferredBlock<GasPumpBlock> GAS_PUMP = BLOCKS.register(
            "gas_pump",
            () -> new GasPumpBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(5.0f, 6.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final DeferredBlock<CreativeGasTankBlock> CREATIVE_GAS_TANK = BLOCKS.register(
            "creative_gas_tank",
            () -> new CreativeGasTankBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(5.0f, 6.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );

    public static final DeferredBlock<ReactionChamberBlock> REACTION_CHAMBER = BLOCKS.register(
            "reaction_chamber",
            () -> new ReactionChamberBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(5.0f, 6.0f)
                            .sound(SoundType.METAL)
                            .noOcclusion()
            )
    );
}
