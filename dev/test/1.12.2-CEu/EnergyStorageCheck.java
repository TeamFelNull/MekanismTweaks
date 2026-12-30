// devtest: with Mixins

import cofh.core.enchantment.EnchantmentHolding;
import cofh.core.init.CoreEnchantments;
import com.jerry.mekextras.common.block.BlockExtraInductionCell;
import com.jerry.mekextras.common.item.ItemBlockExtraMachine;
import com.jerry.mekextras.common.tier.ECTier;
import com.jerry.mekextras.common.tier.ICTier;
import com.jerry.mekextras.common.tier.IPTier;
import com.jerry.mekextras.common.tile.TileEntityExtraEnergyCube;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraInductionCell;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraInductionProvider;
import com.jerry.mekextras.common.util.ExtraUtils;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.misc.EnergyStorage;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.Coord4D;
import mekanism.api.energy.IEnergizedItem;
import mekanism.api.energy.IStrictEnergyAcceptor;
import mekanism.api.energy.IStrictEnergyHandler;
import mekanism.common.block.BlockBasic;
import mekanism.common.block.BlockEnergyCube;
import mekanism.common.block.states.BlockStateBasic.BasicBlock;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.config.MekanismConfig;
import mekanism.common.config.StorageConfig;
import mekanism.common.config.TierConfig;
import mekanism.common.config.options.DoubleOption;
import mekanism.common.content.matrix.SynchronizedMatrixData;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemBlockBasic;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.item.ItemEnergized;
import mekanism.common.tier.BaseTier;
import mekanism.common.tier.EnergyCubeTier;
import mekanism.common.tile.TileEntityEnergyCube;
import mekanism.common.tile.TileEntityHybridStorage;
import mekanism.common.tile.machine.TileEntityCrusher;
import mekanism.common.tile.multiblock.TileEntityInductionCasing;
import mekanism.common.tile.multiblock.TileEntityInductionCell;
import mekanism.common.tile.multiblock.TileEntityInductionProvider;
import mekanism.common.util.CableUtils;
import mekanism.common.util.ItemDataUtils;
import mekanism.common.util.MekanismPlacementData;
import mekanism.common.util.StorageUtils;
import mekceumoremachine.common.block.BlockWirelessEnergy;
import mekceumoremachine.common.config.MoreMachineConfig;
import mekceumoremachine.common.item.itemBlock.ItemBlockWirelessEnergy;
import mekceumoremachine.common.tile.machine.TileEntityWirelessChargingEnergy;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;

public class EnergyStorageCheck extends Machines {

