package dev.felnull.mekanismtweaks.upgrade;

import mekanism.api.Coord4D;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** The places a pump sucked from, picked in random order as they are asked for: Mekanism shuffles a copy of them all at each suck, which with many sucks a tick takes longer the more it has sucked. */
public class PumpNodes extends AbstractSet<Coord4D> {

    private final List<Coord4D> nodes = new ArrayList<>();
    private final Map<Coord4D, Integer> indices = new HashMap<>();

    @Override
    public boolean add(Coord4D node) {
        if (indices.putIfAbsent(node, nodes.size()) != null) return false;
        return nodes.add(node);
    }

    @Override
    public boolean remove(Object node) {
        Integer index = indices.remove(node);
        if (index == null) return false;
        Coord4D last = nodes.remove(nodes.size() - 1);
        if (index < nodes.size()) {
            nodes.set(index, last);
            indices.put(last, index);
        }
        return true;
    }

    @Override
    public boolean contains(Object node) {
        return indices.containsKey(node);
    }

    @Override
    public void clear() {
        nodes.clear();
        indices.clear();
    }

    @Override
    public int size() {
        return nodes.size();
    }

    @Override
    public Iterator<Coord4D> iterator() {
        return Collections.unmodifiableList(nodes).iterator();
    }

    /** Any of those left each time, as the pump removes each it finds nothing to suck at. */
    public List<Coord4D> picked() {
        return new AbstractList<Coord4D>() {

            @Override
            public Coord4D get(int index) {
                return nodes.get(index);
            }

            @Override
            public int size() {
                return nodes.size();
            }

            @Override
            public Iterator<Coord4D> iterator() {
                return new Iterator<Coord4D>() {

                    @Override
                    public boolean hasNext() {
                        return !nodes.isEmpty();
                    }

                    @Override
                    public Coord4D next() {
                        return nodes.get(ThreadLocalRandom.current().nextInt(nodes.size()));
                    }

                };
            }

        };
    }

}
