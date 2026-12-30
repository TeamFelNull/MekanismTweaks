package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.DiagnosticLog;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest.Part;
import mekanism.api.Coord4D;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/** Counters for one vein. Timings on the block-by-block paths are sampled. */
final class VeinProfile {

    static final boolean ENABLED = DiagnosticLog.PROFILE;
    private static final Logger LOG = LogManager.getLogger("MekanismTweaksDebug");

    static void miningPreview(BlockPos pos, int candidates, int visible, long search, long surface) {
        LOG.info("Mining preview at {}: candidates={} visible={} search={} ms surface={} ms", pos, candidates, visible, millis(search), millis(surface));
    }

    static void oreScan(int entries, long elapsed) {
        LOG.info("Ore Visual scan: entries={} elapsed={} ms", entries, millis(elapsed));
    }

    static void lightning(int edges, long elapsed) {
        LOG.info("Mining lightning: edges={} setup={} us", edges, elapsed / 1000);
    }

    static void particles(int count, long elapsed) {
        LOG.info("Mining particles: requested={} spawn={} us", count, elapsed / 1000);
    }

    private static final AtomicLong NEXT_ID = new AtomicLong();
    private static final Runtime RUNTIME = Runtime.getRuntime();
    private static final List<GarbageCollectorMXBean> COLLECTORS = ManagementFactory.getGarbageCollectorMXBeans();
    private static final long REPORT_INTERVAL = 5_000_000_000L;
    private static final int SAMPLE_INTERVAL = 256;
    private static final ThreadLocal<Origin> origin = new ThreadLocal<>();

    private final long id = NEXT_ID.incrementAndGet();
    private final long started = System.nanoTime();
    private final long initialHeap = usedHeap();
    private final long initialGc = collectionMillis();
    private final boolean sneaking;
    private long nextReport = started + REPORT_INTERVAL;
    private long peakHeap = initialHeap;
    private String mode = "mekanism";
    private int reach, neighbors, miningLimit;
    private boolean depthFirst;
    private int found = -1;
    private long elapsed;

    long walkedOffsets, inactiveOffsets, rejectedOffsets, inspected, cached, stateHits;
    long typeClassifications, comparedPairs, pairHits, remembered, retained, peakRetained, typeSnapshots;
    long sectionFrames, openedSections, completedSections, skippedSections;
    long skippedAreas, emptySectionWindows, paletteSkips;
    long sectionMaskBuilds, sectionMaskHits;
    long harvestAttempts, mined, harvestSkipped;
    int columns, emptyColumns, sections, types, peakFrames, cachedStates;
    boolean energyStopped;

    long scanSamples, scanNanos, inspectSamples, inspectNanos, classifySamples, classifyNanos, pairSamples, pairNanos;
    long sectionNanos, indexNanos, harvestNanos, codeNanos;
    private long blockUpdateNanos, playerUpdateNanos;
    long distanceCalls, distanceSamples, distanceNanos;
    long actionCalls, actionSamples, actionNanos;
    private long nextActionSample = 1;
    private double veinCharge, jumpSquared;
    private int chargedLinks;
    final long[] actionParts = new long[Part.values().length];
    int codeClasses;

    private VeinProfile(ItemStack stack, Coord4D start, boolean sneaking) {
        this.sneaking = sneaking;
        LOG.info("Vein #{} start block={} origin={} sneak={} heap={}/{} MiB",
                id, stack, start, sneaking, mib(initialHeap), mib(RUNTIME.maxMemory()));
    }

    static VeinProfile begin(ItemStack stack, Coord4D start, boolean sneaking) {
        if (!ENABLED) return null;
        VeinProfile profile = new VeinProfile(stack, start, sneaking);
        Origin current = origin.get();
        if (current != null && current.vein == null) current.vein = profile;
        return profile;
    }

    void searched(boolean extended, int reach, int neighbors, int miningLimit, boolean depthFirst) {
        mode = extended ? "extended" : "vein";
        this.reach = reach;
        this.neighbors = neighbors;
        this.miningLimit = miningLimit;
        this.depthFirst = depthFirst;
    }

