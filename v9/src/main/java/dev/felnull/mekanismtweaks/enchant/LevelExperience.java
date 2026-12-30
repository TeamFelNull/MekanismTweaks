package dev.felnull.mekanismtweaks.enchant;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fml.common.FMLCommonHandler;

import java.util.Arrays;

/** The experience to reach each level from none, added up from what the game asks for each. */
public final class LevelExperience {

    private static double[] reaching = new double[256];
    private static int known;

    public static double to(int level) {
        return to(level, Double.MAX_VALUE);
    }

    /** Levels past the most are not added up: it is then only more than the most. */
    public static synchronized double to(int level, double most) {
        if (level > known && reaching[known] <= most) {
            EntityPlayer player = player();
            if (player != null) addUp(player, level, most);
        }
        return reaching[Math.max(0, Math.min(level, known))];
    }

    /** Only a player knows what a level takes, by the level the player is at. */
    static synchronized void addUp(EntityPlayer player, int level, double most) {
        int own = player.experienceLevel;
        try {
            for (; known < level && reaching[known] <= most; known++) {
                if (known + 1 == reaching.length) reaching = Arrays.copyOf(reaching, 2 * reaching.length);
                player.experienceLevel = known;
                reaching[known + 1] = reaching[known] + player.xpBarCap();
            }
        } finally {
            player.experienceLevel = own;
        }
    }

    /** One of the thread's own, none on a client in no world. */
    private static EntityPlayer player() {
        FMLCommonHandler handler = FMLCommonHandler.instance();
        if (handler.getSide().isClient() && handler.getEffectiveSide().isClient()) return Client.player();
        WorldServer overworld = DimensionManager.getWorld(0);
        return overworld == null ? null : FakePlayerFactory.getMinecraft(overworld);
    }

    /** Apart for servers, which have no such classes. */
    private static final class Client {

        private static EntityPlayer player() {
            return Minecraft.getMinecraft().player;
        }

    }

}
