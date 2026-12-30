import cofh.core.init.CoreEnchantments;
import com.jerry.mekextras.common.content.reactor.SynchronizedExtraReactorData;
import com.jerry.mekextras.common.item.ItemNaquadahHohlraum;
import com.jerry.mekextras.common.registries.ExtraFluids;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.gas.GasStack;
import mekanism.common.MekanismFluids;
import mekanism.common.config.GeneratorsConfig;
import mekanism.common.config.MekanismConfig;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.item.ItemHohlraum;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

// devtest: with Mixins
/** Mekanism Extras' Naquadah Hohlraum takes Hohlraum's enchantments, and its reactor uses it up as they say. */
public class HohlraumCheck extends Gear {

    private static ItemNaquadahHohlraum item;

    public static void main(String[] args) throws Exception {
        setUp();
        set(ModPresence.class, "mods", null, new HashSet<>(Arrays.asList("mekanism_extras", "cofhcore")));
        MekanismTweaks.enableInfinityHohlraum = MekanismTweaks.enableUnbreaking = MekanismTweaks.enableMending = true;
        MekanismTweaks.allowMendingFluidStorage = false;
        MekanismTweaks.fluidPerXp = 10;
        ExtraFluids.register();
        item = register(31000, (ItemNaquadahHohlraum) new ItemNaquadahHohlraum().setRegistryName("mekanism_extras", "naquadah_hohlraum"));

        for (Enchantment enchantment : new Enchantment[]{Enchantments.INFINITY, Enchantments.UNBREAKING, Enchantments.MENDING})
            check("Takes " + enchantment.getName(), enchantment.canApply(new ItemStack(item)) && enchantment.canApplyAtEnchantingTable(new ItemStack(item)));
        MekanismTweaks.enableInfinityHohlraum = false;
        check("Not Infinity while disabled", !Enchantments.INFINITY.canApply(new ItemStack(item)));
        MekanismTweaks.enableInfinityHohlraum = true;

        ItemStack mended = new ItemStack(item);
        double taken = EnchantmentEffect.recharge(mended, 4);
        check("Mending takes 4 XP into 40 mB of its fuel (" + taken + ", " + amount(mended) + ")", taken == 4 && amount(mended) == 40);

        check("Not full, it is not ready", !item.isReadyForReaction(hohlraum(null, 40)));
        check("Not full, it is ready with Infinity", item.isReadyForReaction(hohlraum(Enchantments.INFINITY, 40)));
        check("Empty, it is not even with Infinity", !item.isReadyForReaction(hohlraum(Enchantments.INFINITY, 0)));

        ignite("Unenchanted, it is used up", null, 100, 100, -1);
        MekanismTweaks.enableHolding = true;
        enableHolding();
        ItemStack held = new ItemStack(item);
        held.addEnchantment(CoreEnchantments.holding, 3);
        while (GasInventorySlot.insertGas(held, new GasStack(ExtraFluids.NAQUADAH_URANIUM_FUEL, 99 - amount(held)), true) > 0) ;
        check("With Holding, 99 mB are not enough", amount(held) == 99 && !item.isReadyForReaction(held));
        GasInventorySlot.insertGas(held, new GasStack(ExtraFluids.NAQUADAH_URANIUM_FUEL, 5000), true);
        while (GasInventorySlot.insertGas(held, new GasStack(ExtraFluids.NAQUADAH_URANIUM_FUEL, 5000), true) > 0) ;
        List<String> tooltip = new ArrayList<>();
        item.addInformation(held, null, tooltip, ITooltipFlag.TooltipFlags.NORMAL);
        check("The tooltip shows what it holds (" + tooltip + ")", tooltip.get(0).endsWith("6400/6400"));
        ignite("With Holding, it is used up, what the tank has no room for too", held, null, 1000, -1);

        ignite("With Infinity, it stays with its fuel", Enchantments.INFINITY, 40, 40, 40);
        ignite("Spared by Unbreaking, it stays with its fuel", Enchantments.UNBREAKING, 100, 100, 100);
        blink();
        countKept(9);
        countKeptByFusionReactor(9);
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Left is the fuel in the Hohlraum left, or -1 for none. */
    static void ignite(String name, Enchantment enchantment, int fuel, int injected, int left) throws Exception {
        ignite(name, hohlraum(enchantment, fuel), enchantment, injected, left);
    }

    static void ignite(String name, ItemStack hohlraum, Enchantment enchantment, int injected, int left) throws Exception {
        SynchronizedExtraReactorData reactor = new SynchronizedExtraReactorData() {
            @Override public boolean isFormed() { return true; }
        };
        reactor.hohlraumSlot.setStack(hohlraum);
        Method ignite = SynchronizedExtraReactorData.class.getDeclaredMethod("igniteHohlraum");
        ignite.setAccessible(true);
        ignite.invoke(reactor);
        ItemStack after = reactor.hohlraumSlot.getStack();
        int kept = after.isEmpty() ? -1 : amount(after);
        check(name + " (" + reactor.fuelTank.getStored() + " mB injected, " + kept + " left)", reactor.fuelTank.getStored() == injected && kept == left && (enchantment == null || level(after, enchantment) > 0));
    }

    /** Ignited over and over it is seen to be, as Fusion Reactor. */
    private static void blink() {
        SynchronizedExtraReactorData reactor = new SynchronizedExtraReactorData() {
            @Override public boolean isFormed() { return true; }
        };
        reactor.hohlraumSlot.setStack(hohlraum(Enchantments.INFINITY, 40));
        reactor.setInjectionRate(98);
        reactor.plasmaTemperature = 1E9;
        StringBuilder burning = new StringBuilder();
        for (int tick = 0; tick < 9; tick++) {
            reactor.tick(null);
            if (tick == 0) check("  and its 40 mB are seen as they burn", reactor.addStructureData(new mekanism.api.TileNetworkList()).stream().anyMatch(sent -> sent instanceof net.minecraft.nbt.NBTTagCompound && ((net.minecraft.nbt.NBTTagCompound) sent).getInteger("amount") == 40));
            burning.append(reactor.burning ? reactor.fuelTank.getStored() > 0 ? 'i' : 'b' : '-');
        }
        check("With Infinity alone, it burns as it ignites, and goes out before the next (" + burning + ")", burning.toString().equals("b-b-b-b-b"));
    }

    /** Vanilla's Unbreaking spares all but 1 in (level + 1) of a tool's uses. */
    private static void countKept(int level) throws Exception {
        Method ignite = SynchronizedExtraReactorData.class.getDeclaredMethod("igniteHohlraum");
        ignite.setAccessible(true);
        int kept = 0, times = 3000;
        for (int i = 0; i < times; i++) {
            SynchronizedExtraReactorData reactor = new SynchronizedExtraReactorData() {
                @Override public boolean isFormed() { return true; }
            };
            ItemStack stack = new ItemStack(item);
            item.setStoredGas(stack, new GasStack(ExtraFluids.NAQUADAH_URANIUM_FUEL, 100));
            enchant(stack, Enchantments.UNBREAKING, level);
            reactor.hohlraumSlot.setStack(stack);
            ignite.invoke(reactor);
            if (amount(reactor.hohlraumSlot.getStack()) == 100) kept++;
        }
        check("Unbreaking " + level + " keeps " + kept + " of " + times, Math.abs(kept - times * level / (level + 1)) < 100);
    }

    private static void countKeptByFusionReactor(int level) throws Exception {
        MekanismConfig.current().generators = new GeneratorsConfig();
        ItemHohlraum hohlraum = register(31001, (ItemHohlraum) new ItemHohlraum().setRegistryName("mekanismgenerators", "hohlraum"));
        TileEntityReactorController controller = new TileEntityReactorController();
        FusionReactor reactor = new FusionReactor(controller) {
            @Override public boolean isFormed() { return true; }
        };
        int kept = 0, times = 3000;
        for (int i = 0; i < times; i++) {
            ItemStack stack = new ItemStack(hohlraum);
            while (GasInventorySlot.insertGas(stack, new GasStack(MekanismFluids.FusionFuel, 1000), true) > 0) ;
            enchant(stack, Enchantments.UNBREAKING, level);
            reactor.getHohlraumSlot().setStack(stack);
            if (!reactor.hasHohlraum()) throw new IllegalStateException("not ready");
            reactor.vaporiseHohlraum();
            if (reactor.hasHohlraum()) kept++;
        }
        check("In the fusion reactor, it keeps " + kept + " of " + times, Math.abs(kept - times * level / (level + 1)) < 100);
    }

    static ItemStack hohlraum(Enchantment enchantment, int fuel) {
        ItemStack stack = new ItemStack(item);
        if (fuel > 0) item.setStoredGas(stack, new GasStack(ExtraFluids.NAQUADAH_URANIUM_FUEL, fuel));
        if (enchantment != null) enchant(stack, enchantment, 30000);
        return stack;
    }

    static int amount(ItemStack stack) {
        GasStack gas = item.getContainedGas(stack);
        return gas == null ? 0 : gas.amount;
    }

}
