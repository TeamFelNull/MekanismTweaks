package dev.felnull.mekanismtweaks.misc;

import mekanism.api.Coord4D;
import mekanism.common.multiblock.IMultiblock;
import mekanism.common.multiblock.IStructuralMultiblock;
import mekanism.common.multiblock.MultiblockManager;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.tile.TileEntityMultiblock;
import mekanism.common.tile.TileEntityStructuralGlass;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Whose the walls between two multiblocks are: of the one that formed first, until it falls apart. */
public class MultiblockRooms {

    /** A room with walls that may be whole. */
    public static class Room {

        public final RoomPlace place;
        /** Of any shape, or null for a box. */
        public final SealedRoom sealed;
        /** Known once it is whole, with the blocks in it. */
        public final Set<Coord4D> walls = new HashSet<>(), parts = new HashSet<>();
        /** What it makes with all its walls. */
        private SynchronizedData<?> structure;
        private Protocol protocol;

        public Room(RoomPlace place, SealedRoom sealed) {
            this.place = place;
            this.sealed = sealed;
        }

    }

    public interface Protocol extends UnlimitedSize {

        /** Not where the kind has a search of its own, as an add-on's may. */
        default boolean nin$findsRooms() {
            return true;
        }

        /** Those the block may be in the walls of. */
        Collection<Room> nin$findRooms(Coord4D wall);

        boolean nin$isWhole(Room room);

        /** What the room makes with those of its walls that are its own, or null. */
        SynchronizedData<?> nin$build(Room room, Set<Coord4D> walls);

        /** Of the block's own, or with null takes its structure apart. */
        void nin$form(SynchronizedData<?> structure);

    }

    public interface Wall {

        /** The last whose wall it was, though it may be no more. */
        RoomPlace nin$getRoom();

        void nin$setRoom(RoomPlace room);

        /** Is as good as new, with no reference to what a structure of it had. */
        void nin$forget();

        /** Looks for its rooms again in a while. */
        void nin$retry();

        /** Null where it finds no rooms. */
        Protocol nin$getProtocol();

    }

    private static class Formed {

        final RoomPlace place;
        /** One of its own. */
        final Coord4D wall;
        private final WeakReference<SynchronizedData<?>> structure;

        Formed(RoomPlace place, Coord4D wall, SynchronizedData<?> structure) {
            this.place = place;
            this.wall = wall;
            this.structure = new WeakReference<>(structure);
        }

        /** Null while it waits for its contents or for a chunk. */
        SynchronizedData<?> getStructure(World world) {
            TileEntity tile = WorldBlocks.isLoaded(world, wall) ? wall.getTileEntity(world) : null;
            SynchronizedData<?> structure = tile instanceof TileEntityMultiblock ? ((TileEntityMultiblock<?>) tile).structure : null;
            return structure != null && structure == this.structure.get() && !structure.destroyed ? structure : null;
        }

    }

    private static final Map<World, Map<MultiblockManager<?>, Map<RoomPlace, Formed>>> worlds = new WeakHashMap<>();

    private static Map<RoomPlace, Formed> formed(World world, MultiblockManager<?> manager) {
        return worlds.computeIfAbsent(world, key -> new HashMap<>()).computeIfAbsent(manager, key -> new LinkedHashMap<>());
    }

    private static boolean isLoaded(World world, RoomPlace place) {
        return WorldBlocks.isLoaded(world, place.min, place.max);
    }

    private static List<Coord4D> positions(RoomPlace place, World world) {
        List<Coord4D> positions = new ArrayList<>();
        for (int x = place.min[0]; x <= place.max[0]; x++) for (int y = place.min[1]; y <= place.max[1]; y++) for (int z = place.min[2]; z <= place.max[2]; z++) positions.add(WorldBlocks.at(world, x, y, z));
        return positions;
    }

    /** Looks at the rooms the tile may be in the walls of, even at those that have formed in the tick if again. False if its kind finds none. */
    public static boolean update(TileEntityMultiblock<?> tile, boolean again) {
        return update(tile, Coord4D.get(tile), again);
    }

