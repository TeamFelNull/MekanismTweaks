package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.DigitalMinerDrops;
import dev.felnull.mekanismtweaks.misc.DigitalMinerOverflow;
import mekanism.api.Coord4D;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
class DigitalMinerContainerDrops {

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityDigitalMiner;setReplace(Lmekanism/api/Coord4D;)V"))
    private void captureContainerDrops(TileEntityDigitalMiner miner, Coord4D coord, Operation<Void> original, @Local Block block, @Local(name = "meta") int meta) {
        World world = miner.getWorldObj();
        DigitalMinerDrops drops = block.hasTileEntity(meta) ? DigitalMinerDrops.forContainer(world, coord.xCoord, coord.yCoord, coord.zCoord, coord.getTileEntity(world)) : null;
        if (drops == null) {
            original.call(miner, coord);
            return;
        }
        try {
            drops.replace(() -> {
                original.call(miner, coord);
                return true;
            });
            drops.store(stack -> ((DigitalMinerOverflow.Holder) miner).nin$getOverflow().store(miner, stack));
        } finally {
            drops.drop();
        }
    }

}

@Mixin(World.class)
class DigitalMinerDropSpawn {

    @Inject(method = "spawnEntityInWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/MathHelper;floor_double(D)I", ordinal = 0), cancellable = true)
    private void interceptContainerDrop(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (DigitalMinerDrops.capture((World) (Object) this, entity)) cir.setReturnValue(true);
    }

}
