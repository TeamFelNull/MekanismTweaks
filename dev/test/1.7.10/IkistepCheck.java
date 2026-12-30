import dev.felnull.mekanismtweaks.misc.Ikistep;

public class IkistepCheck {

    public static void main(String[] args) {
        check("air-jump energy is zero at ground level", Ikistep.midairJumpCost(0, 50, 0.5) == 0);
        check("air-jump energy scales by ground distance in normal step heights", Ikistep.midairJumpCost(1, 50, 0.5) == 100);
        check("air-jump energy preserves fractional ground distance", Ikistep.midairJumpCost(0.25, 50, 0.5) == 25);
        check("kick dust keeps its base count", Ikistep.kickParticleCount(0) == 30);
        check("kick dust scales by distance", Ikistep.kickParticleCount(1.5) == 45);
        check("kick dust caps at 375", Ikistep.kickParticleCount(40) == 375);
        check("air-kick speed is 0.30 straight down", Ikistep.airKickSpeed(0) == 0.30);
        check("air-kick speed is 0.15 at 45 degrees", Math.abs(Ikistep.airKickSpeed(Math.PI / 4) - 0.15) < 1.0E-12);
        System.exit(GabaAnaCheck.fails == 0 ? 0 : 1);
    }

    private static void check(String name, boolean ok) {
        GabaAnaCheck.check(name, ok);
    }

}
