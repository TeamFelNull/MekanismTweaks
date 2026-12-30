package dev.felnull.mekanismtweaks.upgrade;

/**
 * Static class members for Mixin classes (for they don't allow them)
 */
public class Temp {

    /** Avoid injecting inside an injection. */
    public static final ThreadLocal<Boolean> isInjecting = ThreadLocal.withInitial(() -> false);
    /** Avoid performing the operation when it cannot operate. */
    public static final ThreadLocal<Boolean> hasOperated = ThreadLocal.withInitial(() -> false);

    /**
     * Perform excess operations.
     *
     * @deprecated Use {@link #injectProgress(IProgressData, Runnable)}.
     */
    @Deprecated
    public static void inject(int ticksRequired, Runnable operation) {
        if (!isInjecting.get()) {
            isInjecting.set(true);
            for (int i = ticksRequired; i < 0; i++) {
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
    public static void injectHomoo(int ticksRequired, Runnable operation) {
        if (!isInjecting.get()) {
            isInjecting.set(true);
            for (int i = ticksRequired; i < 0; i++) {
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
            if (data.nin$ticksRequired() < 0) {

                // Excessive accumulation in machines that hold progress is NG.
                if (data.nin$progress() >= 20)
                    data.nin$setProgress(data.nin$progress() % 20);

                data.nin$addProgress(-data.nin$ticksRequired()); // add excess progress
                operateProgress(data, operation);
            } else if (data.nin$progress() > 0) {
                data.nin$setProgress(0);
            }
            hasOperated.set(false);
        }
    }

    /** Performs the operations of the progress, 20 each, until one cannot operate even after ejecting the outputs, which leaves its progress. Returns whether any operated. */
    public static boolean operateProgress(IProgressData data, Runnable operation) {
        boolean operated = false;
        isInjecting.set(true);
        do {
            for (int progress; (progress = data.nin$progress()) >= 20; operated = true) {
                hasOperated.set(false);
                data.nin$subProgress(20);
                operation.run();
                data.nin$setProgress(hasOperated.get() ? progress - 20 : progress); // Machines clear it on clogging.
                if (!hasOperated.get()) break;
            }
        } while (data.nin$ejectOutputs());
        data.nin$postProcessing();
        isInjecting.set(false);
        hasOperated.set(false);
        return operated;
    }

    /** Limit the required time so the initial operation plus excess operations stays within the configured count. */
    public static int limitTicksRequired(int ticksRequired, int maxOperations) {
        return Math.max(ticksRequired, -20 * (maxOperations - 1));
    }

    /** Avoid initializing excess progress. */
    public static void modifyOperatingTicksLater(IProgressData data, int value) {
        value = data.nin$toProgress(value);
        if (!(value == 0 && data.nin$ticksRequired() < 0)) data.nin$setProgress(value);
    }

    /** Avoid consuming energy while performing excess operations. */
    public static double correctEnergyPerTick(double energyPerTick) {
        return isInjecting.get() ? 0 : energyPerTick;
    }

}
