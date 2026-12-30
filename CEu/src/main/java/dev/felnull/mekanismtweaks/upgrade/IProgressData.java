package dev.felnull.mekanismtweaks.upgrade;

public interface IProgressData {

    /** i.e. ticksRequired, delayLength */
    int nin$ticksRequired();

    /** i.e. operatingTicks, delay, progress */
    int nin$progress();

    void nin$setProgress(int progress);

    default void nin$addProgress(int progress) {
        nin$setProgress(this.nin$progress() + progress);
    }

    default void nin$subProgress(int progress) {
        nin$setProgress(this.nin$progress() - progress);
    }

    /** Display excess progress as well. */
    default double nin$scaledProgress() {
        return Math.min(1, nin$ticksRequired() > 0 ? nin$progress() / (double) nin$ticksRequired() : nin$progress() / 20D);
    }

    /** The laps of IExcessOperations eject instead. */
    default boolean nin$ejectOutputs() {
        return false;
    }

    /** Special processing is required for special implementations. */
    default void nin$postProcessing() {
    }

    /** If process and the variable that controls process are different. For her. */
    default int nin$toProgress(int value) {
        return value;
    }

}
