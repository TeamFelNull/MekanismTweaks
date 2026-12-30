package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import dev.felnull.mekanismtweaks.RequiresMod;
import moremekasuitmodules.client.OreVisualScanClientCache.OreCluster;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.Mixin;

@RequiresMod("moremekasuitmodules")
@Mixin(value = OreCluster.class, remap = false)
public interface OreClusterParts {

    @Invoker("<init>") static OreCluster create(OreEntry seed) { throw new AssertionError(); }

    @Invoker boolean callMatches(OreEntry entry);

    @Invoker void callAdd(OreEntry entry);

    @Invoker void callFinish();

    @Accessor String getOreName();

}
