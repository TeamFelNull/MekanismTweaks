// devtest: with Mixins

import mekanism.common.MekanismDamageSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.util.FakePlayer;

/** Mekanism's damage by a player goes through PvP and teams, as other damage by players does. */
public class DamageProtectionCheck extends Machines {

    static class Player extends FakePlayer {

        boolean attackable;
        int checks;

        Player() { super(null, null); }

        @Override public boolean canAttackPlayer(EntityPlayer other) { return attackable; }

        /** Asked by EntityPlayerMP, and again past its protection. */
        @Override
        public boolean isEntityInvulnerable(DamageSource source) {
            checks++;
            return false;
        }

    }

    public static void main(String[] args) throws Exception {
        setUp();
        Entity attacker = (Entity) unsafe.allocateInstance(Player.class);
        for (boolean attackable : new boolean[]{true, false}) {
            check("a player's attack", DamageSource.causePlayerDamage((EntityPlayer) attacker), attackable, attackable);
            check("the Automatic Attack Unit", new MekanismDamageSource("smartattackdamage").setTrueSource(attacker), attackable, attackable);
            check("a laser", MekanismDamageSource.LASER, attackable, true);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void check(String name, DamageSource source, boolean attackable, boolean harms) throws Exception {
        Player player = (Player) unsafe.allocateInstance(Player.class);
        player.attackable = attackable;
        player.capabilities = new PlayerCapabilities();
        player.capabilities.disableDamage = true; // Ends it past the protection.
        unsafe.putObject(player, unsafe.objectFieldOffset(EntityPlayerMP.class.getDeclaredField("server")), server);
        player.attackEntityFrom(source, 1);
        check(name + (harms ? " harms" : " does not harm") + " a player who " + (attackable ? "can" : "cannot") + " be attacked", player.checks == (harms ? 2 : 1));
    }

}
