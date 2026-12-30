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

    /** Ejects the outputs, giving whether any left, which makes room for the operations to go on. */
    default boolean nin$ejectOutputs() {
        return OutputEjector.eject(this);
    }

    /** Special processing is required for special implementations. */
    default void nin$postProcessing() {
    }

    /** If process and the variable that controls process are different. For her. */
    default int nin$toProgress(int value) {
        return value;
    }

}
