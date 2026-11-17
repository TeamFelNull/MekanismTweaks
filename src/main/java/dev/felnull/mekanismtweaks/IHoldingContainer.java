package dev.felnull.mekanismtweaks;

public interface IHoldingContainer {

    int getChestSlots();

    default int getChestColumns() {
        return EnchantmentEffect.chestColumns(getChestSlots());
    }

    default int getChestRows() {
        return EnchantmentEffect.chestRows(getChestSlots());
    }

    default int getExtraWidth() {
        return 18 * (getChestColumns() - 9);
    }

    default int getExtraHeight() {
        return 18 * (getChestRows() - 6);
    }

}
