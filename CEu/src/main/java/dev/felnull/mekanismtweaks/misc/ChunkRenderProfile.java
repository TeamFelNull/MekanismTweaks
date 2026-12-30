package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.DiagnosticLog;

import java.util.concurrent.atomic.LongAdder;

public final class ChunkRenderProfile {

    public static final boolean ENABLED = DiagnosticLog.PROFILE;
    private static final int MAX_SAMPLES = 24;
    private static final long SAMPLE_NANOS = 750_000_000L;
    private static volatile Sample active;
    private static int samples;

    public static Sample packet(long started) {
        if (active == null && samples < MAX_SAMPLES) active = new Sample(started);
        return active;
    }

    public static Sample active() {
        return active;
    }

    public static void frame(long started) {
        Sample sample = active;
        if (sample == null) return;
        long now = System.nanoTime();
        sample.maxFrame = Math.max(sample.maxFrame, now - started);
        if (now - sample.started < SAMPLE_NANOS) return;
        active = null;
        samples++;
        DiagnosticLog.LOGGER.info(
                "Chunk rendering: section-packets={} sections={} section-apply={} us multi-packets={} changed-blocks={} multi-apply={} us, main-mesh={}/{} us worker-mesh={}/{} us uploads={}/{} us preview-draw={}/{} us peak-frame={} us",
                sample.sectionPackets, sample.sections, sample.sectionTime / 1000, sample.multiPackets, sample.blocks, sample.multiTime / 1000,
                sample.mainMeshes, sample.mainMeshTime / 1000, sample.workerMeshes.sum(), sample.workerMeshTime.sum() / 1000,
                sample.uploads, sample.uploadTime / 1000, sample.previews, sample.previewTime / 1000, sample.maxFrame / 1000);
    }

    public static final class Sample {

        private final long started;
        private final LongAdder workerMeshes = new LongAdder(), workerMeshTime = new LongAdder();
        private int sectionPackets, sections, multiPackets, blocks, mainMeshes, uploads, previews;
        private long sectionTime, multiTime, mainMeshTime, uploadTime, previewTime, maxFrame;

        private Sample(long started) {
            this.started = started;
        }

        public void sectionPacket(int count, long started) {
            sectionPackets++;
            sections += count;
            sectionTime += System.nanoTime() - started;
        }

        public void multiPacket(int count, long started) {
            multiPackets++;
            blocks += count;
            multiTime += System.nanoTime() - started;
        }

        public void mesh(boolean mainThread, long started) {
            long elapsed = System.nanoTime() - started;
            if (mainThread) {
                mainMeshes++;
                mainMeshTime += elapsed;
            } else {
                workerMeshes.increment();
                workerMeshTime.add(elapsed);
            }
        }

        public void upload(long started) {
            uploads++;
            uploadTime += System.nanoTime() - started;
        }

        public void preview(long started) {
            previews++;
            previewTime += System.nanoTime() - started;
        }

    }

}
