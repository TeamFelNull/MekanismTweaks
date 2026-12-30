package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.ChunkRenderProfile;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.MekaToolPreview;
import dev.felnull.mekanismtweaks.misc.MekaToolVeinMining.Blasting;
import dev.felnull.mekanismtweaks.misc.MekaToolPreview.ClientWorld;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import mekanism.api.gear.IModule;
import mekanism.common.MekanismModules;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemMekaTool.VeinMiningTargets;
import mekanism.client.render.RenderTickHandler;
import mekanism.client.render.SelectionWireframeRenderer;
import mekanism.common.block.interfaces.IHighlightBoxProvider;
import mekanism.common.content.gear.mekatool.ModuleBlastingUnit;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketChunkData;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

@Mixin(value = ItemMekaTool.class, remap = false)
abstract class MekaToolPreviewTargets {

    @WrapMethod(method = "getBlastedBlocksForRendering")
    private Map<BlockPos, IBlockState> reusePreview(World world, EntityPlayer player, ItemStack stack, BlockPos pos, IBlockState state,
                                                  Operation<Map<BlockPos, IBlockState>> original) {
        if (!world.isRemote) return original.call(world, player, stack, pos, state);
        RayTraceResult hit = Minecraft.getMinecraft().objectMouseOver;
        int edges = 0;
        if (hit != null && hit.sideHit != null) {
            AxisAlignedBB bounds = state.getSelectedBoundingBox(world, pos);
            EnumFacing.Axis normal = hit.sideHit.getAxis();
            EnumFacing.Axis u = normal == EnumFacing.Axis.X ? EnumFacing.Axis.Z : EnumFacing.Axis.X;
            EnumFacing.Axis v = normal == EnumFacing.Axis.Y ? EnumFacing.Axis.Z : EnumFacing.Axis.Y;
            double trim = GabaAna.of(player).blastingTrim;
            edges = 3 * (Blasting.edge(hit, pos, bounds, u, trim) + 1) + Blasting.edge(hit, pos, bounds, v, trim) + 1;
        }
        return MekaToolPreview.client.get(world, player, stack, pos, state, hit == null ? null : hit.sideHit, edges, () -> {
            Object2IntMap<BlockPos> candidates = MekaToolPreview.resumeTargets();
            return candidates == null ? original.call(world, player, stack, pos, state)
                    : MekaToolPreview.affordableBlocks((ItemMekaTool) (Object) this, world, player, stack, pos, state, candidates);
        });
    }

    @Inject(method = "getBlastedBlocksForRendering", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/Object2IntMap;keySet()Lit/unimi/dsi/fastutil/objects/ObjectSet;"), cancellable = true)
    private void affordablePreview(World world, EntityPlayer player, ItemStack stack, BlockPos pos, IBlockState state,
                                   CallbackInfoReturnable<Map<BlockPos, IBlockState>> cir, @Local VeinMiningTargets targets) {
        if (world.isRemote) cir.setReturnValue(MekaToolPreview.affordableBlocks((ItemMekaTool) (Object) this, world, player, stack, pos, state, targets.getVeinedBlocks()));
    }

}

@Mixin(Minecraft.class)
class MekaToolPreviewConnection {

    @Inject(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V", at = @At("HEAD"))
    private void clearSearch(WorldClient worldClientIn, String loadingMessage, CallbackInfo ci) {
        MekaToolPreview.client.clearPending();
        MekaToolPreview.disassembler.clearPending();
    }

}

@Mixin(value = RenderTickHandler.class, remap = false)
abstract class MekaToolPreviewRenderer {

    @WrapOperation(method = "renderExtraBlockBreak", at = @At(value = "INVOKE", target = "Lmekanism/client/render/RenderTickHandler;drawSelectionBox(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/RayTraceResult;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;IF)V"))
    private void drawAimedGuides(RenderTickHandler renderer, EntityPlayer player, RayTraceResult movingObjectPositionIn,
                                 BlockPos blockpos, IBlockState iblockstate, int execute, float partialTicks, Operation<Void> original) {
        original.call(renderer, player, movingObjectPositionIn, blockpos, iblockstate, execute, partialTicks);
        EnumFacing face = nin$guideFace(player, movingObjectPositionIn);
        if (face == null) return;
        AxisAlignedBB box = iblockstate.getSelectedBoundingBox(player.world, blockpos);
        if (box != null) nin$drawGuides(Collections.singletonList(box), face, GabaAna.of(player).blastingTrim,
                player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks,
                player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks,
                player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks);
    }

