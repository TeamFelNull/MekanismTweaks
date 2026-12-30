package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerContinuousMining;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.MiningAim;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemAtomicDisassembler.Mode;
import mekanism.mekasuit.common.config.MekaSuitConfig;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.common.ForgeHooks;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
class AtomicDisassemblerContinuousClick {

    @Shadow public EntityPlayerSP player;
    @Shadow public PlayerControllerMP playerController;
    @Shadow public RayTraceResult objectMouseOver;
    @Shadow public GameSettings gameSettings;

    @Unique private boolean nin$heldAttack;
    @Unique private boolean nin$burstMining;
    @Unique private long nin$sampleTime;
    @Unique private final MiningAim nin$aim = new MiningAim();
    @Unique private EntityPlayerSP nin$lastAimPlayer;

    @Inject(method = "sendClickBlockToController", at = @At("HEAD"), cancellable = true)
    private void continueMining(boolean leftClick, CallbackInfo ci) {
        boolean continued = nin$heldAttack && leftClick;
        nin$heldAttack = leftClick;
        boolean burst = continued && player != null && !player.isHandActive() && (AtomicDisassemblerContinuousMining.canStart(player, objectMouseOver)
                || nin$burstMining && AtomicDisassemblerContinuousMining.limit(player.getHeldItemMainhand()) > 1
                && (objectMouseOver == null || objectMouseOver.typeOfHit == RayTraceResult.Type.MISS));
        if (burst) {
            if (!nin$burstMining) playerController.resetBlockRemoving();
            ci.cancel();
        }
        nin$burstMining = burst;
    }

    @Inject(method = "runGameLoop", at = @At("TAIL"))
    private void sampleMiningAim(CallbackInfo ci) {
        long now = System.nanoTime();
        long elapsed = nin$sampleTime == 0 ? 0 : Math.min(now - nin$sampleTime, 50_000_000L);
        nin$sampleTime = now;

        Minecraft game = (Minecraft) (Object) this;
        int key = gameSettings.keyBindAttack.getKeyCode();
        boolean pressed = key < 0 ? Mouse.isButtonDown(key + 100) : key > 0 && key < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(key);
        if (!pressed || game.currentScreen != null || !game.inGameHasFocus || game.isGamePaused()) {
            nin$heldAttack = false;
            nin$burstMining = false;
            nin$lastAimPlayer = null;
            return;
        }
        if (player == null) return;
        float yaw = MathHelper.wrapDegrees(player.rotationYaw), pitch = player.rotationPitch;
        if (player != nin$lastAimPlayer) nin$aim.reset(yaw, pitch);
        nin$lastAimPlayer = player;
        if (!nin$burstMining || objectMouseOver != null && objectMouseOver.typeOfHit == RayTraceResult.Type.ENTITY) {
            nin$aim.reset(yaw, pitch);
            return;
        }

        // Credit within the held tick follows the local input even between game ticks.
        int limit = AtomicDisassemblerContinuousMining.limit(player.getHeldItemMainhand());
        int requested = nin$aim.request(elapsed, limit);
        if (requested == 0 && (yaw != nin$aim.yaw() || pitch != nin$aim.pitch())) requested = 1;
        if (requested > 0) {
            MekanismTweaks.network.sendToServer(new AtomicDisassemblerContinuousMining.Message(nin$aim.yaw(), nin$aim.pitch(), yaw, pitch, requested));
            nin$aim.submitted(yaw, pitch);
            if (!player.isSwingInProgress && objectMouseOver != null && objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK)
                player.swingArm(EnumHand.MAIN_HAND);
        }
    }

}

@Mixin(PlayerInteractionManager.class)
class AtomicDisassemblerContinuousFirstClick {

    @Shadow public EntityPlayerMP player;

    @Inject(method = "onBlockClicked", at = @At("HEAD"))
    private void markPressTick(BlockPos pos, EnumFacing face, CallbackInfo ci) {
        AtomicDisassemblerContinuousMining.startedMining(player);
    }

    @Inject(method = "updateBlockRemoving", at = @At("HEAD"))
    private void settlePreviousTick(CallbackInfo ci) {
        AtomicDisassemblerContinuousMining.finishPreviousTick(player);
    }

    @WrapMethod(method = "tryHarvestBlock")
    private boolean chargeActivation(BlockPos pos, Operation<Boolean> original) {
        return AtomicDisassemblerContinuousMining.measureHarvest(player, () -> original.call(pos));
    }

}

/** Its mining by its mode's efficiency under Efficiency, a block taking its hardness times 30, or 100 when it cannot harvest it, as vanilla's mining. */
@Mixin(value = ItemAtomicDisassembler.class, remap = false)
abstract class AtomicDisassemblerContinuousTool implements MiningTool {

    @Shadow protected abstract int getDestroyEnergy(ItemStack itemStack, float hardness);

    @Shadow public abstract Mode getMode(ItemStack itemStack);

    @Override
    public double nin$miningWork(EntityPlayer player, ItemStack stack, IBlockState state, BlockPos pos) {
        float hardness = state.getBlockHardness(player.world, pos);
        if (hardness < 0 || !Float.isFinite(hardness) || ForgeHooks.blockStrength(state, player, player.world, pos) < 1) return Double.POSITIVE_INFINITY;
        int efficiency = EnchantmentEffect.disassemblerEfficiency(stack, getMode(stack).getEfficiency());
        return hardness * (ForgeHooks.canHarvestBlock(state.getBlock(), player, player.world, pos) ? 30D : 100D) / efficiency;
    }

    @Override
    public double nin$breakEnergy(EntityPlayer player, ItemStack stack, IBlockState state, BlockPos pos) {
        return AtomicDisassemblerEnergy.breakEnergy(getDestroyEnergy(stack, state.getBlockHardness(player.world, pos)), state, player, player.world, pos);
    }

}

/** Its energy as the Atomic Disassembler's, by the rate of its mining usage. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
abstract class MekaToolContinuousTool implements MiningTool {

    @Override
    public double nin$breakEnergy(EntityPlayer player, ItemStack stack, IBlockState state, BlockPos pos) {
        long cost = MekaToolModuleHelper.getMiningEnergyCost(stack, state.getBlockHardness(player.world, pos));
        long rate = MekaToolModuleHelper.hasSilkTouch(stack) ? MekaSuitConfig.toolSilkMiningUsage : MekaSuitConfig.toolMiningUsage;
        return AtomicDisassemblerEnergy.breakEnergy(cost, rate, ((ItemMekaTool) (Object) this).getEnergy(stack), state, player, player.world, pos,
                MekanismTweaks.atomicDisassemblerAdaptive);
    }

}
