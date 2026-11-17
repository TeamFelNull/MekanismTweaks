package dev.felnull.mekanismtweaks;

import mekanism.common.tile.prefab.TileEntityMachine;

/**
 * Static class members for Mixin classes (for they don't allow them)
 */
public class Temp {

    /**
     * Avoid injecting inside an injection.
     */
    public static final ThreadLocal<Boolean> isInjecting = ThreadLocal.withInitial(() -> false);
    /**
     * Avoid performing the operation when it cannot operate.
     */
    public static final ThreadLocal<Boolean> hasOperated = ThreadLocal.withInitial(() -> false);

    /**
     * Perform excess operations.
     *
     * @deprecated Use {@link #injectProgress(IProgressData, Runnable)}.
     */
    @Deprecated
    public static void inject(int reqTime, Runnable operation) {
        if (!isInjecting.get()) {
            isInjecting.set(true);
            for (int i = reqTime; i < 0; i++) {
                operation.run();
                if (!hasOperated.get())
                    break;
                else
                    hasOperated.set(false);
            }
            isInjecting.set(false);
        } else {
            hasOperated.set(true);
        }
    }

    /**
     * For Homoo. For she has no apparent operation method.
     *
     * @deprecated Digital Miner now uses {@link #injectProgress(IProgressData, Runnable)}.
     */
    @Deprecated
    public static void injectHomoo(int reqTime, Runnable operation) {
        if (!isInjecting.get()) {
            isInjecting.set(true);
            for (int i = reqTime; i < 0; i++) {
                if (hasOperated.get()) {
                    hasOperated.set(false);
                    operation.run();
                } else {
                    break;
                }
            }
            hasOperated.set(false);
            isInjecting.set(false);
        }
    }

    public static void injectProgress(IProgressData data, Runnable operation) {
        if (!isInjecting.get() && hasOperated.get()) {
            if (data.reqTime() < 0) {

                // Excessive accumulation in machines that hold progress is NG.
                if(data.progress() >= 20)
                    data.setProgress(data.progress() % 20);

                data.addProgress(-data.reqTime()); //add excess progress
                isInjecting.set(true);
                while (hasOperated.get() && data.progress() >= 20) {
                    hasOperated.set(false);
                    data.subProgress(20); // consume 20 progress per operation
                    operation.run();
                }
                data.postProcessing();
                isInjecting.set(false);
            } else if (data.progress() > 0) {
                data.setProgress(0);
            }
            hasOperated.set(false);
        }
    }

    /**
     * Limit the required time so the initial operation plus excess operations stays within the configured count.
     */
    public static int limitReqTime(int requiredTime, int maxOperations) {
        return Math.max(requiredTime, -20 * (maxOperations - 1));
    }

    /**
     * Avoid initializing excess progress.
     */
    public static void modifyOperatingTicksLater(IProgressData data, int value) {
        value = data.toProgress(value);
        if (!(value == 0 && data.reqTime() < 0)) data.setProgress(value);
    }

    /**
     * Avoid consuming energy while performing excess operations.
     */
    public static double correctEnergyPerTick(TileEntityMachine instance) {
        return isInjecting.get() ? 0 : instance.energyPerTick;
    }

}
