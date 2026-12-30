import dev.felnull.mekanismtweaks.misc.PlasmaHeat;

public class PlasmaHeatCheck {

    public static void main(String[] args) {
        PlasmaHeat plasma = new PlasmaHeat(1E8, 100, 1);
        double once = plasma.laser(0, 1E9);
        double split = 0;
        for (int i = 0; i < 1000; i++) split = plasma.laser(split, 1E6);
        check("1 GJ ignites, all at once and in parts", near(once, 1E8) && near(split, once));
        check("plasma holds 1 J per K", near(plasma.heat(1E8), 1E8) && near(plasma.temperature(1E8), 1E8));
        PlasmaHeat larger = new PlasmaHeat(1E8, 100, 8);
        check("eight times the volume takes eight times the energy", near(larger.laser(0, 8E9), once) && near(larger.heat(1E8), 8E8));
        double rise = plasma.laser(1E8, 1000) - 1E8;
        check("at ignition the laser converts 1 / 23.5", Math.abs(rise / (1000 / 23.5) - 1) < 1E-5);
    }

    private static boolean near(double actual, double expected) {
        return Math.abs(actual / expected - 1) < 1E-8;
    }

    private static void check(String name, boolean passed) {
        System.out.println((passed ? "ok   " : "FAIL ") + name);
        if (!passed) throw new AssertionError(name);
    }

}
