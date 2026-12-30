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
import mekanism.mekasuit.common.config.MekaSuitConfig;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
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

    @Shadow public EntityClientPlayerMP thePlayer;
    @Shadow public PlayerControllerMP playerController;
    @Shadow public MovingObjectPosition objectMouseOver;
    @Shadow public GameSettings gameSettings;

    @Unique private boolean nin$heldAttack;
    @Unique private boolean nin$burstMining;
    @Unique private long nin$sampleTime;
    @Unique private final MiningAim nin$aim = new MiningAim();
    @Unique private EntityClientPlayerMP nin$lastAimPlayer;

    @Inject(method = "sendClickBlockToController", at = @At("HEAD"), cancellable = true)
    private void continueMining(boolean leftClick, CallbackInfo ci) {
        boolean continued = nin$heldAttack && leftClick;
        nin$heldAttack = leftClick;
        boolean burst = continued && thePlayer != null && !thePlayer.isUsingItem() && (AtomicDisassemblerContinuousMining.canStart(thePlayer, objectMouseOver)
                || nin$burstMining && AtomicDisassemblerContinuousMining.limit(thePlayer.getHeldItem()) > 1
                && (objectMouseOver == null || objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.MISS));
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
        if (thePlayer == null) return;
        float yaw = MathHelper.wrapAngleTo180_float(thePlayer.rotationYaw), pitch = thePlayer.rotationPitch;
        if (thePlayer != nin$lastAimPlayer) nin$aim.reset(yaw, pitch);
        nin$lastAimPlayer = thePlayer;
        if (!nin$burstMining || objectMouseOver != null && objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) {
            nin$aim.reset(yaw, pitch);
            return;
        }

        // Credit within the held tick follows the local input even between game ticks.
        int limit = AtomicDisassemblerContinuousMining.limit(thePlayer.getHeldItem());
        int requested = nin$aim.request(elapsed, limit);
        if (requested == 0 && (yaw != nin$aim.yaw() || pitch != nin$aim.pitch())) requested = 1;
        if (requested > 0) {
            MekanismTweaks.network.sendToServer(new AtomicDisassemblerContinuousMining.Message(nin$aim.yaw(), nin$aim.pitch(), yaw, pitch, requested));
            nin$aim.submitted(yaw, pitch);
            if (!thePlayer.isSwingInProgress && objectMouseOver != null && objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK)
                thePlayer.swingItem();
        }
    }

}

@Mixin(ItemInWorldManager.class)
class AtomicDisassemblerContinuousFirstClick {

    @Shadow public EntityPlayerMP thisPlayerMP;

    @Inject(method = "onBlockClicked", at = @At("HEAD"))
    private void markPressTick(int x, int y, int z, int face, CallbackInfo ci) {
        AtomicDisassemblerContinuousMining.startedMining(thisPlayerMP);
    }

    @WrapMethod(method = "tryHarvestBlock")
    private boolean chargeActivation(int x, int y, int z, Operation<Boolean> original) {
        return AtomicDisassemblerContinuousMining.measureHarvest(thisPlayerMP, () -> original.call(x, y, z));
    }

}

/** Its mining by its efficiency under Efficiency, a block taking its hardness times 30, or 100 when it cannot harvest it, as vanilla's mining. */
@Mixin(value = ItemAtomicDisassembler.class, remap = false)
abstract class AtomicDisassemblerContinuousTool implements MiningTool {

    @Override
    public double nin$miningWork(EntityPlayer player, ItemStack stack, Block block, int x, int y, int z) {
        World world = player.worldObj;
        float hardness = block.getBlockHardness(world, x, y, z);
        if (hardness < 0 || !Float.isFinite(hardness) || ForgeHooks.blockStrength(block, player, world, x, y, z) < 1) return Double.POSITIVE_INFINITY;
        return hardness * (ForgeHooks.canHarvestBlock(block, player, world.getBlockMetadata(x, y, z)) ? 30D : 100D) / nin$efficiency(stack);
    }

    @Override
    public double nin$breakEnergy(EntityPlayer player, ItemStack stack, Block block, int x, int y, int z) {
        double cost = AtomicDisassemblerContinuousMining.energyPerEfficiency((ItemAtomicDisassembler) (Object) this) * nin$efficiency(stack);
        if (block.getBlockHardness(player.worldObj, x, y, z) == 0) cost /= 2;
        return AtomicDisassemblerEnergy.breakEnergy(cost, block, player, player.worldObj, x, y, z);
    }

    @Override
    public boolean nin$hitsByAttack() {
        return false; // Mekanism 9's hits again in hitEntity, measured there (AtomicDisassemblerAdaptive).
    }

    @Unique
    private int nin$efficiency(ItemStack stack) {
        return EnchantmentEffect.disassemblerEfficiency(stack, ((ItemAtomicDisassembler) (Object) this).getEfficiency(stack));
    }

}

/** Its energy as the Atomic Disassembler's, by the rate of its mining usage. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
abstract class MekaToolContinuousTool implements MiningTool {

    @Override
    public double nin$breakEnergy(EntityPlayer player, ItemStack stack, Block block, int x, int y, int z) {
        long cost = MekaToolModuleHelper.getMiningEnergyCost(stack, block.getBlockHardness(player.worldObj, x, y, z));
        long rate = MekaToolModuleHelper.hasSilkTouch(stack) ? MekaSuitConfig.toolSilkMiningUsage : MekaSuitConfig.toolMiningUsage;
        return AtomicDisassemblerEnergy.breakEnergy(cost, rate, ((ItemMekaTool) (Object) this).getEnergy(stack), block, player, player.worldObj, x, y, z,
                MekanismTweaks.atomicDisassemblerAdaptive);
    }

}