    public static void main(String[] args) throws Exception {
        setUp();
        Field mods = ModPresence.class.getDeclaredField("mods"); // CoFH Core's Holding, which MixinPlugin reads once.
        mods.setAccessible(true);
        mods.set(null, new HashSet<>(Collections.singleton("cofhcore")));
        Capabilities.STRICT_ENERGY_CAPABILITY = capability(IStrictEnergyHandler.class);
        MekanismTweaks.enableMiscFeatures = true;
        registerLegacyEnergy();
        EnchantmentHolding holding = new EnchantmentHolding("mekanismtweaks:dev_holding");
        ForgeRegistries.ENCHANTMENTS.register(holding);
        CoreEnchantments.holding = holding;
        EnchantmentHolding.enable = true;
        MekanismTweaks.enableHolding = MekanismTweaks.allowHoldingInductionMatrix = true;

        StorageConfig config = MekanismConfig.current().storage;
        config.HybridStorageEnergy.set(100);
        DoubleOption wireless = MoreMachineConfig.local().config.BasicWirelessChargingMaxEnergy;
        wireless.set(100);
        DoubleOption unrelated = new DoubleOption(config, "SomeMachineEnergy", 100);
        DoubleOption addonRate = new DoubleOption(config, "SomeAddonChargeRate", 100);
        unrelated.set(100);
        MekanismTweaks.sanitizeEnergyStorage = false;
        check("Without SanitizeEnergyStorage: base wireless capacity", wireless.val() == 100);
        MekanismTweaks.sanitizeEnergyStorage = true;
        check("Storage settings receive 1.25 once", config.HybridStorageEnergy.val() == 125 && wireless.val() == 125);
        check("Unrelated machine settings are unaffected", unrelated.val() == 100);
        check("Charge-rate options also work for addon names", addonRate.val() == 125);

        MekanismConfig.current().general.disassemblerChargeRate.set(100);
        ItemAtomicDisassembler disassembler = new ItemAtomicDisassembler();
        ItemStack disassemblerStack = new ItemStack(disassembler);
        disassemblerStack.addEnchantment(holding, 1);
        check("Atomic Disassembler uses both multipliers on the configured charging rate", disassembler.getEnergyTransfer(disassemblerStack) == 500
                && StorageUtils.getEnergyHandler(disassemblerStack).insertEnergy(1000, Action.SIMULATE) == 500);
        check("CEu items keep their native strict energy capability", StorageUtils.getMaxEnergy(disassemblerStack) == disassembler.getEnergyCapacity(disassemblerStack));
        MekanismTweaks.sanitizeEnergyStorage = false;
        check("Disabling sanitization keeps Holding on the native charging rate", disassembler.getEnergyTransfer(disassemblerStack) == 400);
        MekanismTweaks.sanitizeEnergyStorage = true;

        ItemEnergized tabletWithCapacityRate = new ItemEnergized(20_000);
        ItemStack capacityRateStack = new ItemStack(tabletWithCapacityRate);
        capacityRateStack.addEnchantment(holding, 1);
        check("A rate derived from capacity gets each multiplier once", tabletWithCapacityRate.getEnergyTransfer(capacityRateStack) == 500);

        checkTieredStorage(holding);

        TileEntityHybridStorage tile = new TileEntityHybridStorage();
        double base = tile.getMaxEnergy();
        ItemStack stack = new ItemStack(Items.DIAMOND);
        stack.addEnchantment(holding, 1);
        ItemDataUtils.setDouble(stack, "stored", base * 3);
        MekanismPlacementData.restoreCommon(stack, null, tile);
        check("Hybrid Storage restores Holding before clamping charge", tile.getMaxEnergy() == base * 4 && tile.getEnergy() == base * 3);
        NBTTagCompound saved = new NBTTagCompound();
        tile.writeCustomNBT(saved);
        TileEntityHybridStorage loaded = new TileEntityHybridStorage();
        loaded.readCustomNBT(saved);
        check("Placed Hybrid Storage keeps its level and charge in NBT", loaded.getMaxEnergy() == base * 4 && loaded.getEnergy() == base * 3);
        ItemStack drop = new ItemStack(Items.DIAMOND);
        Holding.dropHolding(loaded, drop);
        check("Storage drops keep Holding", EnchantmentHelper.getEnchantmentLevel(holding, drop) == 1);

        ItemBlockWirelessEnergy station = new ItemBlockWirelessEnergy(new BlockWirelessEnergy());
        ItemStack stationStack = new ItemStack(station);
        TileEntityWirelessChargingEnergy stationTile = new TileEntityWirelessChargingEnergy();
        check("Wireless station reads the adjusted capacity as an item and tile",
                station.getEnergyCapacity(stationStack) == 125 && stationTile.getMaxEnergy() == 125);
        check("Wireless station accepts Holding", holding.canApply(stationStack));
        stationStack.addEnchantment(holding, 1);
        MekanismPlacementData.restoreCommon(stationStack, null, stationTile);
        check("Wireless station applies Holding as an item and tile",
                station.getEnergyCapacity(stationStack) == 500 && stationTile.getMaxEnergy() == 500);

        Item tablet = (Item) Class.forName("aeternal.ecoenergistics.common.item.ItemEcoEnergized").getConstructor(double.class).newInstance(1e12);
        ItemStack tabletStack = new ItemStack(tablet);
        check("EcoEnergistics' legacy capacity receives 1.25", ((IEnergizedItem) tablet).getMaxEnergy(tabletStack) == 1.25e12);
        check("EcoEnergistics' legacy capacity accepts Holding", holding.canApply(tabletStack));
        tabletStack.addEnchantment(holding, 1);
        check("EcoEnergistics' legacy capacity receives Holding", ((IEnergizedItem) tablet).getMaxEnergy(tabletStack) == 5e12);
        ((IEnergizedItem) tablet).setEnergy(tabletStack, 1e10);
        IStrictEnergyHandler tabletEnergy = StorageUtils.getEnergyHandler(tabletStack);
        check("CEu sees the original stored charge above the int limit", tabletEnergy != null && tabletEnergy.getEnergy(0) == 1e10);
        if (tabletEnergy != null) {
            check("CEu can simulate a charge beyond the int limit", tabletEnergy.insertEnergy(1e9, Action.SIMULATE) == 0 && tabletEnergy.getEnergy(0) == 1e10);
            check("CEu can charge beyond the int limit", tabletEnergy.insertEnergy(1e9, Action.EXECUTE) == 0
                    && ((IEnergizedItem) tablet).getEnergy(tabletStack) == 1.1e10 && StorageUtils.getStoredEnergy(tabletStack.copy()) == 1.1e10);
            tabletEnergy.setEnergy(0, 0);
            check("Draining an old tablet keeps Holding", tabletEnergy.getEnergy(0) == 0 && EnchantmentHelper.getEnchantmentLevel(holding, tabletStack) == 1);
        }

        ItemStack legacyStack = new ItemStack(new LegacyItem());
        IStrictEnergyHandler legacyEnergy = StorageUtils.getEnergyHandler(legacyStack);
        check("A legacy item without addon-specific hooks also charges beyond the int limit", legacyEnergy != null
                && legacyEnergy.insertEnergy(1e10, Action.EXECUTE) == 0 && ItemDataUtils.getDouble(legacyStack, "stored") == 1e10);

        checkExtras(holding);

        checkEmitted();
        System.exit(fails == 0 ? 0 : 1);
    }

