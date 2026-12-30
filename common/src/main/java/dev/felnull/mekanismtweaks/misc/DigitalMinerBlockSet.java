package dev.felnull.mekanismtweaks.misc;

import java.util.BitSet;

/** A chunk's mining candidates. Counting once lets the miner keep the count as it removes candidates. */
public final class DigitalMinerBlockSet extends BitSet {

    private int count = -1;

    @Override
    public int cardinality() {
        if (count < 0) count = super.cardinality();
        return count;
    }

    @Override
    public void clear(int index) {
        if (count >= 0 && get(index)) count--;
        super.clear(index);
    }

    @Override
    public void clear() {
        super.clear();
        count = 0;
    }

    @Override
    public void set(int index) {
        super.set(index);
        count = -1;
    }

    @Override
    public void set(int from, int to) {
        super.set(from, to);
        count = -1;
    }

    @Override
    public void clear(int from, int to) {
        super.clear(from, to);
        count = -1;
    }

    @Override
    public void flip(int index) {
        super.flip(index);
        count = -1;
    }

    @Override
    public void flip(int from, int to) {
        super.flip(from, to);
        count = -1;
    }

    @Override
    public void and(BitSet set) {
        super.and(set);
        count = -1;
    }

    @Override
    public void or(BitSet set) {
        super.or(set);
        count = -1;
    }

    @Override
    public void xor(BitSet set) {
        super.xor(set);
        count = -1;
    }

    @Override
    public void andNot(BitSet set) {
        super.andNot(set);
        count = -1;
    }

}
