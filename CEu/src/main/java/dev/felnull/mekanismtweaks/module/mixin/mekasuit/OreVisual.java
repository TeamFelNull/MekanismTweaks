package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.llamalad7.mixinextras.sugar.Share;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.module.OreMiningWaves;
import dev.felnull.mekanismtweaks.module.OreVisualClock;
import dev.felnull.mekanismtweaks.module.OreVisualClusters;
import dev.felnull.mekanismtweaks.module.OreVisualOverlay;
import dev.felnull.mekanismtweaks.module.OreVisualSpheres;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.gear.config.IModuleConfigItem;
import mekanism.api.gear.IModule;
import moremekasuitmodules.client.OreVisualEnhancementClientEvents;
import moremekasuitmodules.client.OreVisualEnhancementRenderer;
import moremekasuitmodules.client.OreVisualScanClientCache;
import moremekasuitmodules.common.CommonPlayerTickHandler;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleOreVisualEnhancementUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.OreVisualScanServerCache;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.OreVisualScanTracker;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.ModuleAutomaticOreMiningUnit;
import moremekasuitmodules.common.network.GMUTPacketHandler;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleOreVisualEnhancementUnit.class, remap = false)
class OreVisualScanSections {

    @Shadow private int getColorForOre(String oreName) { throw new AssertionError(); }

    /** By the square of the range, and not at all without the energy. */
    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/OreVisualScanTracker;shouldScan(Lnet/minecraft/entity/player/EntityPlayerMP;I)Z"))
    private boolean payForScan(EntityPlayerMP player, int delayTicks, Operation<Boolean> original, @Local(argsOnly = true) IModule<ModuleOreVisualEnhancementUnit> module, @Local(ordinal = 0) int radius) {
        double energy = (double) MekanismTweaks.energyUsageXray * radius * radius;
        if (!player.isCreative() && !module.canUseEnergy(player, energy) || !original.call(player, delayTicks)) return false;
        module.useEnergy(player, energy);
        return true;
    }

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void tellMined(CallbackInfo ci, @Local(argsOnly = true) EntityPlayer player) {
        OreVisualScan.Lookup scan = (OreVisualScan.Lookup) OreVisualScanServerCache.get((EntityPlayerMP) player);
        List<BlockPos> mined = scan == null ? Collections.emptyList() : scan.nin$takeMined();
        if (!mined.isEmpty()) MekanismTweaks.network.sendTo(new OreVisualScan.Mined(mined), (EntityPlayerMP) player);
    }

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/ModuleOreVisualEnhancementUnit;scan(Lnet/minecraft/entity/player/EntityPlayerMP;ILnet/minecraft/util/math/BlockPos;)Ljava/util/List;"))
    private List<OreEntry> scanLoadedSections(ModuleOreVisualEnhancementUnit module, EntityPlayerMP player, int radius, BlockPos origin, Operation<List<OreEntry>> original, @Share("scan") LocalRef<OreVisualScan> scan) {
        scan.set(OreVisualScan.scan(player.world, player.getServerWorld().getChunkProvider().getLoadedChunks(), origin, radius, this::getColorForOre));
        return Collections.emptyList();
    }

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/OreVisualScanServerCache;update(Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/util/math/BlockPos;ILjava/util/List;)V"))
    private void sendChanges(EntityPlayerMP player, BlockPos center, int radius, List<OreEntry> entries, Operation<Void> original, @Share("scan") LocalRef<OreVisualScan> scan) {
        OreVisualScan.Lookup last = (OreVisualScan.Lookup) OreVisualScanServerCache.get(player);
        original.call(player, center, radius, entries);
        ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$scan(scan.get());
        MekanismTweaks.network.sendTo(new OreVisualScan.Message(center, scan.get(), last == null ? null : last.nin$scan()), player);
    }

