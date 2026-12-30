package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import dev.felnull.mekanismtweaks.RequiresMod;
import moremekasuitmodules.client.OreVisualScanClientCache;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Mixin;

@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualScanClientCache.class, remap = false)
public interface OreVisualScanTimes {

    @Accessor static void setScanCenter(BlockPos center) { throw new AssertionError(); }

    @Accessor static void setLastUpdateTime(long time) { throw new AssertionError(); }

}
