package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityPlayer.class)
public abstract class AtomicDisassemblerMidair {

    /**
     * Mines with Atomic Disassembler and Meka-Tool in midair as on the ground; else the server, which may take the player as in midair while the client has it on the ground, leaves ghost blocks.
     * On the ground to all that takes part in the speed, as other mods' enchantments and modules may take the penalty of midair back, and would on top of this.
     */
    @WrapMethod(method = "getBreakSpeed(Lnet/minecraft/block/Block;ZIIII)F", remap = false)
    private float mineAsOnGround(Block p_146096_1_, boolean p_146096_2_, int meta, int x, int y, int z, Operation<Float> original) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        boolean onGround = player.onGround;
        ItemStack held = player.getCurrentEquippedItem();
        if (MekanismTweaks.atomicDisassemblerMidair && held != null && held.getItem() instanceof MiningTool) player.onGround = true;
        try {
            return original.call(p_146096_1_, p_146096_2_, meta, x, y, z);
        } finally {
            player.onGround = onGround;
        }
    }

}
