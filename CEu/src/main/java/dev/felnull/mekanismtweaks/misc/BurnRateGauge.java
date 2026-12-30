package dev.felnull.mekanismtweaks.misc;

import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.common.util.MekanismUtils;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;

/** A fusion reactor's tank, full at the size Mekanism's would have for what it burns. */
public class BurnRateGauge extends GuiFluidGauge {

    private final TileEntityReactorController controller;

    public BurnRateGauge(IGuiWrapper gui, IExtendedFluidTank tank, Type type, int x, int y, TileEntityReactorController controller) {
        super(gui, tank, type, x, y);
        this.controller = controller;
    }

    @Override
    public int getScaledLevel() {
        IExtendedFluidTank tank = getTank();
        if (tank == null || tank.isEmpty() || controller.getReactor() == null) return super.getScaledLevel();
        double part = tank.getFluidAmount() / ((FusionReactorState.Controller) controller).nin$getTankFor(tank.getCapacity(), ((FusionReactorState) controller.getReactor()).nin$getBurnRate());
        return Math.max(1, MekanismUtils.clampToInt(Math.round(Math.min(1, part) * getFillDimension())));
    }

}
