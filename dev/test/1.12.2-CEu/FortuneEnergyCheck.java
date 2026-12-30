import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.MekanismModules;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.util.math.BlockPos;

/** What Fortune Units take for each block mined, by the way every block mined drops. */
// devtest: with Mixins
public class FortuneEnergyCheck extends Gear {

    private static AttackSpoilsCheck.Field world;
    private static Wearer player;
    private static IEnergyContainer energy;
    private static double use;

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.enchantingModuleXPEnergyCalc = true;
        MekanismTweaks.energyPerXp = 400;
        world = AttackSpoilsCheck.Field.create();
        player = (Wearer) unsafe.allocateInstance(Wearer.class);
        player.world = world;
        player.capabilities = new PlayerCapabilities();
        player.held = with(new ItemMekaTool(), MekanismModules.FORTUNE_UNIT, 8);
        for (int i = 0; i < 8; i++) ((ItemMekaTool) player.held.getItem()).addModule(player.held, MekanismModules.ENERGY_UNIT);
        energy = StorageUtils.getEnergyContainer(player.held, 0);
        use = ModuleEffect.enchantingEnergy(Enchantments.FORTUNE, 8);
        check("8 Fortune Units take " + use + " J of " + energy.getMaxEnergy(), use > 1E8 && use < energy.getMaxEnergy());

        for (Block block : new Block[]{Blocks.STONE, Blocks.IRON_ORE, Blocks.DIRT, Blocks.LOG}) check(block.getRegistryName() + " takes the energy", Math.abs(mine(block, 1E12)[1] - use) < 1);
        int more = 0, wrong = 0;
        for (int i = 0; i < 200; i++) {
            double[] mined = mine(Blocks.DIAMOND_ORE, 1E12);
            if (mined[0] > 1) more++;
            if (Math.abs(mined[1] - use) > 1) wrong++;
        }
        check("200 diamond ores take the energy each, and " + more + " drop more", more > 100 && wrong == 0);
        boolean plain = true;
        for (int i = 0; i < 50; i++) plain &= mine(Blocks.DIAMOND_ORE, use - 1)[0] == 1;
        check("Without as much they drop one", plain);
        System.exit(fails == 0 ? 0 : 1);
    }

    /** The items dropped and the energy taken. */
    private static double[] mine(Block block, double stored) {
        world.spawned.clear();
        energy.setEnergy(Math.min(stored, energy.getMaxEnergy()));
        double before = energy.getEnergy();
        block.harvestBlock(world, player, BlockPos.ORIGIN, block.getDefaultState(), null, player.held.copy()); // A copy, as the game gives it.
        int dropped = 0;
        for (Entity item : world.spawned) dropped += ((EntityItem) item).getItem().getCount();
        return new double[]{dropped, before - energy.getEnergy()};
    }

}