    @WrapWithCondition(method = "tickServer", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/network/GMUTPacketHandler;sendTo(Lnet/minecraftforge/fml/common/network/simpleimpl/IMessage;Lnet/minecraft/entity/player/EntityPlayerMP;)V"))
    private boolean sentChanges(GMUTPacketHandler packetHandler, IMessage message, EntityPlayerMP player) {
        return false;
    }

}

/** One message for all mined in a tick, as sending one for each block is much of what mining thousands takes. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = CommonPlayerTickHandler.class, remap = false)
class OreVisualMinedTogether {

    @WrapOperation(method = "onBlockBreak", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/network/GMUTPacketHandler;sendTo(Lnet/minecraftforge/fml/common/network/simpleimpl/IMessage;Lnet/minecraft/entity/player/EntityPlayerMP;)V"))
    private void tellTogether(GMUTPacketHandler packetHandler, IMessage message, EntityPlayerMP player, Operation<Void> original, @Local(argsOnly = true) BlockEvent.BreakEvent event) {
        OreVisualScan.Lookup scan = (OreVisualScan.Lookup) OreVisualScanServerCache.get(player);
        if (scan != null) scan.nin$mined(event.getPos());
    }

}

/** A shorter delay chosen counts from then on, rather than after the longer one. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualScanTracker.class, remap = false)
class OreVisualDelayShortened {

    @Shadow @Final private static Map<UUID, ?> STATES;

    @Inject(method = "shouldScan", at = @At("HEAD"))
    private static void waitNoLonger(EntityPlayerMP player, int delayTicks, CallbackInfoReturnable<Boolean> cir) {
        OreVisualScan.Delay delay = (OreVisualScan.Delay) STATES.get(player.getUniqueID());
        if (delay != null) delay.nin$choose(player.world.getTotalWorldTime(), delayTicks);
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(targets = "moremekasuitmodules.common.content.gear.mekanism.mekasuit.OreVisualScanTracker$ScanState", remap = false)
class OreVisualScanDelay implements OreVisualScan.Delay {

    @Shadow private long nextScanTick;
    @Unique private int nin$delay;

    @Override
    public void nin$choose(long now, int delay) {
        if (delay < nin$delay) nextScanTick = Math.min(nextScanTick, now + delay);
        nin$delay = delay;
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleAutomaticOreMiningUnit.class, remap = false)
class OreVisualMiningRange {

    /** The module squares the scan's radius as an int. */
    @ModifyExpressionValue(method = {"tickMiningWave", "mineScannedOresInWave"}, at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/OreVisualScanServerCache$ScanResult;getRadius()I"))
    private int squareableRadius(int radius) {
        return Math.min(radius, 46340);
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualScanServerCache.ScanResult.class, remap = false)
class OreVisualScanLookup implements OreVisualScan.Lookup {

    @Unique private final Set<BlockPos> nin$removed = new HashSet<>();
    @Unique private List<BlockPos> nin$mined = new ArrayList<>();
    @Unique private OreVisualScan nin$scan;
    @Unique private OreVisualScan.Lookup nin$latest;

    @Override
    public void nin$scan(OreVisualScan scan) {
        nin$scan = scan;
    }

    @Override
    public OreVisualScan nin$scan() {
        return nin$scan;
    }

    @Override
    public void nin$follow(OreVisualScan.Lookup latest) {
        if (latest == this) return;
        nin$latest = latest;
        nin$scan = null;
    }

    @Override
    public OreEntry nin$at(BlockPos pos) {
        if (nin$latest != null) return nin$latest.nin$at(pos);
        return nin$removed.contains(pos) ? null : nin$scan.at(pos);
    }

    @Override
    public OreEntry nin$scanned(BlockPos pos) {
        return nin$latest != null ? nin$latest.nin$scanned(pos) : nin$scan.at(pos);
    }

    @Override
    public void nin$mined(BlockPos pos) {
        nin$mined.add(pos.toImmutable());
    }

    @Override
    public List<BlockPos> nin$takeMined() {
        List<BlockPos> mined = nin$mined;
        nin$mined = new ArrayList<>();
        return mined;
    }

    @Override
    public List<OreEntry> nin$between(BlockPos origin, long from, long to) {
        if (nin$latest != null) return nin$latest.nin$between(origin, from, to);
        List<OreEntry> ores = nin$scan.between(origin, from, to);
        ores.removeIf(ore -> nin$removed.contains(ore.getPos()));
        return ores;
    }

    @WrapMethod(method = "remove")
    private void removeLater(BlockPos pos, Operation<Void> original) {
        nin$removed.add(pos);
    }

}

/** Looks the ores of a wave and of a vein up in the scan, as going through all of them for each block takes seconds a wave. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleAutomaticOreMiningUnit.class, remap = false)
class OreVisualMiningVein {

    @WrapOperation(method = "mineScannedOresInWave", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/OreVisualScanServerCache$ScanResult;getEntries()Ljava/util/List;"))
    private List<OreEntry> listWave(OreVisualScanServerCache.ScanResult scanResult, Operation<List<OreEntry>> original, @Local(argsOnly = true, ordinal = 0) int previousRadius, @Local(argsOnly = true, ordinal = 1) int currentRadius) {
        return ((OreVisualScan.Lookup) scanResult).nin$between(scanResult.getCenter(), previousRadius, currentRadius);
    }

    /** Which are listed the nearest first. */
    @WrapOperation(method = "mineScannedOresInWave", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekatool/ModuleAutomaticOreMiningUnit;getSortedUsableEntries(Ljava/util/List;Lnet/minecraft/util/math/BlockPos;I)Ljava/util/List;"))
    private List<OreEntry> keepSorted(ModuleAutomaticOreMiningUnit module, List<OreEntry> entries, BlockPos origin, int radius, Operation<List<OreEntry>> original) {
        return entries;
    }

    @WrapOperation(method = "findScannedOreVeinCandidates", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object lookUp(Map<BlockPos, OreEntry> remaining, Object pos, Operation<Object> original, @Local(argsOnly = true) OreEntry seedEntry, @Local(argsOnly = true) OreVisualScanServerCache.ScanResult scanResult) {
        OreEntry entry = ((OreVisualScan.Lookup) scanResult).nin$at((BlockPos) pos);
        return entry != null && entry.getOreName().equals(seedEntry.getOreName()) && entry.getDisplayName().equals(seedEntry.getDisplayName()) ? entry : null;
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualScanClientCache.class, remap = false)
class OreVisualClusterCache {

    @Shadow @Final private static List<OreEntry> ENTRIES;
    @Unique private static final Set<BlockPos> nin$removed = new HashSet<>();
    @Unique private static int nin$listed;
    @Unique private static long nin$listedAt;

    @WrapMethod(method = "remove")
    private static void removeLater(BlockPos pos, Operation<Void> original) {
        nin$removed.add(pos);
    }

    @WrapMethod(method = "removeAll")
    private static void removeAllLater(List<BlockPos> positions, Operation<Void> original) {
        nin$removed.addAll(positions);
    }

    /** All those removed since at once, as Automatic Ore Mining removes up to hundreds between frames. */
    @Inject(method = "getClusters", at = @At("HEAD"))
    private static void removeMined(CallbackInfoReturnable<List<OreVisualScanClientCache.OreCluster>> cir) {
        if (nin$removed.isEmpty()) return;
        OreVisualOverlay.clusters.remove(nin$removed);
        nin$removed.clear();
    }

    /** Lists them once a second at most, for their count and to look for those gone. */
    @Inject(method = "getEntries", at = @At("HEAD"))
    private static void listShown(CallbackInfoReturnable<List<OreEntry>> cir) {
        long now = OreVisualClock.now();
        if (nin$listed == OreVisualOverlay.clusters.changes() || now - nin$listedAt < 1000) return;
        nin$listed = OreVisualOverlay.clusters.changes();
        nin$listedAt = now;
        ENTRIES.clear();
        ENTRIES.addAll(OreVisualOverlay.clusters.entries());
    }

    @Inject(method = "startMiningWave", at = @At("TAIL"))
    private static void keepWave(BlockPos center, int radius, int color, int durationTicks, CallbackInfo ci) {
        OreVisualSpheres.addWave(OreVisualScanClientCache.getMiningWave());
    }

    /** The connection closes on its own thread. */
    @WrapMethod(method = "clear")
    private static void clearOnClientThread(Operation<Void> original) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            original.call();
            nin$removed.clear();
            OreVisualOverlay.clusters.clear();
        });
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualScanClientCache.OreCluster.class, remap = false)
class OreVisualClusterShown implements OreVisualClusters.Shown {

    @Shadow @Final public Set<BlockPos> positions;
    @Unique private OreVisualClusters.Outline nin$outline;
    @Unique private OreVisualClusters.Scan nin$scan;

    @Override
    public OreVisualClusters.Outline nin$outline() {
        if (nin$outline == null) nin$outline = new OreVisualClusters.Outline(positions);
        return nin$outline;
    }

    @Override
    public OreVisualClusters.Scan nin$scan() {
        return nin$scan;
    }

    @Override
    public void nin$scan(OreVisualClusters.Scan scan) {
        nin$scan = scan;
    }

}

/** Goes through all the ores every second, a part of them each tick. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualEnhancementClientEvents.class, remap = false)
class OreVisualKnownOres {

    @Unique private static final Map<IBlockState, String> nin$ores = new IdentityHashMap<>();
    @Unique private int nin$tick;

    @ModifyExpressionValue(method = "onClientTick", at = @At(value = "CONSTANT", args = "intValue=20"))
    private int checkEachTick(int ticks) {
        return 1;
    }

    @ModifyExpressionValue(method = "onClientTick", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/client/OreVisualScanClientCache;getEntries()Ljava/util/List;"))
    private List<OreEntry> checkPart(List<OreEntry> entries) {
        nin$tick = (nin$tick + 1) % 20;
        return entries.subList((int) (entries.size() * (long) nin$tick / 20), (int) (entries.size() * (nin$tick + 1L) / 20));
    }

    @WrapMethod(method = "isRemovedClientSide")
    private static boolean knowOres(OreEntry entry, Operation<Boolean> original) {
        World world = Minecraft.getMinecraft().world;
        if (world == null) return original.call(entry);
        if (!world.isBlockLoaded(entry.getPos(), false)) return false; // Reads as air until the server sends the chunk, if it does.
        IBlockState state = world.getBlockState(entry.getPos());
        if (entry.getOreName().equals(nin$ores.get(state))) return false;
        boolean removed = original.call(entry);
        if (!removed && OreVisualScan.canSharePick(world, state)) nin$ores.put(state, entry.getOreName());
        return removed;
    }

}

/** Leaves the outlines and labels to {@link OreVisualOverlay}, where the GPU can draw them. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualEnhancementRenderer.class, remap = false)
class OreVisualRender {

    @Unique private OreVisualOverlay nin$overlay;
    @Unique private boolean nin$failed;

    @Shadow private int loadShader(IResourceManager resourceManager, int type, ResourceLocation location) { throw new AssertionError(); }

    @ModifyExpressionValue(method = "renderWorldLast", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/client/OreVisualScanClientCache;getClusters()Ljava/util/List;"))
    private List<OreVisualScanClientCache.OreCluster> leaveToOverlay(List<OreVisualScanClientCache.OreCluster> clusters, @Share("overlay") LocalBooleanRef overlay) {
        if (clusters.isEmpty() || nin$failed || !OreVisualOverlay.isSupported()) return clusters;
        if (nin$overlay == null) {
            try {
                nin$overlay = new OreVisualOverlay((type, location) -> loadShader(Minecraft.getMinecraft().getResourceManager(), type, location));
            } catch (Exception e) {
                nin$failed = true;
                LogManager.getLogger("MekanismTweaks").error("Ore Visual is drawn without its shaders", e);
                return clusters;
            }
        }
        overlay.set(true);
        return Collections.emptyList();
    }

    @WrapOperation(method = "renderWorldLast", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/client/OreVisualEnhancementRenderer;renderScannerEffects(F)V"))
    private void drawOverlay(OreVisualEnhancementRenderer renderer, float partialTicks, Operation<Void> original, @Share("overlay") LocalBooleanRef overlay,
                             @Local(ordinal = 0) int fallbackColor, @Local(ordinal = 1) int textColor, @Local(ordinal = 3) double maxDistance) {
        original.call(renderer, partialTicks);
        if (overlay.get()) nin$overlay.draw(partialTicks, maxDistance, fallbackColor, textColor);
    }

}

/** Draws all the spheres on their way in one pass, each place as the brightest of them. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualEnhancementRenderer.class, remap = false)
class OreVisualSphereRender {

    @Shadow private int shaderProgram;
    @Shadow private double scannerTargetRadius;
    @Shadow private int scannerColor;

    @ModifyArg(method = "ensureShader", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/client/OreVisualEnhancementRenderer;loadShader(Lnet/minecraft/client/resources/IResourceManager;ILnet/minecraft/util/ResourceLocation;)I", ordinal = 1))
    private ResourceLocation loadForAll(ResourceLocation location) {
        return new ResourceLocation("mekanismtweaks", "shaders/ore_visual_spheres.fsh");
    }

    @WrapOperation(method = "renderScannerEffects", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/client/OreVisualEnhancementRenderer;renderScannerPass(Lnet/minecraft/client/shader/Framebuffer;Lnet/minecraft/util/math/Vec3d;FI)V"))
    private void drawAll(OreVisualEnhancementRenderer renderer, Framebuffer framebuffer, Vec3d center, float radius, int color, Operation<Void> original, @Local(argsOnly = true) float partialTicks, @Share("drawn") LocalBooleanRef drawn) {
        if (drawn.get()) return;
        drawn.set(true);
        OreVisualSpheres.prepare(shaderProgram, Minecraft.getMinecraft().getRenderViewEntity().getPositionEyes(partialTicks), scannerTargetRadius, scannerColor);
        original.call(renderer, framebuffer, center, radius, color);
    }

}

/** The spheres wait with the game while it is paused. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = {OreVisualEnhancementRenderer.class, OreVisualScanClientCache.class, OreVisualScanClientCache.MiningWave.class}, remap = false)
class OreVisualPause {

    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Ljava/lang/System;currentTimeMillis()J"))
    private static long waitWhilePaused(long real) {
        return OreVisualClock.now();
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualEnhancementRenderer.class, remap = false)
class OreVisualRenderProfile {

    @Unique private static final boolean nin$enabled = dev.felnull.mekanismtweaks.DiagnosticLog.PROFILE;
    @Unique private static final Logger nin$logger = dev.felnull.mekanismtweaks.DiagnosticLog.LOGGER;
    @Unique private long nin$scan = Long.MIN_VALUE;
    @Unique private int nin$entries;
    @Unique private int nin$clusters;
    @Unique private int nin$frames;
    @Unique private long nin$totalNanos;
    @Unique private long nin$peakNanos;

    @WrapMethod(method = "renderWorldLast")
    private void profileOverlay(RenderWorldLastEvent event, Operation<Void> original) {
        if (!nin$enabled) {
            original.call(event);
            return;
        }
        int entries = OreVisualScanClientCache.getEntries().size();
        long scan = OreVisualScanClientCache.getLastUpdateTime();
        if (scan != nin$scan || entries == 0) {
            nin$flush();
            nin$scan = scan;
            nin$entries = entries;
            nin$clusters = OreVisualScanClientCache.getClusters().size();
        }
        if (entries == 0) {
            original.call(event);
            return;
        }
        long started = System.nanoTime();
        original.call(event);
        long elapsed = System.nanoTime() - started;
        nin$totalNanos += elapsed;
        nin$peakNanos = Math.max(nin$peakNanos, elapsed);
        if (++nin$frames == 60) nin$flush();
    }

    @Unique
    private void nin$flush() {
        if (nin$frames == 0) return;
        nin$logger.info("Ore Visual render: entries={} clusters={} frames={} mean={} ms peak={} ms fps={}",
                nin$entries, nin$clusters, nin$frames, nin$totalNanos / (nin$frames * 1e6), nin$peakNanos / 1e6, Minecraft.getDebugFPS());
        nin$frames = 0;
        nin$totalNanos = 0;
        nin$peakNanos = 0;
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleOreVisualEnhancementUnit.ScanDelay.class, remap = false)
class OreVisualDelay {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addDelays(CallbackInfo ci) {
        for (int stage = 6; stage <= MekanismTweaks.maxXray; stage++)
            EnumHelper.addEnum(ModuleOreVisualEnhancementUnit.ScanDelay.class, "STAGE_" + stage, new Class<?>[]{int.class}, ModuleEffect.oreScanTicks(stage) / 20);
    }

    @ModifyReturnValue(method = "getTextComponent", at = @At("RETURN"))
    private ITextComponent showDelay(ITextComponent label) {
        int stage = ((ModuleOreVisualEnhancementUnit.ScanDelay) (Object) this).ordinal();
        if (stage == 0) return new TextComponentTranslation("gui.off"); // MoreMekaSuitModules gives 0, as if it scanned all the time.
        int ticks = ModuleEffect.oreScanTicks(stage);
        return new TextComponentString(ticks >= 20 ? ticks / 20 + "s" : Integer.toString(ticks));
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleOreVisualEnhancementUnit.class, remap = false)
class OreVisualDelayTicks implements OreMiningWaves.Scanner {

    @Shadow private IModuleConfigItem<ModuleOreVisualEnhancementUnit.ScanDelay> scanDelay;

    @ModifyReturnValue(method = "getScanDelayTicks", at = @At("RETURN"))
    private int delayByUnits(int ticks) {
        int stage = scanDelay.get().ordinal();
        return stage == 0 ? ticks : Math.max(1, ModuleEffect.oreScanTicks(stage));
    }

    @Override
    public int nin$miningPerScan() {
        int stage = scanDelay.get().ordinal();
        return stage == 0 ? 1 : 1 + Math.max(0, -ModuleEffect.oreScanTicks(stage));
    }

}
