import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.util.FakePlayer;
import dev.felnull.mekanismtweaks.enchant.LevelExperience;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerContinuousMining;
import dev.felnull.mekanismtweaks.misc.BlockInfo;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockSkull;
import net.minecraft.block.BlockStone;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.IdentityHashMap;

/** Which values GabaAna keeps by state (BlockInfo's Code), from the blocks' code, where 1.7.10 passes a position as three ints after the world. */
public class GabaAnaCheck {

    static int fails;

    public static void main(String[] args) throws Exception {
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        EntityPlayer player = (EntityPlayer) ((Unsafe) theUnsafe.get(null)).allocateInstance(FakePlayer.class);
        Method addUp = LevelExperience.class.getDeclaredMethod("addUp", EntityPlayer.class, int.class, double.class);
        addUp.setAccessible(true);
        addUp.invoke(null, player, 36000, Double.MAX_VALUE);
        check("Experience to a level follows 1.7.10's xpBarCap", LevelExperience.to(16) == 272 && LevelExperience.to(30) == 825 && LevelExperience.to(36000) == 3.5 * 36000 * 36000 - 151.5 * 36000 + 2220);
        BlockInfo info = (BlockInfo) ((Unsafe) theUnsafe.get(null)).allocateInstance(BlockInfo.class); // Only its code tables, which need no world.
        for (String table : new String[]{"codes", "scans"}) {
            Field field = BlockInfo.class.getDeclaredField(table);
            field.setAccessible(true);
            field.set(info, new IdentityHashMap<>());
        }
        check("stone's drops read only the state", reads(info, BlockStone.class, "drops"));
        check("crops' drops read their position", !reads(info, BlockCrops.class, "drops"));
        check("a skull's damage value reads its position", !reads(info, BlockSkull.class, "damageValue"));
        check("stone's hardness reads only the state", reads(info, BlockStone.class, "hardness"));
        ByteBuf encoded = Unpooled.buffer(), decoded = Unpooled.buffer();
        try {
            new AtomicDisassemblerContinuousMining.Message(179, -30, -179, 28, 27).toBytes(encoded);
            AtomicDisassemblerContinuousMining.Message sample = new AtomicDisassemblerContinuousMining.Message();
            sample.fromBytes(encoded.duplicate());
            sample.toBytes(decoded);
            check("continuous mining carries both aim endpoints and the tick's requested block count", encoded.equals(decoded) && encoded.readableBytes() == 18);
        } finally {
            encoded.release();
            decoded.release();
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Whether BlockInfo keeps the value by state for the class, from its code. */
    static boolean reads(BlockInfo info, Class<?> type, String value) throws Exception {
        Method code = BlockInfo.class.getDeclaredMethod("code", Class.class);
        code.setAccessible(true);
        Object facts = code.invoke(info, type);
        Field field = facts.getClass().getDeclaredField(value);
        field.setAccessible(true);
        return field.getBoolean(facts);
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