    void limit(int miningLimit) {
        this.miningLimit = miningLimit;
    }

    static long sample(long calls) {
        return ((calls - 1) & (SAMPLE_INTERVAL - 1)) == 0 ? System.nanoTime() : 0;
    }

    long sampleAction() {
        if (++actionCalls != nextActionSample) return 0;
        // Shift the sample inside each group so the same part of a vein is not always timed.
        long groupStart = (actionCalls - 1) & -SAMPLE_INTERVAL;
        nextActionSample = groupStart + SAMPLE_INTERVAL + 1 + ThreadLocalRandom.current().nextInt(SAMPLE_INTERVAL);
        return System.nanoTime();
    }

    void progress(int found) {
        long now = System.nanoTime();
        if (now < nextReport) return;
        nextReport = now + REPORT_INTERVAL;
        tryReport("running", found, now);
    }

    void finish(String status, int found) {
        long now = System.nanoTime();
        this.found = found;
        elapsed = now - started;
        tryReport(status, found, now);
        if (chargedLinks > 0) LOG.info("Vein #{} charge links={} energy={} J mean-jump-squared={}", id, chargedLinks, veinCharge, jumpSquared / chargedLinks);
    }

    private void tryReport(String status, int found, long now) {
        try {
            report(status, found, now);
        } catch (OutOfMemoryError ignored) {
            // Earlier progress lines are still available if reporting cannot allocate.
        }
    }

    private void report(String status, int found, long now) {
        long heap = usedHeap();
        peakHeap = Math.max(heap, peakHeap);
        LOG.info("Vein #{} {} elapsed={} ms mode={} sneak={} reach={} neighbors={} limit={} dfs={} found={} mined={} heap-start/current/sampled-peak/max={}/{}/{}/{} MiB gc={} ms",
                id, status, millis(now - started), mode, sneaking, reach, neighbors, miningLimit, depthFirst, found, mined,
                mib(initialHeap), mib(heap), mib(peakHeap), mib(RUNTIME.maxMemory()), collectionMillis() - initialGc);
        if ("mekanism".equals(mode)) return;
        LOG.info("Vein #{} counts offsets={} inactive={} rejected={} inspected={} cached={} classifications={} types={} pair-tests={} pair-hits={} columns={} empty-columns={} sections={} complete={} complete-skips={} harvest-attempts={} harvest-skips={} energy-stop={}",
                id, walkedOffsets, inactiveOffsets, rejectedOffsets, inspected, cached, typeClassifications, types,
                comparedPairs, pairHits, columns, emptyColumns, sections, completedSections, skippedSections, harvestAttempts, harvestSkipped, energyStopped);
        LOG.info("Vein #{} cache remembered-positions={} position-ids={} peak-position-ids={} type-snapshots={} cached-states={} state-hits={} peak-frames={} section-frames={} opened-sections={} section-mask-builds={} section-mask-hits={} skipped-areas={} empty-section-windows={} palette-skips={}",
                id, remembered, retained, peakRetained, typeSnapshots, cachedStates, stateHits, peakFrames, sectionFrames, openedSections,
                sectionMaskBuilds, sectionMaskHits, skippedAreas, emptySectionWindows, paletteSkips);
        LOG.info("Vein #{} time ms prepare-sections={} (rank-index={}) harvest={} read-code={} ({} classes); sampled every {} calls (microseconds/count) scan={}/{} inspect={}/{} classify={}/{} pair={}/{}",
                id, millis(sectionNanos + indexNanos), millis(indexNanos), millis(harvestNanos), millis(codeNanos), codeClasses, SAMPLE_INTERVAL,
                scanNanos / 1000, scanSamples, inspectNanos / 1000, inspectSamples,
                classifyNanos / 1000, classifySamples, pairNanos / 1000, pairSamples);
        if (blockUpdateNanos != 0) LOG.info("Vein #{} delayed updates total={} us player-chunks={} us neighbor-flush={} us",
                id, blockUpdateNanos / 1000, playerUpdateNanos / 1000, (blockUpdateNanos - playerUpdateNanos) / 1000);
        if (distanceSamples > 0) LOG.info("Vein #{} distance correction sampled={}/{} mean-ns={}", id, distanceSamples, distanceCalls, distanceNanos / distanceSamples);
        if (actionSamples == 0) return;
        LOG.info("Vein #{} harvest sampled={}/{} mean-us total={} energy={} interaction={} break-event={} tool-start={} tool-copy={} can-harvest={} tool-destroy={} remove={} chunk-write={} light={} sky-light={} notify={} client-update={} neighbors={} drops={} xp={} effects={}",
                id, actionSamples, actionCalls, mean(actionNanos), mean(Part.ENERGY), mean(Part.INTERACTION), mean(Part.BREAK_EVENT),
                mean(Part.TOOL_START), mean(Part.TOOL_COPY), mean(Part.CAN_HARVEST), mean(Part.TOOL_DESTROY),
                mean(Part.REMOVE), mean(Part.CHUNK_WRITE), mean(Part.LIGHT), mean(Part.SKY_LIGHT), mean(Part.NOTIFY), mean(Part.CLIENT_UPDATE), mean(Part.NEIGHBOR_UPDATE),
                mean(Part.DROPS), mean(Part.EXPERIENCE), mean(Part.EFFECTS));
        if (actionSamples > 0) LOG.info("Vein #{} drop stages mean-us items={} event={} entity={} spawn={} gather={}",
                id, mean(Part.DROP_ITEMS), mean(Part.DROP_EVENT), mean(Part.DROP_ENTITY), mean(Part.DROP_SPAWN), mean(Part.DROP_GATHER));
    }

