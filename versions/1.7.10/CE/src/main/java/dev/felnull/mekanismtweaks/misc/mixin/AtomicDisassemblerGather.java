package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemInWorldManager.class)
abstract class AtomicDisassemblerCollectDrops {

    @Shadow public World theWorld;
    @Shadow public EntityPlayerMP thisPlayerMP;

    @WrapMethod(method = "tryHarvestBlock")
    private boolean collectVeinDrops(int x, int y, int z, Operation<Boolean> original) {
        ItemStack held = thisPlayerMP.getCurrentEquippedItem();
        if (held == null || !(held.getItem() instanceof MiningTool)) return original.call(x, y, z);
        return AtomicDisassemblerDrops.harvest(theWorld, x, y, z, GabaAna.of(thisPlayerMP).gather, () -> original.call(x, y, z));
    }

    @Inject(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/management/ItemInWorldManager;isCreative()Z", ordinal = 1))
    private void offerGatheredItems(int x, int y, int z, CallbackInfoReturnable<Boolean> cir) {
        AtomicDisassemblerDrops.spawnGatheredItems(theWorld, x, y, z);
    }

}

@Mixin(World.class)
abstract class AtomicDisassemblerDropSpawn {

    @Inject(method = "spawnEntityInWorld", at = @At(value = "NEW", target = "net/minecraftforge/event/entity/EntityJoinWorldEvent", remap = false), cancellable = true)
    private void queueVeinDrop(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (AtomicDisassemblerDrops.capture((World) (Object) this, entity)) cir.setReturnValue(true);
    }

}
