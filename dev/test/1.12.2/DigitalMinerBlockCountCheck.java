// devtest: with Mixins

import dev.felnull.mekanismtweaks.misc.DigitalMinerBlockSet;
import mekanism.api.Chunk3D;
import mekanism.api.Coord4D;
import mekanism.common.content.miner.ThreadMinerSearch;
import mekanism.common.tile.TileEntityDigitalMiner;

import java.lang.reflect.Field;
import java.util.BitSet;
import java.util.Map;

/** The search hands its counted candidates to the miner's existing remaining-count path. */
public class DigitalMinerBlockCountCheck {

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        ThreadMinerSearch search = new ThreadMinerSearch(null);
        Coord4D first = new Coord4D(0, 30, 0, 0);
        Coord4D second = new Coord4D(16, 30, 0, 0);
        search.set(12, first);
        search.set(80_012, first);
        search.set(80_012, first);
        search.set(90_012, second);

        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) Machines.unsafe.allocateInstance(TileEntityDigitalMiner.class);
        publish(search, miner);
        BitSet chunk = miner.oresToMine.get(new Chunk3D(first));
        GabaAnaCheck.check("search uses a counted BitSet", chunk instanceof DigitalMinerBlockSet);
        GabaAnaCheck.check("remaining count includes both chunks and ignores duplicate coordinates", miner.getSize() == 3);
        chunk.clear(12);
        chunk.clear(12);
        GabaAnaCheck.check("clearing an already removed candidate leaves the remaining count correct", miner.getSize() == 2);
        chunk.set(90_000, 90_004, true);
        GabaAnaCheck.check("writes through the BitSet API refresh the chunk count", miner.getSize() == 6);
        chunk.set(90_000, 90_004, false);
        GabaAnaCheck.check("clearing a BitSet range refreshes the count", miner.getSize() == 2);
        miner.oresToMine.clear();
        GabaAnaCheck.check("a reset discards the old candidates", miner.getSize() == 0);

        ThreadMinerSearch nextSearch = new ThreadMinerSearch(null);
        nextSearch.set(100_012, second);
        publish(nextSearch, miner);
        GabaAnaCheck.check("a fresh search has its own remaining count", miner.getSize() == 1);
        System.exit(GabaAnaCheck.fails == 0 ? 0 : 1);
    }

    @SuppressWarnings("unchecked")
    private static void publish(ThreadMinerSearch search, TileEntityDigitalMiner miner) throws ReflectiveOperationException {
        Field candidates = ThreadMinerSearch.class.getDeclaredField("oresToMine");
        candidates.setAccessible(true);
        miner.oresToMine = (Map<Chunk3D, BitSet>) candidates.get(search);
    }

}
