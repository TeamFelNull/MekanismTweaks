// devtest: with Mixins
// devtest: not 1.7.10-v7
// devtest: not 1.7.10-v8
// devtest: without enchant | misc | enchant misc

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.content.turbine.TurbineUpdateProtocol;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;

import java.lang.reflect.Field;
import java.util.HashMap;

/** The turbine as in MultiblockCategoriesCheck. */
public class TurbineCategoriesCheck extends Boxes {

    public static void main(String[] args) throws Exception {
        setUpBoxes();
        for (Field setting : MekanismTweaks.class.getFields()) if (setting.getName().matches("(unlimit|allowHolding)[A-Z].*")) setting.setBoolean(null, true);
        box("TurbineCasing", 7, 9, 7);
        boolean hasHolding = world.getTileEntity(BlockPos.ORIGIN) instanceof Holding.Tile, hasSizes = ((MultiblockRooms.Wall) world.getTileEntity(BlockPos.ORIGIN)).nin$getProtocol().nin$isUnlimited();
        for (int y = 1; y < 5; y++) {
            put(3, y, 3, "TurbineRotor");
            TileEntityTurbineRotor rotor = (TileEntityTurbineRotor) world.getTileEntity(new BlockPos(3, y, 3));
            rotor.blades = 8; // Of all the rotors.
            for (int at = 1; at < 5; at++) rotor.rotors.add(new BlockPos(3, at, 3).coord());
        }
        put(3, 5, 3, "RotationalComplex");
        for (int x = 1; x < 6; x++) for (int z = 1; z < 6; z++) if (x != 3 || z != 3) put(x, 5, z, "PressureDisperser");
        put(3, 6, 3, "ElectromagneticCoil");
        put(1, 6, 1, "SaturatingCondenser");
        put(3, 8, 3, "TurbineVent");
        SynchronizedTurbineData plain = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        check("A turbine holds " + plain.getFluidCapacity() + ", with " + plain.blades + " blades", plain.getFluidCapacity() == 196 * TurbineUpdateProtocol.FLUID_PER_TANK && plain.blades == 8);
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (hasHolding && world.getTileEntity(pos) instanceof Holding.Tile) hold(pos, 1);
        SynchronizedTurbineData held = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        check("  with Holding I " + (held == null ? "its longer blades do not fit" : held.getFluidCapacity()), hasHolding ? held == null : held.getFluidCapacity() == plain.getFluidCapacity());
        for (int y = 1; y < 5 && hasHolding; y++) hold(new BlockPos(3, y, 3), y == 1 ? 1 : 0);
        held = (SynchronizedTurbineData) find(BlockPos.ORIGIN);
        check("    in the lowest rotor only, " + held.blades + " blades, " + held.coils + " coils", held.blades == (hasHolding && !hasSizes ? 14 : 8) && held.coils == (hasHolding ? 4 : 1));
        System.exit(fails == 0 ? 0 : 1);
    }

}
