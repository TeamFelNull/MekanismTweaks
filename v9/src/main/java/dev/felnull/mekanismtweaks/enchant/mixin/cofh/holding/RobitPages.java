package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.PageTurner;
import dev.felnull.mekanismtweaks.enchant.Robit;
import mekanism.client.gui.robit.GuiRobit;
import mekanism.client.gui.robit.GuiRobitInventory;
import mekanism.common.entity.EntityRobit;
import mekanism.common.inventory.container.robit.ContainerRobit;
import mekanism.common.inventory.container.robit.ContainerRobitInventory;
import net.minecraft.entity.EntityCreature;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Robit's inventory on Holding's pages, which come and go with the stack of its enchantments. The slots of the pages after the first are after the energy's
 * and the furnace's for these to keep their places.
 */
@Mixin(value = EntityRobit.class, remap = false)
public abstract class RobitPages extends EntityCreature {

    @Shadow public NonNullList<ItemStack> inventory;

    RobitPages() {
        super(null);
    }

    @Override
    public void setItemStackToSlot(EntityEquipmentSlot slotIn, ItemStack stack) {
        super.setItemStackToSlot(slotIn, stack);
        nin$fitPages();
    }

    /** Vanilla has read the enchantments, and Robit's items come next. */
    @Inject(method = "readEntityFromNBT", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityCreature;readEntityFromNBT(Lnet/minecraft/nbt/NBTTagCompound;)V", shift = At.Shift.AFTER), remap = true)
    private void readPages(NBTTagCompound nbtTags, CallbackInfo ci) {
        nin$fitPages();
    }

    @Unique
    private void nin$fitPages() {
        inventory = Holding.resize(inventory, 27 * EnchantmentEffect.holdingPages(Robit.enchantments(this)) + 4);
    }

    @ModifyConstant(method = "collectItems", constant = @Constant(intValue = 27))
    private int collectToPages(int slots) {
        return inventory.size() - 4;
    }

    @Definition(id = "inventory", field = "Lmekanism/common/entity/EntityRobit;inventory:Lnet/minecraft/util/NonNullList;")
    @Definition(id = "get", method = "Lnet/minecraft/util/NonNullList;get(I)Ljava/lang/Object;", remap = true)
    @Definition(id = "set", method = "Lnet/minecraft/util/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;", remap = true)
    @Definition(id = "i", local = @Local(type = int.class))
    @Expression("this.inventory.get(@(i))")
    @Expression("this.inventory.set(@(i), ?)")
    @ModifyExpressionValue(method = "collectItems", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int collectPastFurnace(int slot) {
        return slot < 27 ? slot : slot + 4;
    }

}

@Mixin(value = ContainerRobitInventory.class, remap = false)
abstract class RobitPagesContainer extends ContainerRobit implements Holding.Pages {

    @Unique private int nin$page;

    RobitPagesContainer() {
        super(null, null);
    }

    @Override
    public int nin$getPages() {
        return (robit.getSizeInventory() - 4) / 27;
    }

    @Override
    public int nin$getPage() {
        return nin$page;
    }

    @Override
    public void nin$setPage(int page) {
        nin$page = page;
    }

    @ModifyConstant(method = "addSlots", constant = @Constant(intValue = 3))
    private int holdingRows(int rows) {
        return rows * nin$getPages();
    }

    @WrapOperation(method = "addSlots", at = @At(value = "NEW", target = "(Lnet/minecraft/inventory/IInventory;III)Lnet/minecraft/inventory/Slot;"))
    private Slot placeOnPage(IInventory inventory, int index, int x, int y, Operation<Slot> original) {
        int page = index / 27;
        return nin$onPage(page, original.call(inventory, page == 0 ? index : index + 4, x, y - page * 3 * 18));
    }

    @ModifyConstant(method = "transferStackInSlot", constant = @Constant(intValue = 27), remap = true)
    private int holdingInventorySlots(int slots) {
        return slots * nin$getPages();
    }

}

@Mixin(value = GuiRobitInventory.class, remap = false)
abstract class RobitPagesGui extends GuiRobit {

    RobitPagesGui() {
        super(null, null);
    }

    @Override
    public void initGui() {
        super.initGui();
        buttonList.add(new PageTurner((Holding.Pages) inventorySlots, guiLeft + 61, guiTop + 71));
    }

}
