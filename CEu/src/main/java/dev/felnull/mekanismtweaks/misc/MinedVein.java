package dev.felnull.mekanismtweaks.misc;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

final class MinedVein<T> {

    private final Map<Long, Section<T>> sections = new HashMap<>();
    private Section<T> lastSection;

    void add(int x, int y, int z, T block) {
        int sx = x >> 4, sy = y >> 4, sz = z >> 4;
        Section<T> section = lastSection;
        if (section == null || section.x != (x & ~15) || section.y != (y & ~15) || section.z != (z & ~15)) {
            long key = sectionKey(sx, sy, sz);
            section = sections.get(key);
            if (section == null) {
                section = new Section<>(sx << 4, sy << 4, sz << 4, block);
                sections.put(key, section);
            }
            lastSection = section;
        }
        int slot = ((x & 15) << 8) | ((y & 15) << 4) | (z & 15);
        section.positions.set(slot);
        if (block != section.first) {
            if (section.otherBlocks == null) section.otherBlocks = new HashMap<>();
            section.otherBlocks.put(slot, block);
        }
    }

    int closerDistance(int x, int y, int z, int distance, Predicate<T> connects) {
        int minimum = 1;
        for (int radius = 1; minimum < distance; radius = Math.min(distance - 1, radius * 2)) {
            int best = search(x, y, z, minimum, radius + 1, connects);
            if (best <= radius) return best;
            minimum = radius + 1;
        }
        return distance;
    }

    private int search(int x, int y, int z, int min, int best, Predicate<T> connects) {
        int radius = best - 1;
        int x0 = (x - radius) >> 4, x1 = (x + radius) >> 4;
        int y0 = (y - radius) >> 4, y1 = (y + radius) >> 4;
        int z0 = (z - radius) >> 4, z1 = (z + radius) >> 4;
        if (sections.size() < (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1)) {
            for (Section<T> section : sections.values()) {
                best = section.closerDistance(x, y, z, min, best, connects);
                if (best == min) return best;
            }
        } else {
            for (int sx = x0; sx <= x1; sx++) for (int sy = y0; sy <= y1; sy++) for (int sz = z0; sz <= z1; sz++) {
                Section<T> section = sections.get(sectionKey(sx, sy, sz));
                if (section == null) continue;
                best = section.closerDistance(x, y, z, min, best, connects);
                if (best == min) return best;
            }
        }
        return best;
    }

    private static long sectionKey(int x, int y, int z) {
        return ((x & 0x3FFFFFFL) << 38) | ((z & 0x3FFFFFFL) << 12) | (y & 0xFFFL);
    }

    private static final class Section<T> {

        private final int x, y, z;
        private final T first;
        private final BitSet positions = new BitSet();
        private Map<Integer, T> otherBlocks;

        private Section(int x, int y, int z, T first) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.first = first;
        }

        private int closerDistance(int px, int py, int pz, int min, int best, Predicate<T> connects) {
            int localX = px - x, localY = py - y, localZ = pz - z;
            if (localX >= 16 - min && localX < min && localY >= 16 - min && localY < min && localZ >= 16 - min && localZ < min) return best;
            int firstX = Math.max(0, localX - best + 1), lastX = Math.min(15, localX + best - 1);
            int firstY = Math.max(0, localY - best + 1), lastY = Math.min(15, localY + best - 1);
            int firstZ = Math.max(0, localZ - best + 1), lastZ = Math.min(15, localZ + best - 1);
            if (firstX > lastX || firstY > lastY || firstZ > lastZ) return best;
            boolean firstChecked = min > 1 && otherBlocks == null;
            if (firstChecked && !connects.test(first)) return best;
            boolean firstConnects = firstChecked;
            int last = (lastX << 8) | (lastY << 4) | lastZ;
            int next = (firstX << 8) | (firstY << 4) | firstZ;
            for (int slot; (slot = positions.nextSetBit(next)) >= 0 && slot <= last;) {
                int bx = slot >> 8, by = (slot >> 4) & 15, bz = slot & 15;
                if (by < firstY) next = (bx << 8) | (firstY << 4) | firstZ;
                else if (by > lastY) next = ((bx + 1) << 8) | (firstY << 4) | firstZ;
                else if (bz < firstZ) next = (slot & ~15) | firstZ;
                else if (bz > lastZ) next = (slot & ~15) + 16 + firstZ;
                else {
                    next = slot + 1;
                    int distance = MiningPower.chebyshevDistance(localX - bx, localY - by, localZ - bz);
                    if (distance < min || distance >= best) continue;
                    T block = otherBlocks == null ? first : otherBlocks.getOrDefault(slot, first);
                    if (block == first && !firstChecked) {
                        firstConnects = connects.test(first);
                        firstChecked = true;
                        if (!firstConnects && otherBlocks == null) return best;
                    }
                    if (block == first ? firstConnects : connects.test(block)) {
                        best = distance;
                        if (best == min) return best;
                    }
                }
            }
            return best;
        }

    }

}
