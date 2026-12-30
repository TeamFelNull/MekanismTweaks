package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Robit;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.client.gui.robit.GuiRobitMain;
import mekanism.common.entity.EntityRobit;
import mekanism.common.inventory.slot.FuelInventorySlot;
import mekanism.common.item.ItemRobit;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EntityRobit.class, remap = false)
public abstract class RobitEnchant implements Robit.Furnace {

    @Shadow private FuelInventorySlot smeltingFuelSlot;
    @Shadow public int furnaceBurnTime;
    @Shadow public int currentItemBurnTime;
    @Shadow public int furnaceCookTime;

    @Shadow
    private boolean canSmelt() {
        throw new AssertionError();
    }

    @Shadow
    public abstract void smeltItem();

    @Shadow
    public abstract double getEnergy();

    @Shadow
    public abstract void setEnergy(double energy);

    /** Before the item's energy, which its Holding lets exceed the base capacity. */
    @Inject(method = "drop", at = @At(value = "INVOKE", target = "Lmekanism/common/util/StorageUtils;setStoredEnergy(Lnet/minecraft/item/ItemStack;DD)V"))
    private void dropEnchantments(CallbackInfo ci, @Local EntityItem entityItem) {
        Robit.unequip((EntityRobit) (Object) this, entityItem.getItem());
    }

    @WrapOperation(method = {"onEntityUpdate", "damageEntity"}, at = @At(value = "INVOKE", target = "Lmekanism/common/entity/EntityRobit;extract(DLmekanism/api/Action;Lmekanism/api/AutomationType;)D", remap = false), remap = true)
    private double spareEnergy(EntityRobit robit, double amount, Action action, AutomationType automationType, Operation<Double> original) {
        return Robit.spares(robit) ? 0 : original.call(robit, amount, action, automationType);
    }

    @WrapOperation(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/entity/EntityRobit;MAX_ELECTRICITY:D", opcode = Opcodes.GETFIELD))
    private double holdingEnergy(EntityRobit robit, Operation<Double> original) {
        return EnchantmentEffect.holdingCapacity(original.call(robit), Robit.enchantments(robit));
    }

    @Inject(method = "onEntityUpdate", at = @At("TAIL"), remap = true)
    private void enchantmentsEachTick(CallbackInfo ci) {
        EntityRobit robit = (EntityRobit) (Object) this;
        if (robit.world.isRemote) return;
        Robit.runFurnace(this, Robit.furnaceTicks(robit) - 1);
        Robit.collectExperience(robit, robit.getMaxEnergy() - getEnergy(), energy -> setEnergy(getEnergy() + energy));
    }

    @Override
    public int nin$getBurnTime() {
        return furnaceBurnTime;
    }

    @Override
    public void nin$setBurnTime(int ticks) {
        furnaceBurnTime = ticks;
    }

    @Override
    public int nin$getCookTime() {
        return furnaceCookTime;
    }

    @Override
    public void nin$setCookTime(int ticks) {
        furnaceCookTime = ticks;
    }

    @Override
    public boolean nin$canSmelt() {
        return canSmelt();
    }

    @Override
    public void nin$smelt() {
        smeltItem();
    }

    @Override
    public int nin$burnFuel() {
        int burnTime = smeltingFuelSlot.burn();
        if (burnTime > 0) currentItemBurnTime = burnTime;
        return burnTime;
    }

}

@Mixin(value = ItemRobit.class, remap = false)
class RobitEnchantPlace {

    /** Before the Robit's energy, which its Holding lets exceed the base capacity. */
    @Inject(method = "onItemUse", at = @At(value = "INVOKE", target = "Lmekanism/common/entity/EntityRobit;setEnergy(D)V", remap = false), remap = true)
    private void placeEnchantments(CallbackInfoReturnable<EnumActionResult> cir, @Local EntityRobit robit, @Local ItemStack itemstack) {
        Robit.equip(robit, itemstack);
    }

}

@Mixin(value = GuiRobitMain.class, remap = false)
class RobitEnchantGui {

    @WrapOperation(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/entity/EntityRobit;MAX_ELECTRICITY:D", opcode = Opcodes.GETFIELD))
    private double holdingEnergy(EntityRobit robit, Operation<Double> original) {
        return EnchantmentEffect.holdingCapacity(original.call(robit), Robit.enchantments(robit));
    }

}
