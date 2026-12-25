package com.nulltronprime.createnuclearpower.client;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.AndesiteCentrifugeBlock;
import com.nulltronprime.createnuclearpower.block.AndesiteCentrifugeBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public class AndesiteCentrifugeRenderer extends GeoBlockRenderer<AndesiteCentrifugeBlockEntity> {

    public AndesiteCentrifugeRenderer(BlockEntityRendererProvider.Context context) {
        super(new DefaultedBlockGeoModel<>(ResourceLocation.fromNamespaceAndPath(
                CreateNuclearPower.MOD_ID, "andesite_centrifuge_moving")));
    }

    @Override
    public AABB getRenderBoundingBox(AndesiteCentrifugeBlockEntity centrifuge) {
        BlockPos pos = centrifuge.getBlockPos();
        BlockPos body = pos.relative(centrifuge.getBlockState().getValue(AndesiteCentrifugeBlock.HORIZONTAL_FACING).getClockWise());
        return AABB.encapsulatingFullBlocks(pos, body.above(2)).inflate(0.5);
    }
}
