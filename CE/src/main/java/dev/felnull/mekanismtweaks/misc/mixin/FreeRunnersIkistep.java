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
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.CPacketPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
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
    protected void updateFallState(double y, boolean onGroundIn, IBlockState state, BlockPos pos) {
    }

    /** Free Runners step up as high as Ikistep says, besides what other mods add to the step height; Mekanism setting it would undo those. */
    @ModifyExpressionValue(method = "move", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;stepHeight:F"))
    private float freeRunnersStep(float stepHeight) {
        if (!((Object) this instanceof EntityPlayer)) return stepHeight;
        EntityPlayer player = (EntityPlayer) (Object) this;
        ItemStack freeRunners = Ikistep.freeRunners(player);
        if (freeRunners == null) return stepHeight;
        float base = Ikistep.baseStep(player, stepHeight);
        if (!player.world.isRemote || !player.isUser()) return base; // The client moves its player.
        return player.isSneaking() && !MekanismTweaks.ikistepSneaking ? stepHeight
                : Ikistep.step(player, freeRunners, base, Minecraft.getMinecraft().gameSettings.keyBindJump.isKeyDown());
    }

    /** With IkistepMidair, Free Runners step up in midair too, not only on the ground or on landing. */
    @ModifyExpressionValue(method = "move", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;onGround:Z", ordinal = 1)) // The step's; sneaking reads it before.
    private boolean stepInMidair(boolean onGround, @Share("midair") LocalBooleanRef midair) {
        if (onGround || !MekanismTweaks.ikistepMidair || !((Object) this instanceof EntityPlayer)) return onGround;
        EntityPlayer player = (EntityPlayer) (Object) this;
        ItemStack boots = Ikistep.freeRunners(player);
        float base = boots == null ? 0 : Ikistep.baseStep(player, player.stepHeight);
        double ground = boots == null ? Double.POSITIVE_INFINITY : Ikistep.distanceToGround(player);
        boolean explicit = player.world.isRemote && player.isUser() && Minecraft.getMinecraft().gameSettings.keyBindJump.isKeyDown();
        midair.set(player.world.isRemote && player.isUser() && boots != null
                && (!player.isSneaking() || MekanismTweaks.ikistepSneaking)
                && (explicit || ground < base * MekanismTweaks.ikistepAutoHeight));
        return midair.get();
    }

    /** Bill the extra rise only when the step moved farther horizontally than the normal path. */
    @Expression("@(? * ? + ? * ? >= ? * ? + ? * ?)")
    @ModifyExpressionValue(method = "move", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean reportStep(boolean restoreMovement, @Local(ordinal = 0) AxisAlignedBB axisalignedbb, @Share("midair") LocalBooleanRef midair) {
        if (restoreMovement || !((Object) this instanceof EntityPlayer)) return restoreMovement;
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!player.world.isRemote || !player.isUser() || Ikistep.freeRunners(player) == null) return restoreMovement;

        if (midair.get() && player.fallDistance > 0) { // The fall ends where it kicks off the air, on both sides, not where the step up takes it.
            Ikistep.kickOff(player, axisalignedbb);
            BlockPos pos = new BlockPos(player.posX, axisalignedbb.minY - 0.2, player.posZ);
            updateFallState(0, true, player.world.getBlockState(pos), pos);
        }

        float rise = (float) (player.getEntityBoundingBox().minY - axisalignedbb.minY);
        if (midair.get() || rise > Ikistep.baseStep(player, player.stepHeight) + 0.001F) {
            MekanismTweaks.network.sendToServer(new Ikistep.StepMessage(rise, Minecraft.getMinecraft().gameSettings.keyBindJump.isKeyDown(), midair.get()));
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
    @WrapWithCondition(method = "tickStart", at = @At(value = "FIELD", target = "Lnet/minecraft/client/entity/EntityPlayerSP;stepHeight:F", opcode = Opcodes.PUTFIELD, remap = true))
    private boolean keepStepHeight(EntityPlayerSP instance, float stepHeight) {
        return !MekanismTweaks.enableIkistep;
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
