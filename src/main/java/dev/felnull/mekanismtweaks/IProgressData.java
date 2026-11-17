package dev.felnull.mekanismtweaks;

public interface IProgressData {

    /**
     * i.e. ticksRequired, delayLength
     */
    int reqTime();

    /**
     * i.e. operatingTicks, delay, progress
     */
    int progress();

    void setProgress(int progress);

    default void addProgress(int progress) {
        setProgress(this.progress() + progress);
    }

    default void subProgress(int progress) {
        setProgress(this.progress() - progress);
    }

    /**
     * Display excess progress as well.
     */
    default double scaledProgress() {
        return Math.min(1, reqTime() > 0 ? progress() / (double) reqTime() : progress() / 20D);
    }

    /**
     * Special processing is required for special implementations.
     */
    default void postProcessing() {
    }

    /**
     * If process and the variable that controls process are different. For her.
     */
    default int toProgress(int value){
        return value;
    }

}
