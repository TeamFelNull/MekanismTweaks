package dev.felnull.mekanismtweaks.misc;

import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidTank;

/** A fusion reactor's tank, full at the size Mekanism's would have for what it burns. */
public class BurnRateGauge extends GuiFluidGauge {

    private final IFluidInfoHandler handler;
    private final TileEntityReactorController controller;

    public BurnRateGauge(IFluidInfoHandler handler, Type type, IGuiWrapper gui, ResourceLocation def, int x, int y, TileEntityReactorController controller) {
        super(handler, type, gui, def, x, y);
        this.handler = handler;
        this.controller = controller;
    }

    @Override
    public int getScaledLevel() {
        FluidTank tank = handler.getTank();
        if (tank.getFluidAmount() == 0 || controller.getReactor() == null) return super.getScaledLevel();
        double part = tank.getFluidAmount() / ((FusionReactorState.Controller) controller).nin$getTankFor(tank.getCapacity(), ((FusionReactorState) controller.getReactor()).nin$getBurnRate());
        return (int) Math.max(1, Math.round(Math.min(1, part) * (height - 2)));
    }

}
