package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.S28PacketEffect;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.world.World;

public final class BlockBreakEffects {

    public static boolean useVanillaEvent(World world, EntityPlayer player, int type, int x, int y, int z, int data) {
        if (Harvest.breaking(player, x, y, z)) return false;
        if (MekanismTweaks.enableGabaAna && type == 2001 && player instanceof EntityPlayerMP && player.getCurrentEquippedItem() != null
                && player.getCurrentEquippedItem().getItem() instanceof MiningTool) {
            Block block = Block.getBlockById(data & 4095);
            if (GabaAna.of(player).particleLimit == 0) show((EntityPlayerMP) player, x, y, z, block, data >> 12);
            broadcast(world, player, x, y, z, block, data >> 12);
            return false;
        }
        return true;
    }

    public static void broadcast(World world, EntityPlayer excluded, int x, int y, int z, Block block, int meta) {
        for (Object entry : world.playerEntities) {
            if (entry == excluded || !(entry instanceof EntityPlayerMP)) continue;
            EntityPlayerMP player = (EntityPlayerMP) entry;
            if (player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) < 64 * 64) show(player, x, y, z, block, meta);
        }
    }

    public static void show(EntityPlayerMP viewer, int x, int y, int z, Block block, int meta) {
        if (!MekanismTweaks.enableGabaAna || GabaAna.of(viewer).particleLimit > 0) {
            viewer.playerNetServerHandler.sendPacket(new S28PacketEffect(2001, x, y, z, Block.getIdFromBlock(block) | meta << 12, false));
            return;
        }
        viewer.playerNetServerHandler.sendPacket(new S29PacketSoundEffect(block.stepSound.getBreakSound(), x + 0.5, y + 0.5, z + 0.5,
                (block.stepSound.getVolume() + 1) / 2, block.stepSound.getPitch() * 0.8F));
    }

}