    /** What an Energy Cube or an Induction Port pushes into a neighbour in a tick, past the 2^40 J of Mekanism CEu's. */
    private static void checkEmitted() throws Exception {
        Capabilities.ENERGY_ACCEPTOR_CAPABILITY = capability(IStrictEnergyAcceptor.class);
        for (double amount : new double[]{1e9, 1e12, 1e15}) {
            TileEntityCrusher from = place(new TileEntityCrusher(), 0), to = new TileEntityCrusher();
            ((TestWorld) from.getWorld()).tiles.put(BlockPos.ORIGIN.up(), to);
            to.setWorld(from.getWorld());
            to.setPos(BlockPos.ORIGIN.up());
            to.maxEnergy = 1e17;
            set(World.class, "provider", from.getWorld(), new WorldProviderSurface());
            CableUtils.emit(Collections.singleton(EnumFacing.UP), from.getMainEnergyContainer(), from, amount);
            check(amount + " J a tick pushed into a neighbour gives it " + to.getEnergy() + " J", to.getEnergy() == amount && from.getEnergy() == 1e15 - amount);
        }
    }

    static void checkTieredStorage(EnchantmentHolding holding) throws Exception {
        TierConfig tier = MekanismConfig.current().general.tiers.get(BaseTier.BASIC);
        tier.EnergyCubeMaxEnergy.set(2_000);
        tier.EnergyCubeOutput.set(100);
        tier.InductionCellMaxEnergy.set(4_000);
        tier.InductionProviderOutput.set(2_000);
        check("Tier settings apply 1.25 once, including the independent output", EnergyCubeTier.BASIC.getMaxEnergy() == 2500 && EnergyCubeTier.BASIC.getOutput() == 125);
        check("Creative tier limits remain unbounded", EnergyCubeTier.CREATIVE.getMaxEnergy() == Double.MAX_VALUE && EnergyCubeTier.CREATIVE.getOutput() == Double.MAX_VALUE);

        ItemBlockEnergyCube cube = new ItemBlockEnergyCube(new BlockEnergyCube());
        ItemStack cubeStack = new ItemStack(cube);
        cubeStack.addEnchantment(holding, 1);
        IStrictEnergyHandler cubeEnergy = StorageUtils.getEnergyHandler(cubeStack);
        check("Held cube displays its actual Holding capacity", cube.getEnergyCapacity(cubeStack) == 10_000 && cubeEnergy.getMaxEnergy(0) == 10_000);
        check("Held cube charges at its Holding tier rate", cubeEnergy.insertEnergy(1_000, Action.EXECUTE) == 500 && cubeEnergy.getEnergy(0) == 500);
        StorageUtils.setStoredEnergy(cubeStack, 8_000);
        TileEntityEnergyCube placedCube = new TileEntityEnergyCube();
        cube.restorePlacementData(cubeStack, null, null, BlockPos.ORIGIN, placedCube);
        check("Cube placement restores Holding before charge and shares its capacity with the container", placedCube.getEnergy() == 8_000
                && placedCube.getMaxEnergy() == 10_000 && placedCube.getEnergyContainer().getMaxEnergy() == 10_000);
        check("Placed cube's container and output use the same tier rate", placedCube.getMaxOutput() == 500
                && placedCube.getEnergyContainer().extract(1_000, Action.SIMULATE, AutomationType.INTERNAL) == 500);

        TileEntityEnergyCube creative = new TileEntityEnergyCube();
        creative.tier = EnergyCubeTier.CREATIVE;
        creative.setEnergy(Double.MAX_VALUE);
        ((Holding.Tile) creative).nin$setHoldingLevel(1);
        TestWorld world = (TestWorld) unsafe.allocateInstance(TestWorld.class);
        world.tiles = new HashMap<>();
        creative.setWorld(world);
        creative.setPos(BlockPos.ORIGIN);
        Field slot = TileEntityEnergyCube.class.getDeclaredField("chargeSlot");
        slot.setAccessible(true);
        EnergyInventorySlot charge = (EnergyInventorySlot) slot.get(creative);
        ItemAtomicDisassembler tool = new ItemAtomicDisassembler();
        charge.setStack(new ItemStack(tool));
        creative.onUpdateServer();
        ItemStack charged = charge.getStack();
        check("A Holding I creative cube charges its slot four times even though its own energy stays constant",
                StorageUtils.getStoredEnergy(charged) == 4 * tool.getEnergyTransfer(charged));

        ItemBlockBasic parts = new ItemBlockBasic(BlockBasic.getBlockBasic(BasicBlock.BASIC_BLOCK_2));
        ItemStack cellStack = new ItemStack(parts, 1, 3);
        cellStack.addEnchantment(holding, 1);
        ItemDataUtils.setDouble(cellStack, "stored", 16_000);
        TileEntityInductionCell cell = new TileEntityInductionCell();
        parts.restorePlacementData(cellStack, null, null, BlockPos.ORIGIN, cell);
        check("Cell placement restores Holding before charge", cell.getEnergy() == 16_000 && cell.getMaxEnergy() == 20_000);

        ItemStack providerStack = new ItemStack(parts, 1, 4);
        providerStack.addEnchantment(holding, 1);
        TileEntityInductionProvider provider = new TileEntityInductionProvider();
        parts.restorePlacementData(providerStack, null, null, BlockPos.ORIGIN, provider);
        SynchronizedMatrixData matrix = new SynchronizedMatrixData(new TileEntityInductionCasing());
        matrix.addCell(new Coord4D(BlockPos.ORIGIN, 0), cell);
        matrix.addProvider(new Coord4D(BlockPos.ORIGIN.up(), 0), provider);
        check("Matrix totals use the shared cell capacity and provider rate", matrix.getMaxEnergy() == 20_000 && matrix.getTransferCap() == 10_000);
    }

