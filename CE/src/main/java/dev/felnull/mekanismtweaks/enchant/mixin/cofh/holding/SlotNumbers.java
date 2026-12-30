package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.entity.EntityRobit;
import mekanism.common.inventory.InventoryPersonalChest;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityContainerBlock.class, remap = false)
public abstract class SlotNumbers implements IInventory {

    @WrapOperation(method = {"writeToNBT", "getInventory([Ljava/lang/Object;)Lnet/minecraft/nbt/NBTTagList;"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagCompound;setByte(Ljava/lang/String;B)V"), remap = true)
    private void saveSlot(NBTTagCompound item, String key, byte value, Operation<Void> original, @Local int slot) {
        original.call(item, key, value);
        Holding.saveSlot(item, slot);
    }

    @ModifyExpressionValue(method = {"readFromNBT", "setInventory"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagList;getCompoundTagAt(I)Lnet/minecraft/nbt/NBTTagCompound;"), remap = true)
    private NBTTagCompound loadSlot(NBTTagCompound item) {
        return Holding.loadSlot(item, this);
    }

}

@Mixin(value = InventoryPersonalChest.class, remap = false)
abstract class SlotNumbersInHand implements IInventory {

    @WrapOperation(method = "write", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagCompound;setByte(Ljava/lang/String;B)V", remap = true))
    private void saveSlot(NBTTagCompound item, String key, byte value, Operation<Void> original, @Local int slot) {
        original.call(item, key, value);
        Holding.saveSlot(item, slot);
    }

    @ModifyExpressionValue(method = "read", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagList;getCompoundTagAt(I)Lnet/minecraft/nbt/NBTTagCompound;", remap = true))
    private NBTTagCompound loadSlot(NBTTagCompound item) {
        return Holding.loadSlot(item, this);
    }

}

@Mixin(value = EntityRobit.class, remap = false)
abstract class SlotNumbersRobit implements IInventory {

    @WrapOperation(method = {"writeEntityToNBT", "getInventory"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagCompound;setByte(Ljava/lang/String;B)V"), remap = true)
    private void saveSlot(NBTTagCompound item, String key, byte value, Operation<Void> original, @Local int slot) {
        original.call(item, key, value);
        Holding.saveSlot(item, slot);
    }

    @ModifyExpressionValue(method = {"readEntityFromNBT", "setInventory"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagList;getCompoundTagAt(I)Lnet/minecraft/nbt/NBTTagCompound;"), remap = true)
    private NBTTagCompound loadSlot(NBTTagCompound item) {
        return Holding.loadSlot(item, this);
    }

}
