package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityPlayer.class)
public abstract class AtomicDisassemblerMidair {

    /**
     * Mines with Atomic Disassembler and Meka-Tool in midair as on the ground; else the server, which may take the player as in midair while the client has it on the ground, leaves ghost blocks.
     * On the ground to all that takes part in the speed, as other mods' enchantments and modules may take the penalty of midair back, and would on top of this.
     */
    @WrapMethod(method = "getDigSpeed(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;)F", remap = false)
    private float mineAsOnGround(IBlockState state, BlockPos pos, Operation<Float> original) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        boolean onGround = player.onGround;
        if (MekanismTweaks.atomicDisassemblerMidair && player.getHeldItemMainhand().getItem() instanceof MiningTool) player.onGround = true;
        try {
            return original.call(state, pos);
        } finally {
            player.onGround = onGround;
        }
    }

}
