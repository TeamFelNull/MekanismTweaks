package dev.felnull.mekanismtweaks.module.mixin.mekatool;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.MiningEffects;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import dev.felnull.mekanismtweaks.module.OreMiningWaves;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.energy.IEnergizedItem;
import mekanism.api.gear.config.IModuleConfigItem;
import mekanism.api.gear.IModule;
import mekanism.common.content.gear.IModuleContainerItem;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleOreVisualEnhancementUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.OreVisualScanServerCache.ScanResult;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.OreVisualScanServerCache;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.AutomaticOreMiningTracker;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.ModuleAutomaticOreMiningUnit;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** Automatic Ore Mining follows each scan's sphere at once with a wave of its own. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleAutomaticOreMiningUnit.class, remap = false)
abstract class OreMining {

    @Shadow private IModuleConfigItem<ModuleAutomaticOreMiningUnit.MaxBlocks> maxBlocks;

    @Shadow private double getBaseDestroyEnergy(boolean silk) { throw new AssertionError(); }
    @Shadow private double getDestroyEnergy(double baseDestroyEnergy, float hardness) { throw new AssertionError(); }
    @Shadow private IModule<ModuleOreVisualEnhancementUnit> getScannerModule(EntityPlayerMP player) { throw new AssertionError(); }

    @WrapMethod(method = "tickMiningWave")
    private void tickWaves(EntityPlayerMP player, IModuleContainerItem moduleContainer, IEnergizedItem energyContainer, ItemStack stack, World world, ScanResult scanResult, Operation<Void> original) {
        MiningEffects.unpredicted(player, () -> nin$waves(player).tick(player, scanResult, scan -> original.call(player, moduleContainer, energyContainer, stack, world, scan)));
    }

    /** A tool only carried would call off each tick what the one in hand mines. */
    @ModifyExpressionValue(method = "tickServerUpdate", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekatool/AutomaticOreMiningTracker;hasState(Lnet/minecraft/entity/player/EntityPlayerMP;)Z"))
    private boolean leaveToHeldTool(boolean mining, @Local(argsOnly = true) IModule<ModuleAutomaticOreMiningUnit> module, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) Entity entity) {
        ItemStack held = ((EntityPlayerMP) entity).getHeldItemMainhand();
        return mining && (held == stack || !(held.getItem() instanceof IModuleContainerItem) || !((IModuleContainerItem) held.getItem()).isModuleEnabled(held, module.getData()));
    }

    /** MoreMekaSuitModules waits 2 seconds more. */
    @ModifyArg(method = "tickMiningWave", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekatool/AutomaticOreMiningTracker$MineState;begin(JJ)V"), index = 1)
    private long startAfterScan(long waitUntilTick) {
        return waitUntilTick - 40;
    }

    @ModifyExpressionValue(method = "tickMiningWave", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekatool/ModuleAutomaticOreMiningUnit$MaxBlocks;getMaxBlocks()I"))
    private int mineForScans(int maxBlocks, @Local(argsOnly = true) EntityPlayerMP player) {
        return (int) Math.min(Integer.MAX_VALUE, (long) maxBlocks * ((OreMiningWaves.Scanner) getScannerModule(player).getCustomInstance()).nin$miningPerScan());
    }

    /** All a scan mines pays as one vein, whose jumps start over from the player for each vein of ores. */
    @WrapOperation(method = "breakOreBlock", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekatool/ModuleAutomaticOreMiningUnit;getDestroyEnergy(Lmekanism/common/content/gear/IModuleContainerItem;Lnet/minecraft/item/ItemStack;FZI)D"))
    private double payAsVein(ModuleAutomaticOreMiningUnit module, IModuleContainerItem moduleContainer, ItemStack stack, float hardness, boolean silk, int veinDistance, Operation<Double> original, @Local(argsOnly = true) EntityPlayerMP player, @Local(argsOnly = true) BlockPos pos) {
        OreMiningWaves waves = nin$waves(player);
        int limit = maxBlocks.get().getMaxBlocks();
        double jump = waves.jump(player, ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$scanned(pos));
        double energy = MekanismTweaks.atomicDisassemblerUnifiedVeinCalc ? MiningPower.veinEnergy(getDestroyEnergy(getBaseDestroyEnergy(silk), hardness), limit, waves.count() % limit + 1, 1)
                : original.call(module, moduleContainer, stack, hardness, silk, veinDistance);
        return energy * jump * jump;
    }

    @Inject(method = "breakOreBlock", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekatool/AutomaticOreMiningDropRedirector;runAtPlayer(Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/util/math/BlockPos;Ljava/lang/Runnable;)V"))
    private void rememberMined(CallbackInfoReturnable<?> cir, @Local(argsOnly = true) EntityPlayerMP player, @Local(argsOnly = true) BlockPos pos) {
        nin$waves(player).mined(pos, ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$scanned(pos));
    }

    @WrapOperation(method = "findScannedOreVeinCandidates", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/BlockPos;getAllInBoxMutable(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/BlockPos;)Ljava/lang/Iterable;", remap = true))
    private Iterable<?> chainAsVeins(BlockPos from, BlockPos to, Operation<Iterable<?>> original, @Local(ordinal = 0) BlockPos pos) {
        return OreMiningWaves.neighbors(pos);
    }

    @WrapWithCondition(method = "findScannedOreVeinCandidates", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/MekaLightningEffectHelper;renderBlockChain(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/BlockPos;II)V"))
    private boolean strikeVeinsTogether(World world, BlockPos from, BlockPos to, int seed, int color) {
        return false;
    }

    @WrapWithCondition(method = "mineOreTarget", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/MekaLightningEffectHelper;renderBlockImpact(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;II)V"))
    private boolean strikeMinedTogether(World world, BlockPos pos, int seed, int color) {
        return false;
    }

    @Unique
    private static OreMiningWaves nin$waves(EntityPlayerMP player) {
        return ((OreMiningWaves.Holder) AutomaticOreMiningTracker.getState(player)).nin$waves();
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = AutomaticOreMiningTracker.MineState.class, remap = false)
class OreMiningState implements OreMiningWaves.Holder {

    @Unique private OreMiningWaves nin$waves;

    @Override
    public OreMiningWaves nin$waves() {
        if (nin$waves == null) nin$waves = new OreMiningWaves();
        return nin$waves;
    }

    @Override
    public void nin$waves(OreMiningWaves waves) {
        nin$waves = waves;
    }

    @Inject(method = "resetForDimension", at = @At("HEAD"))
    private void forgetWaves(int dimensionId, CallbackInfo ci) {
        nin$waves().clear();
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = AutomaticOreMiningTracker.class, remap = false)
abstract class OreMiningTicking {

    @Shadow public static boolean hasState(EntityPlayerMP player) { throw new AssertionError(); }
    @Shadow public static AutomaticOreMiningTracker.MineState getState(EntityPlayerMP player) { throw new AssertionError(); }

    @ModifyReturnValue(method = "getState", at = @At("RETURN"))
    private static AutomaticOreMiningTracker.MineState giveTicking(AutomaticOreMiningTracker.MineState state) {
        AutomaticOreMiningTracker.MineState ticking = ((OreMiningWaves.Holder) state).nin$waves().ticking();
        return ticking == null ? state : ticking;
    }

    @Inject(method = "cancel", at = @At("HEAD"))
    private static void cancelWaves(EntityPlayerMP player, CallbackInfo ci) {
        if (hasState(player)) ((OreMiningWaves.Holder) getState(player)).nin$waves().cancel(player);
    }

}
