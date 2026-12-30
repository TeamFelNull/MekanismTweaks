package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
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
        if (!(player.getHeldItemMainhand().getItem() instanceof MiningTool)) return original.call(pos);
        return AtomicDisassemblerDrops.harvest(world, pos.getX(), pos.getY(), pos.getZ(), GabaAna.of(player).gather, () -> original.call(pos));
    }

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