    /** At those around a wall of the tile's kind. */
    private static boolean update(TileEntityMultiblock<?> tile, Coord4D wall, boolean again) {
        if (((Wall) tile).nin$getProtocol() == null) return false;
        new Update(tile).run(wall, again);
        return true;
    }

    /** Every kind the glass is a wall of has a block of its own where the glass ends. False if there is none with walls to share. */
    public static boolean update(TileEntityStructuralGlass glass, boolean again) {
        World world = WorldBlocks.world(glass);
        Coord4D wall = Coord4D.get(glass);
        Map<Object, IMultiblock<?>> ends = new LinkedHashMap<>();
        for (int side = 0; side < 6; side++) {
            int[] way = {0, 0, 0};
            way[side / 2] = side % 2 * 2 - 1;
            Coord4D end = wall;
            TileEntity tile;
            do {
                end = WorldBlocks.at(world, WorldBlocks.x(end) + way[0], WorldBlocks.y(end) + way[1], WorldBlocks.z(end) + way[2]);
                tile = WorldBlocks.isLoaded(world, end) ? end.getTileEntity(world) : null;
            } while (tile instanceof IStructuralMultiblock);
            if (tile instanceof IMultiblock) ends.putIfAbsent(tile instanceof TileEntityMultiblock ? ((TileEntityMultiblock<?>) tile).getManager() : tile.getClass(), (IMultiblock<?>) tile);
        }
        if (!ends.values().removeIf(end -> end instanceof TileEntityMultiblock && update((TileEntityMultiblock<?>) end, wall, again))) return false;
        ends.values().forEach(WorldBlocks::update);
        return true;
    }

    /** Whether it is in the walls of the structure's box, whosever it is. */
    public static boolean isWall(SynchronizedData<?> structure, Coord4D pos) {
        return isWall(new RoomPlace(WorldBlocks.of(structure.minLocation), WorldBlocks.of(structure.maxLocation), 0), pos);
    }

    private static boolean isWall(RoomPlace place, Coord4D pos) {
        return place.isWall(WorldBlocks.x(pos), WorldBlocks.y(pos), WorldBlocks.z(pos));
    }

    /** Those of the structure's box, whosever they are. */
    public static int countWalls(SynchronizedData<?> structure) {
        return structure.volume - (structure.volLength - 2) * (structure.volHeight - 2) * (structure.volWidth - 2);
    }

    /** A block of each of the others the tile is a wall of. */
    public static List<TileEntityMultiblock<?>> getOthers(TileEntityMultiblock<?> tile) {
        List<TileEntityMultiblock<?>> others = new ArrayList<>();
        World world = WorldBlocks.world(tile);
        Coord4D pos = Coord4D.get(tile);
        for (Formed formed : formed(world, tile.getManager()).values()) {
            if (!isWall(formed.place, pos)) continue;
            SynchronizedData<?> structure = formed.getStructure(world);
            if (structure != null && structure != tile.structure) others.add((TileEntityMultiblock<?>) formed.wall.getTileEntity(world));
        }
        return others;
    }

    /** One change of a wall. */
    private static class Update {

        private final World world;
        private final TileEntityMultiblock<?> tile;
        private final MultiblockManager<?> manager;
        private final Map<RoomPlace, Formed> rooms;
        private final Map<RoomPlace, Boolean> standing = new HashMap<>(), emptied = new HashMap<>();

        Update(TileEntityMultiblock<?> tile) {
            this.tile = tile;
            world = WorldBlocks.world(tile);
            manager = tile.getManager();
            rooms = formed(world, manager);
        }

