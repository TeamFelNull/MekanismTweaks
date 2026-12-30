import dev.felnull.mekanismtweaks.module.StageLabels;

/** Lays the module screen's labels out for every count of stages, selection and GUI scale. */
public class StageLabelsCheck {

    private static final float START = 10, BAR = 78, SCALE = 0.7F; // As Mekanism's EnumToggle.
    private static int fails;

    public static void main(String[] args) {
        for (int pixels = 1; pixels <= 4; pixels++) {
            String wrong = null;
            for (int stages = 1; stages <= 64 && wrong == null; stages++) {
                String[] labels = new String[stages + 1];
                for (int units = 0; units <= stages; units++) labels[units] = String.valueOf(units < 3 ? 2 * units : 8 * (units * units / 8));
                for (int selected = 0; selected <= stages && wrong == null; selected++) wrong = wrong(labels, selected, pixels);
            }
            check("Range labels at GUI scale " + pixels + (wrong == null ? "" : ": " + wrong), wrong == null);
        }

        float[] efficiency = scales(3, 2, "0", "4", "16", "32", "64", "128", "256", "512", "1024", "2048");
        boolean smaller = true;
        for (int option = 1; option < efficiency.length; option++) smaller &= efficiency[option] > 0 && efficiency[option] <= efficiency[option - 1] + 1e-4;
        check("Efficiency shows all up to 2048, smaller the more digits", smaller && efficiency[9] < efficiency[7] && efficiency[7] < efficiency[4]);
        float[] delay = scales(3, 6, "Off", "60s", "53s", "45s", "38s", "30s", "23s", "15s", "7.5s");
        boolean even = true;
        for (float scale : delay) even &= scale * 3 > 1.3 && scale * 3 < 1.9;
        check("Scan Delay shows all about as large", even);
        String[] radii = new String[18], thresholds = new String[16];
        for (int radius = 0; radius < radii.length; radius++) radii[radius] = String.valueOf(radius);
        for (int stage = 0; stage < thresholds.length; stage++) thresholds[stage] = 2 * stage + 2 + "%";
        float[] radius = scales(3, 17, radii), threshold = scales(3, 15, thresholds);
        check("Frosting Radius leaves some out rather than shrink from 10 on", radius[1] == 0 && radius[2] > 0.69 && radius[15] > 0.6);
        check("Execution Threshold leaves some out rather than shrink", threshold[1] == 0 && threshold[15] > 0.45 && threshold[13] > 0.45);
        float[] health = scales(3, 3, "Off", "Bar", "Text", "Bar + Text");
        check("Text stays large beside Bar + Text, which shrinks to about 0.5", health[2] > 0.69 && health[3] > 0.48);
        for (String[] labels : new String[][]{radii, thresholds, {"Off", "Bar", "Text", "Bar + Text"}, {"0.0", "0.05", "0.1", "0.25", "0.5", "0.75", "1.0", "1.25", "1.5"}, {"1.0", "1.5", "2.0", "2.5", "3.0", "3.5", "4.0", "4.5", "5.0"}, {"0", "4", "16", "32", "64", "128", "256", "512", "1024", "2048"}}) {
            StringBuilder line = new StringBuilder("     ");
            float[] scales = scales(3, labels.length - 1, labels);
            for (int option = 0; option < labels.length; option++) if (scales[option] > 0) line.append(String.format(" %s(%.2f)", labels[option], scales[option] * 3));
            System.out.println(line);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static String wrong(String[] labels, int selected, int pixels) {
        float[][] places = StageLabels.place(widths(labels), selected, START, BAR, SCALE, pixels);
        int last = labels.length - 1;
        String of = last + " stages, " + selected + " selected: ";
        if (places[0] == null || places[last] == null || places[selected] == null) return of + "the first, the last or the selected is missing";
        float right = -1;
        for (int option = 0; option <= last; option++) {
            if (places[option] == null) continue;
            float scale = (places[option][1] - places[option][0]) / width(labels[option]);
            if (scale < Math.min(SCALE, 1F / pixels) - 1e-3) return of + labels[option] + " is at scale " + scale;
            if (places[option][0] < right - 0.26 / pixels) return of + labels[option] + " is over the one before";
            if (places[option][0] < -0.5 / pixels || places[option][1] > 2 * START + BAR + 0.5 / pixels) return of + labels[option] + " is out of the screen";
            right = places[option][1];
        }
        return null;
    }

    private static float[] scales(int pixels, int selected, String... labels) {
        float[][] places = StageLabels.place(widths(labels), selected, START, BAR, SCALE, pixels);
        float[] scales = new float[labels.length];
        for (int option = 0; option < labels.length; option++) scales[option] = places[option] == null ? 0 : (places[option][1] - places[option][0]) / width(labels[option]);
        return scales;
    }

    private static float[] widths(String[] labels) {
        float[] widths = new float[labels.length];
        for (int option = 0; option < labels.length; option++) widths[option] = width(labels[option]);
        return widths;
    }

    /** As Minecraft's font. */
    private static float width(String label) {
        float width = 0;
        for (char c : label.toCharArray()) width += c == '.' ? 2 : c == 'f' ? 5 : c == ' ' || c == 't' ? 4 : 6;
        return width;
    }

    private static void check(String name, boolean passed) {
        System.out.println((passed ? "ok   " : "FAIL ") + name);
        if (!passed) fails++;
    }

}
