package dev.felnull.mekanismtweaks.misc.mixin;

import net.minecraft.entity.item.EntityItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityItem.class)
public interface ItemDropMerge {

    @Invoker("combineItems")
    boolean nin$combineItems(EntityItem other);

}
