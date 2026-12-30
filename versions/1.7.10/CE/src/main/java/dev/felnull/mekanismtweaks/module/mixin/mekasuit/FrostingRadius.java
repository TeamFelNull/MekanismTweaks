package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.EnchantingEnergy;
import dev.felnull.mekanismtweaks.module.EnchantingUnits;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import ganymedes01.etfuturum.ModEnchantments;
import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Frost Walker Units freeze past Et Futurum Requiem's 16 blocks, for a part of the enchantment's energy for each block walked, where they reach past what the enchantment freezes by itself. */
@RequiresMod("etfuturum")
@Mixin(value = ModEnchantments.class, remap = false)
class FrostingRadius {

    @Shadow public static Enchantment frostWalker;

    @WrapOperation(method = "onLivingUpdate", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I"))
    private static int freezeByUnit(int most, int radius, Operation<Integer> original, @Local ItemStack boots, @Share("module") LocalIntRef module, @Share("free") LocalIntRef free) {
        module.set(EnchantingUnits.frostWalker(boots));
        if (module.get() == 0) return original.call(most, radius);
        free.set(radius - module.get() > 2 ? radius - module.get() : 0);
        return radius;
    }

    @WrapOperation(method = "onLivingUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlock(IIILnet/minecraft/block/Block;)Z", remap = true))
    private static boolean payForStep(World world, int x, int y, int z, Block block, Operation<Boolean> original, @Local(argsOnly = true) EntityLivingBase living, @Local ItemStack boots,
                                       @Local(ordinal = 5) int dx, @Local(ordinal = 6) int dz, @Share("module") LocalIntRef module, @Share("free") LocalIntRef free) {
        if (module.get() > 0 && (free.get() == 0 || dx * dx + dz * dz > free.get() * free.get())) {
            if (!EnchantingUnits.useEnergy(living, boots, EnchantingEnergy.GROUND_USE * ModuleEffect.enchantingEnergy(frostWalker, module.get()))) return false;
            module.set(0); // The rest of the step is paid for.
        }
        return original.call(world, x, y, z, block);
    }

}