    void blockUpdates(long elapsed, long playerUpdates) {
        blockUpdateNanos += elapsed;
        playerUpdateNanos += playerUpdates;
    }

    void veinCharge(double energy, double jump) {
        veinCharge += energy;
        jumpSquared += jump;
        chargedLinks++;
    }

    private double mean(Part part) {
        return mean(actionParts[part.ordinal()]);
    }

    private double mean(long nanos) {
        return Math.round(nanos / (actionSamples * 10.0)) / 100.0;
    }

    void drops(long elapsed, int items, int orbs, long xp) {
        LOG.info("Vein #{} drops flush={} ms item-entities={} xp-orbs={} combined-xp={}", id, millis(elapsed), items, orbs, xp);
    }

    static void miningBatch(BlockPos pos, int blocks, long harvest, long effects) {
        LOG.info("Area mining origin={},{},{} blocks={} search-and-break={} us particles-and-lightning={} us",
                pos.getX(), pos.getY(), pos.getZ(), blocks, harvest / 1000, effects / 1000);
    }

    static Origin beginOrigin(int x, int y, int z) {
        if (!ENABLED || origin.get() != null) return null;
        Origin profile = new Origin(x, y, z);
        origin.set(profile);
        return profile;
    }

    static final class Origin {

        private final int x, y, z;
        private final long started = System.nanoTime();
        private VeinProfile vein;

        private Origin(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        void finish(boolean mined) {
            origin.remove();
            if (vein != null && vein.found != 1) return;
            long total = System.nanoTime() - started;
            long search = vein == null ? 0 : vein.elapsed;
        LOG.info("Atomic Disassembler single origin={},{},{} vein={} mined={} total={} us search={} us outside-search={} us",
                    x, y, z, vein == null ? "none" : vein.id, mined, total / 1000, search / 1000, (total - search) / 1000);
        }

    }

    private static long usedHeap() {
        return RUNTIME.totalMemory() - RUNTIME.freeMemory();
    }

    private static long collectionMillis() {
        long time = 0;
        for (GarbageCollectorMXBean collector : COLLECTORS) time += Math.max(0, collector.getCollectionTime());
        return time;
    }

    private static long mib(long bytes) {
        return bytes >> 20;
    }

    private static long millis(long duration) {
        return duration / 1_000_000;
    }

}
