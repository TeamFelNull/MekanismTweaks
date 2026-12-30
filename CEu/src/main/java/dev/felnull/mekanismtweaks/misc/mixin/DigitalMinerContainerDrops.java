package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.felnull.mekanismtweaks.misc.DigitalMinerDrops;
import mekanism.api.Coord4D;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;
import java.util.List;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
class DigitalMinerContainerDrops {

    @WrapOperation(method = "tryMineBlock", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/machine/TileEntityDigitalMiner;setReplace(Lmekanism/api/Coord4D;IZ)Z"))
    private boolean captureContainerDrops(TileEntityDigitalMiner miner, Coord4D obj, int index, boolean inverseMatch, Operation<Boolean> original,
                                          @Local IBlockState state, @Share("containerDrops") LocalRef<DigitalMinerDrops> captured) {
        if (!state.getBlock().hasTileEntity(state)) return original.call(miner, obj, index, inverseMatch);
        DigitalMinerDrops drops = DigitalMinerDrops.forContainer(miner.getWorld(), obj.x, obj.y, obj.z, obj.getTileEntity(miner.getWorld()));
        if (drops == null) return original.call(miner, obj, index, inverseMatch);
        boolean replaced = drops.replace(() -> original.call(miner, obj, index, inverseMatch));
        if (replaced) captured.set(drops);
        return replaced;
    }

    @WrapOperation(method = "tryMineBlock", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/machine/TileEntityDigitalMiner;add(Ljava/util/List;)V"))
    private void storeContainerDrops(TileEntityDigitalMiner miner, List<ItemStack> stacks, Operation<Void> original,
                                     @Share("containerDrops") LocalRef<DigitalMinerDrops> captured) {
        DigitalMinerDrops drops = captured.get();
        if (drops == null) {
            original.call(miner, stacks);
            return;
        }
        try {
            original.call(miner, stacks);
            drops.store(stack -> miner.add(Collections.singletonList(stack)));
        } finally {
            drops.drop();
            captured.set(null);
        }
    }

}

@Mixin(World.class)
class DigitalMinerDropSpawn {

    @Inject(method = "spawnEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;floor(D)I", ordinal = 0), cancellable = true)
    private void interceptContainerDrop(Entity entityIn, CallbackInfoReturnable<Boolean> cir) {
        if (DigitalMinerDrops.capture((World) (Object) this, entityIn)) cir.setReturnValue(true);
    }

}
