package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.Ikistep;
import mekanism.client.ClientTickHandler;
import mekanism.common.CommonPlayerTickHandler;
import net.minecraft.block.Block;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.util.AxisAlignedBB;
import org.objectweb.asm.Opcodes;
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
    protected void updateFallState(double distanceFallenThisTick, boolean isOnGround) {
    }

    /** Free Runners step up as high as Ikistep says, besides what other mods add to the step height; Mekanism setting it would undo those. */
    @ModifyExpressionValue(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;stepHeight:F"))
    private float freeRunnersStep(float stepHeight) {
        if (!((Object) this instanceof EntityPlayer)) return stepHeight;
        EntityPlayer player = (EntityPlayer) (Object) this;
        ItemStack freeRunners = Ikistep.freeRunners(player);
        if (freeRunners == null) return stepHeight;
        float base = Ikistep.baseStep(player, stepHeight);
        if (!player.worldObj.isRemote || !(player instanceof EntityClientPlayerMP)) return base; // The client moves its player.
        return player.isSneaking() && !MekanismTweaks.ikistepSneaking ? stepHeight
                : Ikistep.step(player, freeRunners, base, Minecraft.getMinecraft().gameSettings.keyBindJump.getIsKeyPressed());
    }

    /** With IkistepMidair, Free Runners step up in midair too, not only on the ground or on landing. */
    @ModifyExpressionValue(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;onGround:Z", ordinal = 1)) // The step's; sneaking reads it before.
    private boolean stepInMidair(boolean onGround, @Share("midair") LocalBooleanRef midair) {
        if (onGround || !MekanismTweaks.ikistepMidair || !((Object) this instanceof EntityPlayer)) return onGround;
        EntityPlayer player = (EntityPlayer) (Object) this;
        ItemStack boots = Ikistep.freeRunners(player);
        float base = boots == null ? 0 : Ikistep.baseStep(player, player.stepHeight);
        double ground = boots == null ? Double.POSITIVE_INFINITY : Ikistep.distanceToGround(player);
        boolean explicit = player.worldObj.isRemote && player instanceof EntityClientPlayerMP && Minecraft.getMinecraft().gameSettings.keyBindJump.getIsKeyPressed();
        midair.set(player.worldObj.isRemote && player instanceof EntityClientPlayerMP && boots != null
                && (!player.isSneaking() || MekanismTweaks.ikistepSneaking)
                && (explicit || ground < base * MekanismTweaks.ikistepAutoHeight));
        return midair.get();
    }

    /** Bill the extra rise only when the step moved farther horizontally than the normal path. */
    @Expression("@(? * ? + ? * ? >= ? * ? + ? * ?)")
    @ModifyExpressionValue(method = "moveEntity", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean reportStep(boolean restoreMovement, @Local(ordinal = 0) AxisAlignedBB axisalignedbb, @Share("midair") LocalBooleanRef midair) {
        if (restoreMovement || !((Object) this instanceof EntityPlayer)) return restoreMovement;
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!player.worldObj.isRemote || !(player instanceof EntityClientPlayerMP) || Ikistep.freeRunners(player) == null) return restoreMovement;

        if (midair.get() && player.fallDistance > 0) { // The fall ends where it kicks off the air, on both sides, not where the step up takes it.
            Ikistep.kickOff(player, axisalignedbb);
            updateFallState(0, true);
        }

        float rise = (float) (player.boundingBox.minY - axisalignedbb.minY);
        if (midair.get() || rise > Ikistep.baseStep(player, player.stepHeight) + 0.001F) {
            MekanismTweaks.network.sendToServer(new Ikistep.StepMessage(rise, Minecraft.getMinecraft().gameSettings.keyBindJump.getIsKeyPressed(), midair.get()));
        }
        return restoreMovement;
    }

}

@Mixin(value = CommonPlayerTickHandler.class, remap = false)
class FreeRunnersIkistepCommon {

    /** Mekanism's setting and putting back of the step height is left out, as FreeRunnersIkistep adds to it instead. */
    @WrapWithCondition(method = "tickEnd", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/player/EntityPlayer;stepHeight:F", opcode = Opcodes.PUTFIELD, remap = true))
    private boolean keepStepHeight(EntityPlayer instance, float stepHeight) {
        return !MekanismTweaks.enableIkistep;
    }

}

@Mixin(value = ClientTickHandler.class, remap = false)
class FreeRunnersIkistepClient {

    /** As FreeRunnersIkistepCommon, for the client's player. */
    @WrapWithCondition(method = "tickStart", at = @At(value = "FIELD", target = "Lnet/minecraft/client/entity/EntityClientPlayerMP;stepHeight:F", opcode = Opcodes.PUTFIELD, remap = true))
    private boolean keepStepHeight(EntityClientPlayerMP instance, float stepHeight) {
        return !MekanismTweaks.enableIkistep;
    }

}

@Mixin(EntityLivingBase.class)
class FreeRunnersIkistepKick {

    /** A player landing on air without moving kicks off the air before a step up (IkistepMidair): the landing shows its dust, as white stained glass's (FreeRunnersIkistepKickClient). */
    @Expression("?.?() == ?")
    @ModifyExpressionValue(method = "updateFallState", at = @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 1)) // The block's material; isInWater is read before.
    private boolean kickOffAir(boolean air, @Local(argsOnly = true) double distanceFallenThisTick) {
        return air && !(MekanismTweaks.enableIkistep && MekanismTweaks.ikistepMidair && distanceFallenThisTick == 0
                && (Object) this instanceof EntityPlayerMP && Ikistep.isAirStep((EntityPlayer) (Object) this));
    }

}

@Mixin(RenderGlobal.class)
class FreeRunnersIkistepKickClient {

    @ModifyExpressionValue(method = "playAuxSFX", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(FF)F", remap = false))
    private float kickAmount(float amount, @Local(argsOnly = true, ordinal = 4) int data) {
        return data < 0 ? 0.2F - data / 150F : amount;
    }

    /** A landing on air, which vanilla never tells, is a kick off the air (FreeRunnersIkistepKick): its dust shows as white stained glass's. */
    @Expression("?.?() != ?")
    @ModifyExpressionValue(method = "playAuxSFX", at = @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 1)) // The landing's; breaking a block reads it before.
    private boolean kickOffAir(boolean solid, @Local(argsOnly = true, ordinal = 4) int data, @Share("kick") LocalBooleanRef kick) {
        if (!MekanismTweaks.enableIkistep || data >= 0) return solid;
        kick.set(!solid);
        return true;
    }

    @ModifyExpressionValue(method = "playAuxSFX", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;getIdFromBlock(Lnet/minecraft/block/Block;)I"))
    private int kickDust(int id, @Share("kick") LocalBooleanRef kick) {
        return kick.get() ? Block.getIdFromBlock(Blocks.stained_glass) : id; // Its metadata, 0 as air's, is white.
    }

}

@Mixin(NetHandlerPlayServer.class)
class FreeRunnersIkistepServer {

    @Shadow public EntityPlayerMP playerEntity;

    @Unique private float nin$step; // The rise of the move being checked, paid for with Free Runners; -1 if not paid for.
    @Unique private boolean nin$explicitStep;

    @Inject(method = "processPlayer", at = @At("HEAD"))
    private void takeStep(C03PacketPlayer packetIn, CallbackInfo ci) {
        Ikistep.Step step = Ikistep.takeStep(playerEntity);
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

    @ModifyConstant(method = "processPlayer", constant = @Constant(doubleValue = 100.0))
    private double allowStep(double maxDistanceSquared) {
        return nin$step > 0 ? Math.pow(Math.sqrt(maxDistanceSquared) + nin$step, 2) : maxDistanceSquared;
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
        boolean jumpKeyDown = Minecraft.getMinecraft().gameSettings.keyBindJump.getIsKeyPressed();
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