    @SuppressWarnings("unchecked")
    static void registerLegacyEnergy() throws ReflectiveOperationException {
        // devtest runs without FML's mod discovery and event class transformer.
        Field bus = EventBus.class.getDeclaredField("busID");
        bus.setAccessible(true);
        AttachCapabilitiesEvent<ItemStack> event = new AttachCapabilitiesEvent<>(ItemStack.class, ItemStack.EMPTY);
        event.getListenerList().register(bus.getInt(MinecraftForge.EVENT_BUS), EventPriority.LOWEST, fired -> {
            if (fired instanceof AttachCapabilitiesEvent && ((AttachCapabilitiesEvent<?>) fired).getGenericType() == ItemStack.class)
                EnergyStorage.attachLegacyEnergy((AttachCapabilitiesEvent<ItemStack>) fired);
        });
    }

    static void checkExtras(EnchantmentHolding holding) throws Exception {
        BlockExtraInductionCell block = new BlockExtraInductionCell(ICTier.ABSOLUTE);
        block.setRegistryName("mekanismtweaks", "dev_cell");
        ForgeRegistries.BLOCKS.register(block);
        ItemBlockExtraMachine item = new ItemBlockExtraMachine(block);
        item.setRegistryName(block.getRegistryName());
        ForgeRegistries.ITEMS.register(item);
        ItemStack stack = new ItemStack(item);
        check("Extra Cell and Provider tier values receive 1.25", item.getEnergyCapacity(stack) == 40_960_000_000_000D
                && IPTier.ABSOLUTE.getOutput() == 1_310_720_000L);
        check("Extras' infinite cell capacity stays within its long", ICTier.INFINITE.getMaxEnergy() == Long.MAX_VALUE);
        check("Extra Cell accepts Holding", holding.canApply(stack));
        stack.addEnchantment(holding, 1);
        double charge = 100_000_000_000_000D;
        ItemDataUtils.setDouble(stack, "energyStored", charge);
        TestWorld world = (TestWorld) unsafe.allocateInstance(TestWorld.class);
        world.tiles = new HashMap<>();
        TileEntityExtraInductionCell cell = new TileEntityExtraInductionCell();
        world.tiles.put(BlockPos.ORIGIN, cell);
        item.restorePlacementData(stack, null, world, BlockPos.ORIGIN, cell);
        check("Extra Cell retains Holding and charge on placement", cell.getEnergy() == charge && cell.getMaxEnergy() == item.getEnergyCapacity(stack));
        ItemStack drop = ExtraUtils.getDropItem(block, block.getDefaultState(), world, BlockPos.ORIGIN);
        check("Extra Cell drop retains Holding and charge", EnchantmentHelper.getEnchantmentLevel(holding, drop) == 1
                && StorageUtils.getStoredEnergyForDisplay(drop) == charge);

        TileEntityExtraInductionProvider provider = new TileEntityExtraInductionProvider();
        MekanismPlacementData.restoreCommon(stack, null, provider);
        check("Extra Provider uses the shared Holding level", provider.getTransferCapacity() == 4 * IPTier.ABSOLUTE.getOutput());
        TileEntityExtraEnergyCube cube = new TileEntityExtraEnergyCube();
        MekanismPlacementData.restoreCommon(stack, null, cube);
        check("Extra Cube uses the same Holding capacity and rate in its container",
                cube.getEnergyContainer().getMaxEnergy() == 4 * ECTier.ABSOLUTE.getMaxEnergy()
                        && cube.getEnergyContainer().getEnergyPerTick() == 4 * ECTier.ABSOLUTE.getOutput());
    }

    static class LegacyItem extends Item implements IEnergizedItem {

        @Override
        public double getEnergy(ItemStack stack) {
            return ItemDataUtils.getDouble(stack, "stored");
        }

        @Override
        public void setEnergy(ItemStack stack, double amount) {
            ItemDataUtils.setDouble(stack, "stored", amount);
        }

        @Override
        public double getMaxEnergy(ItemStack stack) {
            return 1e12;
        }

        @Override
        public double getMaxTransfer(ItemStack stack) {
            return getMaxEnergy(stack);
        }

        @Override
        public boolean canReceive(ItemStack stack) {
            return true;
        }

        @Override
        public boolean canSend(ItemStack stack) {
            return true;
        }

    }

}
