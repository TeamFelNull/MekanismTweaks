package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.MiningEffects;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemMekaTool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerInteractionManager.class)
abstract class AtomicDisassemblerCollectDrops {

    @Shadow public World world;
    @Shadow public EntityPlayerMP player;

    @WrapMethod(method = "tryHarvestBlock")
    private boolean collectVeinDrops(BlockPos pos, Operation<Boolean> original) {
        if (!MekanismTweaks.enableGabaAna) return original.call(pos);
        Item item = player.getHeldItemMainhand().getItem();
        if (!(item instanceof MiningTool)) return original.call(pos);
        return MiningEffects.harvest(player, world, pos,
                () -> AtomicDisassemblerDrops.harvest(world, pos.getX(), pos.getY(), pos.getZ(), GabaAna.of(player).gather, () -> original.call(pos)));
    }

    @WrapWithCondition(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playEvent(Lnet/minecraft/entity/player/EntityPlayer;ILnet/minecraft/util/math/BlockPos;I)V"))
    private boolean showByMiningEffects(World world, EntityPlayer player, int event, BlockPos pos, int data) {
        return !MiningEffects.mining(player, pos);
    }

    /** Spawn the merged stacks while the player's harvest is still active. */
    @Inject(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/management/PlayerInteractionManager;isCreative()Z", ordinal = 1))
    private void offerGatheredItems(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        AtomicDisassemblerDrops.spawnGatheredItems(world, pos.getX(), pos.getY(), pos.getZ());
    }

}

@Mixin(World.class)
abstract class AtomicDisassemblerDropSpawn {

    @Inject(method = "spawnEntity", at = @At(value = "NEW", target = "net/minecraftforge/event/entity/EntityJoinWorldEvent", remap = false), cancellable = true)
    private void queueVeinDrop(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (AtomicDisassemblerDrops.capture((World) (Object) this, entity)) cir.setReturnValue(true);
    }

}

@Mixin(EntityItem.class)
class AtomicDisassemblerDropDamage {

    @Inject(method = "attackEntityFrom", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/item/EntityItem;setDead()V", shift = At.Shift.AFTER))
    private void recordGatheredDropLoss(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        AtomicDisassemblerDrops.damaged((EntityItem) (Object) this, source);
    }

}

@Mixin(PlayerControllerMP.class)
abstract class MiningEffectPrediction {

    @Shadow @Final private Minecraft mc;

    @WrapWithCondition(method = "onPlayerDestroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playEvent(ILnet/minecraft/util/math/BlockPos;I)V"))
    private boolean waitForMiningEffects(World world, int event, BlockPos pos, int data) {
        Item item = mc.player.getHeldItemMainhand().getItem();
        return !MekanismTweaks.enableGabaAna || !(item instanceof ItemAtomicDisassembler) && !(item instanceof ItemMekaTool);
    }

}
