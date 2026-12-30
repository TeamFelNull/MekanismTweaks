package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.felnull.mekanismtweaks.misc.DigitalMinerDrops;
import dev.felnull.mekanismtweaks.misc.DigitalMinerOverflow;
import mekanism.api.Coord4D;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
class DigitalMinerContainerDrops {

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityDigitalMiner;setReplace(Lmekanism/api/Coord4D;I)Z"))
    private boolean captureContainerDrops(TileEntityDigitalMiner miner, Coord4D coord, int index, Operation<Boolean> original,
                                          @Local Block block, @Local(name = "meta") int meta, @Share("containerDrops") LocalRef<DigitalMinerDrops> captured) {
        if (!block.hasTileEntity(meta)) return original.call(miner, coord, index);
        World world = miner.getWorldObj();
        DigitalMinerDrops drops = DigitalMinerDrops.forContainer(world, coord.xCoord, coord.yCoord, coord.zCoord, coord.getTileEntity(world));
        if (drops == null) return original.call(miner, coord, index);
        boolean replaced = drops.replace(() -> original.call(miner, coord, index));
        if (replaced) captured.set(drops);
        return replaced;
    }

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityDigitalMiner;add(Ljava/util/List;)V"))
    private void storeContainerDrops(TileEntityDigitalMiner miner, List<ItemStack> stacks, Operation<Void> original,
                                     @Share("containerDrops") LocalRef<DigitalMinerDrops> captured) {
        DigitalMinerDrops drops = captured.get();
        if (drops == null) {
            original.call(miner, stacks);
            return;
        }
        try {
            original.call(miner, stacks);
            drops.store(stack -> ((DigitalMinerOverflow.Holder) miner).nin$getOverflow().store(miner, stack));
        } finally {
            drops.drop();
            captured.set(null);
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
