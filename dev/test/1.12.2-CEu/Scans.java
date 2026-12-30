import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Scans of the ores given, for tests without a world. */
class Scans {

    static OreVisualScan of(List<OreEntry> ores) {
        Map<BlockPos, List<OreEntry>> sections = new HashMap<>();
        for (OreEntry ore : ores) sections.computeIfAbsent(new BlockPos(ore.getPos().getX() >> 4, ore.getPos().getY() >> 4, ore.getPos().getZ() >> 4), pos -> new ArrayList<>()).add(ore);
        OreVisualScan scan = new OreVisualScan();
        sections.forEach((section, inside) -> {
            inside.sort(Comparator.comparingInt(ore -> (ore.getPos().getX() & 15) << 8 | (ore.getPos().getY() & 15) << 4 | ore.getPos().getZ() & 15));
            scan.set(new OreVisualScan.Section(section.getX(), section.getY(), section.getZ(), inside.toArray(new OreEntry[0])));
        });
        return scan;
    }

    /** What a client gets of the scan. */
    static OreVisualScan.Message sent(BlockPos center, OreVisualScan scan, OreVisualScan last) {
        ByteBuf buf = Unpooled.buffer();
        new OreVisualScan.Message(center, scan, last).toBytes(buf);
        OreVisualScan.Message message = new OreVisualScan.Message();
        message.fromBytes(buf);
        return message;
    }

}
