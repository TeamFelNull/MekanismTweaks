package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import cpw.mods.fml.common.FMLCommonHandler;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import io.netty.buffer.ByteBuf;
import mekanism.client.gui.GuiDynamicTank;
import mekanism.common.block.BlockBasic;
import mekanism.common.tank.DynamicFluidTank;
import mekanism.common.tank.SynchronizedTankData;
import mekanism.common.tank.TankUpdateProtocol;
import mekanism.common.tile.TileEntityDynamicTank;
import mekanism.common.tile.TileEntitySalinationController;
import mekanism.common.tile.TileEntitySalinationTank;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;

@Mixin(value = SynchronizedTankData.class, remap = false)
public class MultiblockContents implements MultiblockHolding.Structure {

    @Unique private double nin$walls = 1;

    @Override
    public double nin$getWalls() {
        return nin$walls;
    }

    @Override
    public void nin$setWalls(double factor) {
        nin$walls = factor;
    }

}

@Mixin(value = TileEntitySalinationTank.class, remap = false)
abstract class EvaporationPlantMember implements MultiblockHolding.Member {

    @Shadow public TileEntitySalinationController master;

    @Override
    public void nin$formAgain() {
        if (master == null) return; // Its screen builds it.
        master.updatedThisTick = false;
        master.onNeighborChange(null);
    }

}

@Mixin(value = TankUpdateProtocol.class, remap = false)
class DynamicTankHolding {

    @Shadow public SynchronizedTankData structureFound;
    @Shadow public TileEntity pointer;

    @Definition(id = "volume", field = "Lmekanism/common/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = "updateTanks", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return MultiblockHolding.tank(structureFound);
    }

}

@Mixin(value = TileEntityDynamicTank.class, remap = false)
abstract class DynamicTankCapacity implements MultiblockHolding.Member {

    @Shadow public SynchronizedTankData structure;
    @Shadow public boolean clientHasStructure;

    @Shadow public abstract void update();

    @Override
    public void nin$formAgain() {
        if (MultiblockRooms.update((TileEntityDynamicTank) (Object) this, true)) return;
        if (structure != null) structure.didTick = false;
        update();
    }

    @Inject(method = "getNetworkedData", at = @At("RETURN"))
    private void sendWalls(ArrayList<Object> data, CallbackInfoReturnable<ArrayList<Object>> cir) {
        if (structure == null) return;
        data.add(structure.volume);
        data.add(((MultiblockHolding.Structure) structure).nin$getWalls());
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveWalls(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient() || !clientHasStructure) return;
        structure.volume = dataStream.readInt();
        ((MultiblockHolding.Structure) structure).nin$setWalls(dataStream.readDouble());
    }

    @Definition(id = "volume", field = "Lmekanism/common/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = {"getNetworkedData", "manageInventory"}, at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return MultiblockHolding.tank(structure);
    }

}

@Mixin(value = DynamicFluidTank.class, remap = false)
class DynamicTankFluid {

    @Shadow public TileEntityDynamicTank dynamicTank;

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingTank(int capacity) {
        return dynamicTank.structure == null ? 0 : MultiblockHolding.tank(dynamicTank.structure);
    }

}

/** Filled by hand. */
@Mixin(value = BlockBasic.class, remap = false)
class DynamicTankBlock {

    @Definition(id = "volume", field = "Lmekanism/common/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = "manageInventory", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity, @Local(argsOnly = true) TileEntityDynamicTank tileEntity) {
        return MultiblockHolding.tank(tileEntity.structure);
    }

}

@Mixin(value = GuiDynamicTank.class, remap = false)
class DynamicTankScreen {

    @Shadow public TileEntityDynamicTank tileEntity;

    @Definition(id = "clientCapacity", field = "Lmekanism/common/tile/TileEntityDynamicTank;clientCapacity:I")
    @Expression("?.clientCapacity / ?")
    @ModifyExpressionValue(method = "drawGuiContainerForegroundLayer", at = @At("MIXINEXTRAS:EXPRESSION"), remap = true)
    private int showVolume(int volume) {
        return tileEntity.structure == null ? volume : tileEntity.structure.volume;
    }

}