    @Unique
    private static EnumFacing nin$guideFace(EntityPlayer player, RayTraceResult hit) {
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || hit.sideHit == null) return null;
        ItemStack stack = player.getHeldItemMainhand();
        if (!(stack.getItem() instanceof ItemMekaTool)) return null;
        IModule<ModuleBlastingUnit> blasting = ((ItemMekaTool) stack.getItem()).getModule(stack, MekanismModules.BLASTING_UNIT);
        return blasting != null && blasting.isEnabled() && blasting.getCustomInstance().getBlastRadius() > 0 ? hit.sideHit : null;
    }

    @Unique
    private static void nin$drawGuides(List<AxisAlignedBB> bounds, EnumFacing side, double trim, double cameraX, double cameraY, double cameraZ) {
        if (bounds.isEmpty() || trim == 0) return; // At 0 Blasting never trims.
        EnumFacing.Axis face = side.getAxis();
        boolean positive = side.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE;
        int rgb = SelectionWireframeRenderer.getAutoCycleWireframeColorRGB();
        float red = SelectionWireframeRenderer.redFromRGB(rgb), green = SelectionWireframeRenderer.greenFromRGB(rgb), blue = SelectionWireframeRenderer.blueFromRGB(rgb);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        SelectionWireframeRenderer.begin(SelectionWireframeRenderer.getConfiguredLineWidth(), false);
        try {
            buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
            for (AxisAlignedBB boundsInWorld : bounds) {
                AxisAlignedBB box = boundsInWorld.offset(-cameraX, -cameraY, -cameraZ);
                double normal = (face == EnumFacing.Axis.X ? positive ? box.maxX : box.minX
                        : face == EnumFacing.Axis.Y ? positive ? box.maxY : box.minY : positive ? box.maxZ : box.minZ) + (positive ? .003 : -.003);
                double minU = face == EnumFacing.Axis.X ? box.minZ : box.minX;
                double maxU = face == EnumFacing.Axis.X ? box.maxZ : box.maxX;
                double minV = face == EnumFacing.Axis.Y ? box.minZ : box.minY;
                double maxV = face == EnumFacing.Axis.Y ? box.maxZ : box.maxY;
                for (double line : new double[]{trim, 1 - trim}) {
                    double u = minU + (maxU - minU) * line;
                    double v = minV + (maxV - minV) * line;
                    nin$guideVertex(buffer, face, normal, u, minV, red, green, blue);
                    nin$guideVertex(buffer, face, normal, u, maxV, red, green, blue);
                    nin$guideVertex(buffer, face, normal, minU, v, red, green, blue);
                    nin$guideVertex(buffer, face, normal, maxU, v, red, green, blue);
                }
            }
            tessellator.draw();
        } finally {
            SelectionWireframeRenderer.end(false);
        }
    }

    @Unique
    private static void nin$guideVertex(BufferBuilder buffer, EnumFacing.Axis face, double normal, double u, double v,
                                        float red, float green, float blue) {
        buffer.pos(face == EnumFacing.Axis.X ? normal : u, face == EnumFacing.Axis.Y ? normal : v,
                face == EnumFacing.Axis.Z ? normal : face == EnumFacing.Axis.X ? u : v).color(red, green, blue, .3F).endVertex();
    }

