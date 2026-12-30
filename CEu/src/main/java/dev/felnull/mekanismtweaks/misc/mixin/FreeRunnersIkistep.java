package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.Ikistep;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.energy.IEnergizedItem;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.gear.IModule;
import mekanism.common.CommonPlayerTickHandler;
import mekanism.common.MekanismModules;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.content.gear.mekasuit.ModuleHydraulicPropulsionUnit;
import mekanism.common.item.ItemFreeRunners;
import mekanism.common.item.armor.ItemMekaSuitBoots;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.CPacketPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
class FreeRunnersIkistep {

    @Shadow
    protected void updateFallState(double y, boolean onGroundIn, IBlockState state, BlockPos pos) {
    }

    /** Free Runners step up as high as Ikistep says, besides what other mods add to the step height; Mekanism setting it would undo those. */
    @ModifyExpressionValue(method = "move", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;stepHeight:F"))
    private float freeRunnersStep(float stepHeight, @Share("stepBoost") LocalFloatRef stepBoost) {
        if (!((Object) this instanceof EntityPlayer)) return stepHeight;
        EntityPlayer player = (EntityPlayer) (Object) this;
        float boost = nin$stepBoost(player, stepBoost);
        if (boost <= 0 || player.isSneaking() && !MekanismTweaks.ikistepSneaking) return stepHeight;
        float base = Ikistep.baseStep(player, stepHeight, boost);
        if (!player.world.isRemote || !player.isUser()) return base; // The client moves its player.
        return Ikistep.step(player, player.getItemStackFromSlot(EntityEquipmentSlot.FEET), base, Minecraft.getMinecraft().gameSettings.keyBindJump.isKeyDown());
    }

    /** With IkistepMidair, Free Runners step up in midair too, not only on the ground or on landing. */
    @ModifyExpressionValue(method = "move", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;onGround:Z", ordinal = 1)) // The step's; sneaking reads it before.
    private boolean stepInMidair(boolean onGround, @Share("midair") LocalBooleanRef midair, @Share("stepBoost") LocalFloatRef stepBoost) {
        if (onGround || !MekanismTweaks.ikistepMidair || !((Object) this instanceof EntityPlayer)) return onGround;
        EntityPlayer player = (EntityPlayer) (Object) this;
        float boost = nin$stepBoost(player, stepBoost);
        float base = boost < 0 ? 0 : Ikistep.baseStep(player, player.stepHeight, boost);
        double ground = boost < 0 ? Double.POSITIVE_INFINITY : Ikistep.distanceToGround(player, base * MekanismTweaks.ikistepAutoHeight);
        boolean explicit = player.world.isRemote && player.isUser() && Minecraft.getMinecraft().gameSettings.keyBindJump.isKeyDown();
        midair.set(player.world.isRemote && player.isUser() && boost > 0 && (!player.isSneaking() || MekanismTweaks.ikistepSneaking)
                && (explicit || ground < base * MekanismTweaks.ikistepAutoHeight));
        return midair.get();
    }

    /** Bill the extra rise only when the step moved farther horizontally than the normal path. */
    @Expression("@(? * ? + ? * ? >= ? * ? + ? * ?)")
    @ModifyExpressionValue(method = "move", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean reportStep(boolean restoreMovement, @Local(ordinal = 0) AxisAlignedBB axisalignedbb,
                               @Share("midair") LocalBooleanRef midair, @Share("stepBoost") LocalFloatRef stepBoost) {
        if (restoreMovement || !((Object) this instanceof EntityPlayer)) return restoreMovement;
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!player.world.isRemote || !player.isUser()) return restoreMovement;
        float boost = nin$stepBoost(player, stepBoost);
        if (boost <= 0 || player.isSneaking() && !MekanismTweaks.ikistepSneaking) return restoreMovement;

        if (midair.get() && player.fallDistance > 0) { // The fall ends where it kicks off the air, on both sides, not where the step up takes it.
            Ikistep.kickOff(player, axisalignedbb);
            BlockPos pos = new BlockPos(player.posX, axisalignedbb.minY - 0.2, player.posZ);
            updateFallState(0, true, player.world.getBlockState(pos), pos);
        }

        float rise = (float) (player.getEntityBoundingBox().minY - axisalignedbb.minY);
        if (midair.get() || rise > Ikistep.baseStep(player, player.stepHeight, boost) + 0.001F) {
            MekanismTweaks.network.sendToServer(new Ikistep.StepMessage(rise, Minecraft.getMinecraft().gameSettings.keyBindJump.isKeyDown(), midair.get()));
        }
        return restoreMovement;
    }

    @Unique
    private float nin$stepBoost(EntityPlayer player, LocalFloatRef cached) {
        if (cached.get() == 0) {
            float boost = Ikistep.stepBoost(player.getItemStackFromSlot(EntityEquipmentSlot.FEET));
            cached.set(boost > 0 ? boost : -1);
        }
        return cached.get();
    }

}

@Mixin(value = CommonPlayerTickHandler.class, remap = false)
class FreeRunnersIkistepCommon {

    /** Ikistep applies step assist during Entity.move. */
    @ModifyConstant(method = "getStepBoost", constant = @Constant(floatValue = 0.5F))
    private static float keepFreeRunnersStepHeight(float boost) {
        return MekanismTweaks.enableIkistep ? 0 : boost;
    }

    @ModifyExpressionValue(method = "getStepBoost", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/mekasuit/ModuleHydraulicPropulsionUnit;getStepHeight()F"))
    private static float keepMekaSuitStepHeight(float boost) {
        return MekanismTweaks.enableIkistep ? 0 : boost;
    }

}

@Mixin(value = ItemFreeRunners.class, remap = false)
abstract class IkistepFreeRunners implements Ikistep.Equipment {

    @Override
    public float nin$stepBoost(ItemStack boots) {
        ItemFreeRunners item = (ItemFreeRunners) (Object) this;
        return item.getMode(boots).providesStepBoost() ? 0.5F : 0;
    }

    @Override
    public double nin$fallEnergyPerDamage() {
        return MekanismConfig.current().mekce.freeRunnerFallEnergyCost.val() * MekanismConfig.current().mekce.freeRunnerFallDamageRatio.val();
    }

    @Override
    public double nin$energy(ItemStack boots) {
        return ((IEnergizedItem) (Object) this).getEnergy(boots);
    }

    @Override
    public void nin$energy(ItemStack boots, double energy) {
        ((IEnergizedItem) (Object) this).setEnergy(boots, energy);
    }

}

@Mixin(value = ItemMekaSuitBoots.class, remap = false)
abstract class IkistepMekaSuitBoots implements Ikistep.Equipment {

    @Override
    public float nin$stepBoost(ItemStack boots) {
        IModule<ModuleHydraulicPropulsionUnit> module = ModuleHelper.get().load(boots, MekanismModules.HYDRAULIC_PROPULSION_UNIT);
        return module != null && module.isEnabled() ? module.getCustomInstance().getStepHeight() : 0;
    }

    @Override
    public double nin$fallEnergyPerDamage() {
        return MekanismConfig.current().meka.mekaSuitEnergyUsageFall.val() * MekanismConfig.current().meka.mekaSuitFallDamageRatio.val();
    }

    @Override
    public double nin$energy(ItemStack boots) {
        return StorageUtils.getEnergyContainer(boots, 0).getEnergy();
    }

    @Override
    public void nin$energy(ItemStack boots, double energy) {
        IEnergyContainer container = StorageUtils.getEnergyContainer(boots, 0);
        container.extract(container.getEnergy() - energy, Action.EXECUTE, AutomationType.MANUAL);
    }

}

@Mixin(EntityLivingBase.class)
class FreeRunnersIkistepKick {

    /** A player landing on air without moving kicks off the air before a step up (IkistepMidair): the landing shows its dust, as white stained glass's. */
    @ModifyExpressionValue(method = "updateFallState", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;isAir(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z", remap = false))
    private boolean kickOffAir(boolean air, @Local(argsOnly = true) double y, @Share("kick") LocalBooleanRef kick) {
        kick.set(MekanismTweaks.enableIkistep && MekanismTweaks.ikistepMidair && air && y == 0 && (Object) this instanceof EntityPlayerMP
                && Ikistep.isAirStep((EntityPlayer) (Object) this));
        return air && !kick.get();
    }

    @ModifyExpressionValue(method = "updateFallState", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;getStateId(Lnet/minecraft/block/state/IBlockState;)I"))
    private int kickDust(int stateId, @Share("kick") LocalBooleanRef kick) {
        return kick.get() ? Block.getStateId(Blocks.STAINED_GLASS.getDefaultState().withProperty(BlockStainedGlass.COLOR, EnumDyeColor.WHITE)) : stateId;
    }

}

@Mixin(NetHandlerPlayServer.class)
class FreeRunnersIkistepServer {

    @Shadow public EntityPlayerMP player;

    @Unique private float nin$step; // The rise of the move being checked, paid for with Free Runners; -1 if not paid for.
    @Unique private boolean nin$explicitStep;

    @Inject(method = "processPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V", shift = At.Shift.AFTER))
    private void takeStep(CPacketPlayer packetIn, CallbackInfo ci) {
        Ikistep.Step step = Ikistep.takeStep(player);
        nin$step = step == null ? 0 : step.rise;
        nin$explicitStep = step != null && step.explicit;
    }

    /** A step up paid for may move the player farther than the server allows a move, by its height. */
    @WrapOperation(method = "processPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;handleFalling(DZ)V"))
    private void chargeAcceptedStep(EntityPlayerMP player, double rise, boolean onGround, Operation<Void> original) {
        if (nin$step > 0 && rise > 0) {
            float accepted = (float) Math.min(rise, nin$step);
            if (Ikistep.payForStep(player, accepted, nin$explicitStep, true)) Ikistep.kickStep(player, accepted);
        }
        original.call(player, rise, onGround);
    }

    @ModifyConstant(method = "processPlayer", constant = @Constant(floatValue = 100.0F))
    private float allowStep(float maxDistanceSquared) {
        return nin$step > 0 ? (float) Math.pow(Math.sqrt(maxDistanceSquared) + nin$step, 2) : maxDistanceSquared;
    }

    /** One not paid for is taken back, as a wrong move. */
    @Expression("? > 0.0625")
    @ModifyExpressionValue(method = "processPlayer", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean refuseStep(boolean movedWrongly) {
        return movedWrongly || nin$step < 0;
    }

}

@Mixin(EntityPlayerSP.class)
class FreeRunnersAirJump {

    @Unique private boolean nin$jumpKeyDown;

    @Inject(method = "onLivingUpdate", at = @At("HEAD"))
    private void airJump(CallbackInfo ci) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        boolean jumpKeyDown = Minecraft.getMinecraft().gameSettings.keyBindJump.isKeyDown();
        boolean jumpPressed = jumpKeyDown && !nin$jumpKeyDown;
        nin$jumpKeyDown = jumpKeyDown;
        if (!jumpPressed) return;
        boolean enabled = MekanismTweaks.enableIkistep && MekanismTweaks.ikistepMidair;
        boolean airborne = !player.onGround;
        boolean canPay = enabled && airborne && Ikistep.canPayForAirJump(player);
        Ikistep.logAirJump("client", player, enabled, airborne, canPay);
        if (!canPay) return;
        player.fallDistance = 0;
        player.jump();
        MekanismTweaks.network.sendToServer(new Ikistep.AirJumpMessage());
    }

}
