package dev.felnull.mekanismtweaks.module;

import java.util.Arrays;
import java.util.TreeSet;

/** The labels under a slider's options: those that fit, each as large as the space beside it lets it be, and none larger than a shorter one. One over twice as long as the one beside it takes what that leaves. */
public class StageLabels {

    private static final int SPACE = 2; // Dots between labels, besides that after each letter.
    private final float[] widths, centers, scales; // With the space.
    private final float length;
    private final int pixels;
    private final TreeSet<Integer> shown;

    /** The left and right of each label, or null where it is not shown. The widths are at scale 1, and each GUI pixel has as many screen pixels as given. */
    public static float[][] place(float[] widths, int selected, float barStart, float barLength, float scale, int pixels) {
        StageLabels labels = new StageLabels(widths, selected, barStart, barLength, scale, pixels);
        TreeSet<Integer> rest = new TreeSet<>(labels.shown), late = labels.late();
        rest.removeAll(late);
        labels.grow(rest, scale);
        labels.grow(late, scale);
        float[][] places = new float[widths.length][];
        for (int option : labels.shown) {
            float space = SPACE * labels.scales[option], start = labels.edge(option, labels.scales[option], -1) + space / 2;
            float left = ((float) Math.floor(start * pixels * 4) + 0.5F) / (4 * pixels); // Off the middle of a pixel, where the text can lose some of its dots.
            places[option] = new float[]{left, left + widths[option] * labels.scales[option]};
        }
        return places;
    }

    /** Shows the first, the last and the selected option's labels, then those that fit from the next to these on. */
    private StageLabels(float[] texts, int selected, float barStart, float barLength, float scale, int pixels) {
        this.pixels = pixels;
        int last = texts.length - 1;
        length = barLength + 2 * barStart;
        widths = new float[texts.length];
        scales = new float[texts.length];
        centers = new float[texts.length];
        for (int option = 0; option <= last; option++) {
            widths[option] = texts[option] + SPACE;
            scales[option] = Math.min(scale, least(texts[option]));
            centers[option] = barStart + barLength * option / Math.max(1, last);
        }

        if (selected != 0 && selected != last) centers[selected] += Math.max(0, overlap(0, selected)) - Math.max(0, overlap(selected, last)); // Beside the first or the last where it would be over them.
        shown = new TreeSet<>(Arrays.asList(0, selected, last));
        for (int step = 1; step < last; step++)
            for (int option : new int[]{selected - step, selected + step, step, last - step})
                if (option > 0 && option < last && !shown.contains(option) && overlap(shown.lower(option), option) <= 0.001 && overlap(option, shown.higher(option)) <= 0.001) shown.add(option);
    }

    /** The scale below which others are left out instead: a half for 2 digits and a third for 4, with each dot at least a pixel of the screen. */
    private float least(float text) {
        return Math.max(1F / pixels, 12 / (text + 12));
    }

    private float overlap(int left, int right) {
        return edge(left, scales[left], 1) - edge(right, scales[right], -1);
    }

    /** The left (-1) or right (1) of a label at the scale, which keeps off the edges of the screen. */
    private float edge(int option, float scale, int side) {
        float half = widths[option] * scale / 2;
        return Math.max(half, Math.min(length - half, centers[option])) + side * half;
    }

    /** Those over twice as long as one beside them, and those as long as these. */
    private TreeSet<Integer> late() {
        float shortest = Float.MAX_VALUE;
        for (int option : shown)
            for (Integer beside : new Integer[]{shown.lower(option), shown.higher(option)})
                if (beside != null && widths[option] > 2 * widths[beside]) shortest = Math.min(shortest, widths[option]);
        TreeSet<Integer> late = new TreeSet<>();
        for (int option : shown) if (widths[option] >= shortest) late.add(option);
        return late;
    }

    /** Grows them together, until one meets the next or the edge, which stops it and those at least as long. */
    private void grow(TreeSet<Integer> growing, float most) {
        while (!growing.isEmpty()) {
            float scale = most, shortest = 0;
            for (int option : growing) {
                float fitting = fitting(option, growing);
                if (fitting > scale || fitting == scale && widths[option] >= shortest) continue;
                scale = fitting;
                shortest = widths[option];
            }
            float stopped = shortest;
            for (int option : growing) if (widths[option] >= stopped) scales[option] = scale;
            growing.removeIf(option -> widths[option] >= stopped);
        }
    }

    private float fitting(int option, TreeSet<Integer> growing) {
        float fitting = length / widths[option];
        Integer left = shown.lower(option), right = shown.higher(option);
        if (left != null) fitting = Math.min(fitting, meeting(length - centers[left], length - centers[option], left, option, growing));
        if (right != null) fitting = Math.min(fitting, meeting(centers[right], centers[option], right, option, growing));
        return fitting;
    }

    /** The scale at which the label meets the one beside it, by how far that one and this one are from the edge on this one's side. */
    private float meeting(float across, float edge, int beside, int option, TreeSet<Integer> growing) {
        float meeting = Float.MAX_VALUE;
        for (boolean atEdge : new boolean[]{false, true}) for (boolean besideAtEdge : new boolean[]{false, true}) { // Each is either about its option or held at the edge, whichever reaches farther.
            float space = (besideAtEdge ? length : across) - (atEdge ? 0 : edge);
            float width = widths[option] * (atEdge ? 1 : 0.5F), besideWidth = widths[beside] * (besideAtEdge ? 1 : 0.5F);
            meeting = Math.min(meeting, growing.contains(beside) ? space / (width + besideWidth) : (space - besideWidth * scales[beside]) / width);
        }
        return meeting;
    }

}