        void run(Coord4D wall, boolean again) {
            List<Room> whole = new ArrayList<>();
            Set<RoomPlace> kept = new HashSet<>();
            for (Room room : protocol(tile).nin$findRooms(wall)) {
                Formed formed = rooms.get(room.place);
                SynchronizedData<?> structure = formed == null || again ? null : formed.getStructure(world);
                List<Object> key = Arrays.asList(manager, room.place);
                if (structure != null && structure.didTick || BoxSearch.together && BoxSearch.isLooked(world, world.getTotalWorldTime(), key)) {
                    kept.add(room.place);
                    if (formed != null && formed.wall.equals(Coord4D.get(tile)) && formed.getStructure(world) == null) ((Wall) tile).nin$retry(); // Which it was to do now.
                    continue;
                }
                if (BoxSearch.together) BoxSearch.setLooked(world, world.getTotalWorldTime(), key);
                if (!isWhole(tile, room)) continue;
                whole.add(room);
                kept.add(room.place);
            }

            List<Formed> broken = new ArrayList<>();
            for (Formed formed : rooms.values()) if (!kept.contains(formed.place) && isWall(formed.place, wall) && !stands(formed.place, formed.wall)) broken.add(formed);
            for (Formed formed : broken) {
                rooms.remove(formed.place);
                standing.put(formed.place, false);
                takeApart(formed);
            }

            Map<Room, Integer> own = new HashMap<>();
            for (Room room : whole) own.put(room, rooms.containsKey(room.place) ? -1 : countOwn(room, whole));
            whole.sort(Comparator.comparing(own::get));
            for (Room room : whole) {
                Formed formed = form(room) ? null : rooms.remove(room.place);
                if (formed != null) takeApart(formed);
            }
            for (Formed formed : broken) passOn(formed.place);
        }

        private Protocol protocol(TileEntityMultiblock<?> tile) {
            return ((Wall) tile).nin$getProtocol();
        }

        private boolean isWhole(TileEntityMultiblock<?> tile, Room room) {
            Protocol protocol = protocol(tile);
            if (!protocol.nin$isWhole(room)) return false;
            room.protocol = protocol;
            room.structure = protocol.nin$build(room, room.walls);
            return room.structure != null;
        }

        /** Whether the room is there, or may be in chunks that are not loaded. */
        private boolean stands(RoomPlace place, Coord4D wall) {
            Boolean known = standing.get(place);
            if (known != null) return known;
            boolean stands = !isLoaded(world, place);
            TileEntity tile = stands ? null : wall.getTileEntity(world);
            if (tile instanceof TileEntityMultiblock && ((TileEntityMultiblock<?>) tile).getManager() == manager)
                for (Room room : protocol((TileEntityMultiblock<?>) tile).nin$findRooms(wall)) if (room.place.equals(place) && isWhole((TileEntityMultiblock<?>) tile, room)) stands = true;
            standing.put(place, stands);
            return stands;
        }

        private void takeApart(Formed formed) {
            SynchronizedData<?> structure = formed.structure.get();
            if (structure == null) return;
            for (Coord4D location : structure.locations) {
                TileEntity tile = location.getTileEntity(world);
                if (!(tile instanceof TileEntityMultiblock) || ((TileEntityMultiblock<?>) tile).structure != structure) continue;
                protocol((TileEntityMultiblock<?>) tile).nin$form(null);
                return;
            }
        }

        /** Its walls beside no other room that is to form. With the fewest first, each is left one that keeps its contents. */
        private int countOwn(Room room, List<Room> whole) {
            int own = 0;
            for (Coord4D wall : room.walls) {
                boolean isShared = !(wall.getTileEntity(world) instanceof TileEntityMultiblock) || !isFree(room, wall, false);
                for (Room other : whole) isShared |= other != room && other.walls.contains(wall);
                if (!isShared) own++;
            }
            return own;
        }

        /** Whether it is no other's, nor the last to have the contents of one that fell apart beside a room that has its own. */
        private boolean isFree(Room room, Coord4D wall, boolean hasContents) {
            TileEntity tile = wall.getTileEntity(world);
            if (tile instanceof TileEntityStructuralGlass) {
                Coord4D master = ((TileEntityStructuralGlass) tile).master;
                TileEntity owner = master == null ? null : master.getTileEntity(world);
                return !(owner instanceof TileEntityMultiblock) || ((TileEntityMultiblock<?>) owner).structure == null || room.place.equals(((Wall) owner).nin$getRoom());
            }
            RoomPlace other = getOther(room, wall, tile);
            if (other == null) return true;
            if (rooms.containsKey(other) || stands(other, wall)) return false;
            return other.overlaps(room.place) || !hasContents || !isEmptied(other, room);
        }