    @WrapOperation(method = "renderExtraBlockBreak", at = @At(value = "INVOKE", target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V"))
    private void visiblePreview(Map<BlockPos, IBlockState> blocks, BiConsumer<BlockPos, IBlockState> action, Operation<Void> original,
                                @Local(argsOnly = true) DrawBlockHighlightEvent event) {
        EntityPlayer player = event.getPlayer();
        net.minecraft.item.Item tool = player.getHeldItemMainhand().getItem();
        EnumFacing face = nin$guideFace(player, event.getTarget());
        if (face == null && (blocks.size() < 2 || !(tool instanceof ItemMekaTool) && !(tool instanceof ItemAtomicDisassembler))) {
            original.call(blocks, action);
            return;
        }
        ChunkRenderProfile.Sample profile = ChunkRenderProfile.active();
        long started = profile == null ? 0L : System.nanoTime();
        float tick = event.getPartialTicks();
        Frustum camera = new Frustum();
        double cameraX = player.lastTickPosX + (player.posX - player.lastTickPosX) * tick;
        double cameraY = player.lastTickPosY + (player.posY - player.lastTickPosY) * tick;
        double cameraZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * tick;
        camera.setPosition(cameraX, cameraY, cameraZ);
        List<BlockPos> cubes = new ArrayList<>();
        List<AxisAlignedBB> guides = face == null ? null : new ArrayList<>();
        blocks.forEach((pos, state) -> {
            if (!camera.isBoxInFrustum(pos.getX() - 1, pos.getY() - 1, pos.getZ() - 1, pos.getX() + 2, pos.getY() + 2, pos.getZ() + 2)) return;
            boolean cube = state.isFullCube() && state.isOpaqueCube() && !state.getBlock().hasTileEntity(state)
                    && !(state.getBlock() instanceof IHighlightBoxProvider);
            if (cube) cubes.add(pos);
            else action.accept(pos, state);
            if (guides != null) {
                AxisAlignedBB box = cube ? Block.FULL_BLOCK_AABB.offset(pos) : state.getSelectedBoundingBox(player.world, pos);
                if (box != null) guides.add(box);
            }
        });
        if (!cubes.isEmpty()) nin$drawCubes(cubes, cameraX, cameraY, cameraZ);
        if (guides != null) nin$drawGuides(guides, face, GabaAna.of(player).blastingTrim, cameraX, cameraY, cameraZ);
        if (profile != null) profile.preview(started);
    }

    @Unique
    private static void nin$drawCubes(List<BlockPos> cubes, double cameraX, double cameraY, double cameraZ) {
        int rgb = SelectionWireframeRenderer.getAutoCycleWireframeColorRGB();
        float red = SelectionWireframeRenderer.redFromRGB(rgb), green = SelectionWireframeRenderer.greenFromRGB(rgb), blue = SelectionWireframeRenderer.blueFromRGB(rgb);
        float alpha = .390625F * (float) Math.abs(Math.sin(Minecraft.getSystemTime() * .003));
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        SelectionWireframeRenderer.begin(SelectionWireframeRenderer.getConfiguredLineWidth(), false);
        try {
            buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (BlockPos pos : cubes) {
                double x = pos.getX() - cameraX, y = pos.getY() - cameraY, z = pos.getZ() - cameraZ;
                RenderTickHandler.drawBoundingBox(buffer, x - .002, y - .002, z - .002, x + 1.002, y + 1.002, z + 1.002, red, green, blue, alpha);
            }
            tessellator.draw();
            buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
            for (BlockPos pos : cubes) {
                double x = pos.getX() - cameraX - .002, y = pos.getY() - cameraY - .002, z = pos.getZ() - cameraZ - .002;
                double width = 1.004;
                for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
                    double u = a * width, v = b * width;
                    buffer.pos(x, y + u, z + v).color(red, green, blue, .4F).endVertex();
                    buffer.pos(x + width, y + u, z + v).color(red, green, blue, .4F).endVertex();
                    buffer.pos(x + u, y, z + v).color(red, green, blue, .4F).endVertex();
                    buffer.pos(x + u, y + width, z + v).color(red, green, blue, .4F).endVertex();
                    buffer.pos(x + u, y + v, z).color(red, green, blue, .4F).endVertex();
                    buffer.pos(x + u, y + v, z + width).color(red, green, blue, .4F).endVertex();
                }
            }
            tessellator.draw();
        } finally {
            SelectionWireframeRenderer.end(false);
        }
    }

}

@Mixin(WorldClient.class)
abstract class MekaToolPreviewWorld implements ClientWorld {

    @Inject(method = "invalidateRegionAndSetBlock", at = @At("RETURN"))
    private void changedBlock(BlockPos pos, IBlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && pos.getY() >= 0 && pos.getY() < 256) {
            MekaToolPreview.changed((WorldClient) (Object) this, pos.getX() >> 4, pos.getZ() >> 4, 1 << (pos.getY() >> 4));
        }
    }

    @Inject(method = "doPreChunk", at = @At("TAIL"))
    private void changedChunks(int chunkX, int chunkZ, boolean loadChunk, CallbackInfo ci) {
        MekaToolPreview.changed((WorldClient) (Object) this, chunkX, chunkZ, 0xffff);
    }

}

@Mixin(NetHandlerPlayClient.class)
class MekaToolPreviewChunkUpdates {

    @Shadow private WorldClient world;

    @Inject(method = "handleChunkData", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/Chunk;read(Lnet/minecraft/network/PacketBuffer;IZ)V", shift = At.Shift.AFTER))
    private void changedSections(SPacketChunkData packetIn, CallbackInfo ci) {
        if (!packetIn.isFullChunk()) MekaToolPreview.changed(world, packetIn.getChunkX(), packetIn.getChunkZ(), packetIn.getExtractedSize() & 0xFFFF);
    }

}
