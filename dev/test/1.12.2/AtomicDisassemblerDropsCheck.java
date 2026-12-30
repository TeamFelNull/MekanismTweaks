import dev.felnull.mekanismtweaks.ClientSettings;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerContinuousMining;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerParticles;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import mekanism.api.Coord4D;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** How a vein's experience is held and dropped at its origin (AtomicDisassemblerDrops); the item stacks merge through a Mixin, which only the game applies. */
public class AtomicDisassemblerDropsCheck {

    static int fails;

    public static class RecordingWorld extends World {

        final List<Entity> spawned = new ArrayList<>();

        RecordingWorld() {
            super(null, null, new WorldProviderSurface(), new Profiler(), false);
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            return null;
        }

        @Override
        protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
            return true;
        }

        @Override
        public boolean spawnEntity(Entity entity) {
            return spawned.add(entity);
        }

    }

    public static void main(String[] args) throws Exception {
        GabaAnaCheck.initMinecraft();
        RecordingWorld world = new RecordingWorld();
        EntityXPOrb ordinary = new EntityXPOrb(world, 0, 0, 0, 5);
        EntityXPOrb delayed = new EntityXPOrb(world, 1, 1, 1, 19);
        delayed.delayBeforeCanPickup = 50;
        boolean[] held = {true};
        AtomicDisassemblerDrops.harvest(world, 4, 10, 20, true, () -> {
            check("an orb outside a vein passes", !AtomicDisassemblerDrops.capture(world, ordinary));
            AtomicDisassemblerDrops.startVein();
            for (int i = 0; i < 20000; i++) held[0] &= AtomicDisassemblerDrops.capture(world, ordinary);
            held[0] &= AtomicDisassemblerDrops.capture(world, delayed);
            check("a vein holds its orbs until it ends", held[0] && world.spawned.isEmpty());
            return false;
        });

        int split = 0;
        for (int left = 100000; left > 0; left -= EntityXPOrb.getXPSplit(left)) split++;
        check("100000 experience drops as the Ender Dragon's split (" + split + " orbs), and the delayed orb as it was", world.spawned.size() == split + 1);
        check("the delayed orb keeps its delay", world.spawned.contains(delayed) && delayed.delayBeforeCanPickup == 50);
        int sum = 0;
        boolean origin = true, saves = true;
        for (Entity entity : world.spawned) {
            EntityXPOrb orb = (EntityXPOrb) entity;
            if (orb == delayed) continue;
            origin &= orb.posX == 4.5 && orb.posY == 10.5 && orb.posZ == 20.5;
            NBTTagCompound saved = new NBTTagCompound();
            orb.writeEntityToNBT(saved);
            saves &= orb.getXpValue() > 0 && saved.getShort("Value") == orb.getXpValue();
            sum += orb.getXpValue();
        }
        check("the orbs drop at the origin's center", origin);
        check("each orb saves without overflow", saves);
        check("no experience is lost (" + sum + ")", sum == 100000);
        particles();
        particleSettings();
        continuousAimPacket();
        configure(true, true, false, true, false, AtomicDisassemblerParticles.DEFAULT_LIMIT, 4);
        Coord4D pos = new Coord4D(4, 10, 20, 0);
        boolean single = AtomicDisassemblerDrops.harvest(world, pos.x, pos.y, pos.z, false,
                () -> GabaAna.mining(null, new ItemStack(Blocks.STONE), pos, () -> {
                    Set<Coord4D> found = new HashSet<>();
                    GabaAna.followSameBlock(pos, found, 127, GabaAna.of(null), false, 0, world, (chunk, candidate) -> false);
                    return found;
                }).size() == 1);
        check("a single block harvest returns normally with gathering disabled", single);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void particles() {
        AtomicDisassemblerParticles batch = new AtomicDisassemblerParticles();
        batch.add(Blocks.STONE, 0);
        batch.add(Blocks.STONE, 5);
        batch.add(Blocks.STONE, 5);
        int stone = Block.getStateId(Blocks.STONE.getStateFromMeta(0)), andesite = Block.getStateId(Blocks.STONE.getStateFromMeta(5));
        Map<Integer, Integer> sent = new HashMap<>();
        batch.send(4000, sent::put);
        check("three blocks produce 92 particles, divided evenly when the budget cannot give both variants 64",
                sent.size() == 2 && sent.get(stone) == 46 && sent.get(andesite) == 46);

        for (int i = 0; i < 500; i++) {
            batch.add(Blocks.STONE, 0);
            batch.add(Blocks.STONE, 5);
            batch.add(Blocks.STONE, 5);
        }
        for (int limit : new int[]{512, 2048, 4000, 16384}) {
            sent.clear();
            batch.send(limit, sent::put);
            int stoneCount = limit == 512 ? 192 : 266;
            int andesiteCount = limit == 512 ? 320 : 467;
            check("base shares and proportional remainders use the cube-root budget with limit " + limit, sent.size() == 2
                    && sent.get(stone) == stoneCount && sent.get(andesite) == andesiteCount);
        }
        sent.clear();
        batch.send(0, sent::put);
        check("a zero particle limit suppresses the entire batch", sent.isEmpty());
    }

    private static void continuousAimPacket() {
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
    }

    /** The client's particle limit reaches the server through ClientSettings, bounded there; one a client does not tell is the server's own. */
    private static void particleSettings() throws ReflectiveOperationException {
        Method from = GabaAna.class.getDeclaredMethod("from", ClientSettings.class);
        from.setAccessible(true);
        configure(true, true, false, true, true, 1024, 2);
        ByteBuf packet = Unpooled.buffer();
        try {
            local().toBytes(packet);
            configure(true, true, false, true, true, AtomicDisassemblerParticles.DEFAULT_LIMIT, 2);
            ClientSettings received = new ClientSettings();
            received.fromBytes(packet);
            check("the received particle limit is the client's value", ((GabaAna) from.invoke(null, received)).particleLimit == 1024);

            ClientSettings huge = new ClientSettings();
            values(huge).put("gabaAnaParticleLimit", "65535");
            check("the server bounds the received particle limit", ((GabaAna) from.invoke(null, huge)).particleLimit == AtomicDisassemblerParticles.MAX_LIMIT);

            check("settings without the limit use the server's", ((GabaAna) from.invoke(null, new ClientSettings())).particleLimit == AtomicDisassemblerParticles.DEFAULT_LIMIT);
        } finally {
            packet.release();
        }
    }

    /** This side's own client settings, as the config gives them. */
    static void configure(boolean disassembler, boolean vein, boolean expansion, boolean depthFirst, boolean gather, int particles, int range) throws ReflectiveOperationException {
        ClientSettings settings = new ClientSettings();
        Map<String, String> values = values(settings);
        values.put("gabaAnaDisassembler", Boolean.toString(disassembler));
        values.put("gabaAnaVein", Boolean.toString(vein));
        values.put("gabaAnaExpansion", Boolean.toString(expansion));
        values.put("gabaAnaDepthFirst", Boolean.toString(depthFirst));
        values.put("gabaAnaGather", Boolean.toString(gather));
        values.put("gabaAnaParticleLimit", Integer.toString(particles));
        values.put("mekaToolBlastingTrim", "0"); // Where Meka-Tool is.
        Field local = ClientSettings.class.getDeclaredField("local");
        local.setAccessible(true);
        local.set(null, settings);
        GabaAna.setNeighborRange(range);
    }

    static ClientSettings local() throws ReflectiveOperationException {
        Field local = ClientSettings.class.getDeclaredField("local");
        local.setAccessible(true);
        return (ClientSettings) local.get(null);
    }

    @SuppressWarnings("unchecked")
    static Map<String, String> values(ClientSettings settings) throws ReflectiveOperationException {
        Field values = ClientSettings.class.getDeclaredField("settings");
        values.setAccessible(true);
        return (Map<String, String>) values.get(settings);
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
