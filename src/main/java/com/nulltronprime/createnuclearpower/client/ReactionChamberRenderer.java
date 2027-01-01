package com.nulltronprime.createnuclearpower.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

public class ReactionChamberRenderer extends SafeBlockEntityRenderer<ReactionChamberBlockEntity> {

    private static final ResourceLocation DUST_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, "block/dust_bed");
    private static final float TEXTURE_TILE = 0.5f;

    public ReactionChamberRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(ReactionChamberBlockEntity be, float partialTicks, PoseStack ms,
                              MultiBufferSource buffer, int light, int overlay) {
        if (!be.isController() || !be.hasWindow())
            return;

        List<FluidStack> fluids = new ArrayList<>(be.getFluidContents());
        List<ItemStack> solids = be.getMergedSolids();
        if (fluids.isEmpty() && solids.isEmpty())
            return;

        List<FluidStack> liquids = new ArrayList<>();
        List<FluidStack> gases = new ArrayList<>();
        long liquidMb = 0;
        long gasMb = 0;
        for (FluidStack fluid : fluids) {
            if (isGas(fluid)) {
                gases.add(fluid);
                gasMb += fluid.getAmount();
            } else {
                liquids.add(fluid);
                liquidMb += fluid.getAmount();
            }
        }

        float capHeight = 1 / 4f;
        float tankHullWidth = 1 / 16f + 1 / 128f;
        float xMin = tankHullWidth;
        float xMax = xMin + be.getWidth() - 2 * tankHullWidth;
        float zMin = tankHullWidth;
        float zMax = zMin + be.getWidth() - 2 * tankHullWidth;
        float yBottom = capHeight;
        float yTop = be.getHeight() - capHeight;
        float totalHeight = yTop - yBottom;
        int capacity = be.getCapacityMb();
        if (capacity <= 0 || totalHeight <= 0)
            return;

        CNPRenderHooks.gasTankPressure = be.getMaxPressure();
        CNPRenderHooks.gasTankMaxPressure = be.getMaxPressure();

        ms.pushPose();

        long totalSolidCount = be.getSolidItemCount();
        float solidFraction = Math.min(1f, be.getSolidVolumeMb() / (float) capacity);
        float totalBedHeight = totalHeight * solidFraction;
        float bedTop = yBottom;
        if (totalSolidCount > 0L) {
            for (ItemStack solid : solids) {
                float height = totalBedHeight * (solid.getCount() / (float) totalSolidCount);
                if (height <= 0f)
                    continue;
                renderBed(ms, buffer, light, overlay, solid, xMin, xMax, zMin, zMax, bedTop, height);
                bedTop += height;
            }
        }

        float fluidHeight = yTop - bedTop;
        if (fluidHeight > 0) {
            float liquidFraction = Math.min(1f, liquidMb / (float) capacity);
            float liquidTop = Math.min(yTop, bedTop + totalHeight * liquidFraction);
            float currentY = bedTop;
            for (FluidStack liquid : liquids) {
                float nextY = Math.min(liquidTop,
                        currentY + totalHeight * (liquid.getAmount() / (float) capacity));
                if (nextY > currentY) {
                    NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(liquid.copy(), xMin, currentY, zMin,
                            xMax, nextY, zMax, buffer, ms, light, false, true);
                }
                currentY = nextY;
            }

            if (gasMb > 0 && liquidTop < yTop) {
                float gasSpace = yTop - liquidTop;
                currentY = liquidTop;
                for (FluidStack gas : gases) {
                    float gasLayer = gasSpace * (gas.getAmount() / (float) gasMb);
                    float nextY = Math.min(yTop, currentY + gasLayer);
                    if (nextY > currentY) {
                        NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(gas.copy(), xMin, currentY, zMin,
                                xMax, nextY, zMax, buffer, ms, light, false, true);
                    }
                    currentY = nextY;
                }
            }
        }
        ms.popPose();

        CNPRenderHooks.gasTankPressure = 0f;
    }

    private static void renderBed(PoseStack ms, MultiBufferSource buffer, int light, int overlay,
                                  ItemStack stack, float xMin, float xMax, float zMin, float zMax,
                                  float yBottom, float height) {
        float yTop = yBottom + height;

        boolean blockTexture = stack.getItem() instanceof BlockItem;
        TextureAtlasSprite sprite = blockTexture ? bedSprite(stack)
                : Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(DUST_TEXTURE);
        int color = blockTexture ? 0xFFFFFF : averageColor(stack);
        float red = ((color >> 16) & 0xFF) / 255f;
        float green = ((color >> 8) & 0xFF) / 255f;
        float blue = (color & 0xFF) / 255f;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose pose = ms.last();

        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();

        renderTopFace(consumer, pose, xMin, xMax, zMin, zMax, yTop, u0, u1, v0, v1,
                red, green, blue, light, overlay);
        renderSideFaces(consumer, pose, xMin, xMax, zMin, zMax, yBottom, yTop, u0, u1, v0, v1,
                red, green, blue, light, overlay);
    }

    private static void renderTopFace(VertexConsumer consumer, PoseStack.Pose pose,
                                      float xMin, float xMax, float zMin, float zMax, float y,
                                      float u0, float u1, float v0, float v1,
                                      float red, float green, float blue, int light, int overlay) {
        int xTiles = Math.max(1, Mth.ceil((xMax - xMin) / TEXTURE_TILE));
        int zTiles = Math.max(1, Mth.ceil((zMax - zMin) / TEXTURE_TILE));
        for (int ix = 0; ix < xTiles; ix++) {
            float xa = xMin + (xMax - xMin) * ix / xTiles;
            float xb = xMin + (xMax - xMin) * (ix + 1) / xTiles;
            for (int iz = 0; iz < zTiles; iz++) {
                float za = zMin + (zMax - zMin) * iz / zTiles;
                float zb = zMin + (zMax - zMin) * (iz + 1) / zTiles;
                vertex(consumer, pose, xa, y, za, u0, v0, red, green, blue, light, overlay, 0f, 1f, 0f);
                vertex(consumer, pose, xa, y, zb, u0, v1, red, green, blue, light, overlay, 0f, 1f, 0f);
                vertex(consumer, pose, xb, y, zb, u1, v1, red, green, blue, light, overlay, 0f, 1f, 0f);
                vertex(consumer, pose, xb, y, za, u1, v0, red, green, blue, light, overlay, 0f, 1f, 0f);
            }
        }
    }

    private static void renderSideFaces(VertexConsumer consumer, PoseStack.Pose pose,
                                        float xMin, float xMax, float zMin, float zMax,
                                        float yBottom, float yTop, float u0, float u1, float v0, float v1,
                                        float red, float green, float blue, int light, int overlay) {
        renderSide(consumer, pose, xMin, xMin, zMin, zMax, yBottom, yTop, u0, u1, v0, v1,
                red, green, blue, light, overlay, -1, 0, 0, 0.72f, false);
        renderSide(consumer, pose, xMax, xMax, zMin, zMax, yBottom, yTop, u0, u1, v0, v1,
                red, green, blue, light, overlay, 1, 0, 0, 0.72f, true);
        renderSide(consumer, pose, xMax, xMin, zMin, zMin, yBottom, yTop, u0, u1, v0, v1,
                red, green, blue, light, overlay, 0, 0, -1, 0.82f, false);
        renderSide(consumer, pose, xMin, xMax, zMax, zMax, yBottom, yTop, u0, u1, v0, v1,
                red, green, blue, light, overlay, 0, 0, 1, 0.82f, true);
    }

    private static void renderSide(VertexConsumer consumer, PoseStack.Pose pose,
                                   float xa, float xb, float za, float zb,
                                   float yBottom, float yTop, float u0, float u1, float v0, float v1,
                                   float red, float green, float blue, int light, int overlay,
                                   float normalX, float normalY, float normalZ, float shade,
                                   boolean reverse) {
        int tiles = Math.max(1, Mth.ceil((Math.abs(xb - xa) + Math.abs(zb - za)) / TEXTURE_TILE));
        for (int i = 0; i < tiles; i++) {
            float t0 = (float) i / tiles;
            float t1 = (float) (i + 1) / tiles;
            float x0 = Mth.lerp(t0, xa, xb);
            float x1 = Mth.lerp(t1, xa, xb);
            float z0 = Mth.lerp(t0, za, zb);
            float z1 = Mth.lerp(t1, za, zb);
            float ua = u0;
            float ub = u1;
            if (reverse) {
                float swap = ua;
                ua = ub;
                ub = swap;
            }
            vertex(consumer, pose, x0, yBottom, z0, ua, v1, red * shade, green * shade, blue * shade,
                    light, overlay, normalX, normalY, normalZ);
            vertex(consumer, pose, x1, yBottom, z1, ub, v1, red * shade, green * shade, blue * shade,
                    light, overlay, normalX, normalY, normalZ);
            vertex(consumer, pose, x1, yTop, z1, ub, v0, red * shade, green * shade, blue * shade,
                    light, overlay, normalX, normalY, normalZ);
            vertex(consumer, pose, x0, yTop, z0, ua, v0, red * shade, green * shade, blue * shade,
                    light, overlay, normalX, normalY, normalZ);
        }
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, float red, float green, float blue,
                               int light, int overlay, float normalX, float normalY, float normalZ) {
        consumer.addVertex(pose, x, y, z)
                .setColor(red, green, blue, 1f)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, normalX, normalY, normalZ);
    }

    private static TextureAtlasSprite bedSprite(ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getItemRenderer().getModel(stack, minecraft.level, null, 0);
        TextureAtlasSprite sprite = model.getParticleIcon(ModelData.EMPTY);
        return sprite != null ? sprite
                : minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(DUST_TEXTURE);
    }

    private static int averageColor(ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getItemRenderer().getModel(stack, minecraft.level, null, 0);
        TextureAtlasSprite sprite = model.getParticleIcon(ModelData.EMPTY);
        if (sprite == null)
            return 0xFFFFFF;
        NativeImage image = sprite.contents().getOriginalImage();
        if (image == null)
            return 0xFFFFFF;

        long red = 0;
        long green = 0;
        long blue = 0;
        long weight = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getPixelRGBA(x, y);
                int alpha = (pixel >>> 24) & 0xFF;
                if (alpha < 8)
                    continue;
                blue += ((pixel >>> 16) & 0xFF) * (long) alpha;
                green += ((pixel >>> 8) & 0xFF) * (long) alpha;
                red += (pixel & 0xFF) * (long) alpha;
                weight += alpha;
            }
        }
        if (weight == 0)
            return 0xFFFFFF;

        int r = (int) (red / weight);
        int g = (int) (green / weight);
        int b = (int) (blue / weight);
        return (r << 16) | (g << 8) | b;
    }

    private static boolean isGas(FluidStack stack) {
        return ModFluidTags.isGas(stack);
    }

    @Override
    public boolean shouldRenderOffScreen(ReactionChamberBlockEntity be) {
        return be.isController();
    }
}