        /** The other whose wall it was last. */
        private RoomPlace getOther(Room room, Coord4D wall, TileEntity tile) {
            RoomPlace other = tile instanceof Wall ? ((Wall) tile).nin$getRoom() : null;
            return other == null || other.equals(room.place) || !isWall(other, wall) ? null : other;
        }

        /** Whether all that is left of the place is walls of the room. */
        private boolean isEmptied(RoomPlace place, Room room) {
            Boolean known = emptied.get(place);
            if (known != null) return known;
            boolean isEmptied = true;
            for (Coord4D pos : positions(place, world)) {
                if (!isWall(place, pos)) continue;
                TileEntity tile = pos.getTileEntity(world);
                if (!(tile instanceof TileEntityMultiblock) || ((TileEntityMultiblock<?>) tile).getManager() != manager || !place.equals(((Wall) tile).nin$getRoom()) || room.walls.contains(pos)) continue;
                isEmptied = false;
                break;
            }
            emptied.put(place, isEmptied);
            return isEmptied;
        }

        /** False if it cannot with the walls that are left to it. */
        private boolean form(Room room) {
            emptied.clear();
            boolean hasContents = rooms.containsKey(room.place);
            for (Coord4D wall : room.walls) {
                if (hasContents) break;
                TileEntity tile = wall.getTileEntity(world);
                hasContents = tile instanceof Wall && room.place.equals(((Wall) tile).nin$getRoom());
            }

            Set<Coord4D> walls = new HashSet<>();
            List<TileEntityMultiblock<?>> own = new ArrayList<>();
            TileEntityMultiblock<?> first = null;
            for (Coord4D wall : room.walls) {
                if (!isFree(room, wall, hasContents)) continue;
                walls.add(wall);
                TileEntity tile = wall.getTileEntity(world);
                if (!(tile instanceof TileEntityMultiblock)) continue;
                TileEntityMultiblock<?> block = (TileEntityMultiblock<?>) tile;
                own.add(block);
                if (first == null || block == this.tile || first.structure == null && block.structure != null) first = block;
                RoomPlace other = getOther(room, wall, tile);
                if (other != null && !other.overlaps(room.place) && !isEmptied(other, room)) ((Wall) block).nin$forget();
            }
            if (first == null) return false;

            boolean isAll = walls.size() == room.walls.size() && own.contains(tile);
            Protocol protocol = isAll ? room.protocol : protocol(first);
            SynchronizedData<?> structure = isAll ? room.structure : protocol.nin$build(room, walls);
            if (structure == null) return false;
            for (TileEntityMultiblock<?> block : own) {
                if (room.place.equals(((Wall) block).nin$getRoom())) continue;
                ((Wall) block).nin$setRoom(room.place);
                block.markDirty();
            }
            rooms.put(room.place, new Formed(room.place, Coord4D.get(isAll ? tile : first), structure));
            protocol.nin$form(structure);
            structure.didTick = true;
            return true;
        }

        /** Those beside a room that fell apart form again with the walls they can take. */
        private void passOn(RoomPlace place) {
            for (Map<RoomPlace, Formed> kind : new ArrayList<>(worlds.get(world).values())) for (Formed formed : new ArrayList<>(kind.values())) {
                RoomPlace between = formed.place.meet(place);
                TileEntity tile = between == null || !isLoaded(world, formed.place) ? null : formed.wall.getTileEntity(world);
                if (tile instanceof TileEntityMultiblock && hasLeft(between, place, formed.place)) update((TileEntityMultiblock<?>) tile, formed.wall, true);
            }
        }

        private boolean hasLeft(RoomPlace between, RoomPlace place, RoomPlace by) {
            for (Coord4D pos : positions(between, world)) {
                if (!isWall(by, pos)) continue;
                TileEntity tile = pos.getTileEntity(world);
                if (tile instanceof TileEntityStructuralGlass ? ((TileEntityStructuralGlass) tile).master == null : tile instanceof Wall && place.equals(((Wall) tile).nin$getRoom())) return true;
            }
            return false;
        }

    }

}
