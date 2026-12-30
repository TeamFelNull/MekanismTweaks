package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.PageTurner;
import dev.felnull.mekanismtweaks.enchant.PagedRoom;
import dev.felnull.mekanismtweaks.enchant.Robit;
import mekanism.api.inventory.IInventorySlot;
import mekanism.client.gui.robit.GuiRobit;
import mekanism.client.gui.robit.GuiRobitInventory;
import mekanism.common.entity.EntityRobit;
import mekanism.common.inventory.container.robit.ContainerRobitInventory;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Robit's inventory on Holding's pages, which come and go with the stack of its enchantments. The slots of the pages after the first are after all of
 * CEu's own for these to keep their places.
 */
@Mixin(value = EntityRobit.class, remap = false)
public abstract class RobitPages extends EntityCreature implements Holding.Pages {

    @Shadow @Final private List<IInventorySlot> inventorySlots;
    @Shadow @Final private List<IInventorySlot> inventoryContainerSlots;
    @Unique private int nin$page;
    @Unique private final PagedRoom nin$room = new PagedRoom();

    RobitPages() {
        super(null);
    }

    @Override
    public int nin$getPages() {
        return inventoryContainerSlots.size() / 27;
    }

    @Override
    public int nin$getPage() {
        return nin$page;
    }

    @Override
    public void nin$setPage(int page) {
        nin$page = page;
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
        int size = 27 * EnchantmentEffect.holdingPages(Robit.enchantments(this));
        int removed = inventoryContainerSlots.size() - size;
        if (removed > 0) {
            inventorySlots.subList(inventorySlots.size() - removed, inventorySlots.size()).clear();
            inventoryContainerSlots.subList(size, size + removed).clear();
        }
        for (int slot = inventoryContainerSlots.size(); slot < size; slot++) {
            BasicInventorySlot first = (BasicInventorySlot) inventoryContainerSlots.get(slot % 27);
            BasicInventorySlot added = nin$onPage(slot / 27, BasicInventorySlot.at((EntityRobit) (Object) this, first.getGuiX(), first.getGuiY()));
            inventorySlots.add(added);
            inventoryContainerSlots.add(added);
        }
        for (int slot = 0; slot < 27; slot++) nin$onPage(0, (BasicInventorySlot) inventoryContainerSlots.get(slot));
        nin$room.clear();
        nin$page = Math.min(nin$page, nin$getPages() - 1);
    }

    @ModifyConstant(method = "collectItems", constant = @Constant(intValue = 27))
    private int collectToPages(int slots) {
        return inventoryContainerSlots.size();
    }

    /** Straight to the slot with room, or to the last one, which has none either. */
    @WrapOperation(method = "collectItems", at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;"))
    private Object collectToRoom(List<IInventorySlot> slots, int slot, Operation<IInventorySlot> original, @Local EntityItem item, @Local LocalIntRef i) {
        i.set(Math.min(nin$room.nextSlot(inventoryContainerSlots, slot, item.getItem()), inventoryContainerSlots.size() - 1));
        return original.call(inventoryContainerSlots, i.get());
    }

}

@Mixin(value = GuiRobitInventory.class, remap = false)
abstract class RobitPagesGui extends GuiRobit<ContainerRobitInventory> {

    RobitPagesGui() {
        super(null, null);
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        addButton(new PageTurner(this, (Holding.Pages) robit, 61, 71));
    }

}
