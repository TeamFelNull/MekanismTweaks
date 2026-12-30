// devtest: with Mixins

import cofh.core.init.CoreEnchantments;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorCasing;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.IExtendedGasTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.MekanismFluids;
import mekanism.common.security.ISecurityItem;
import mekanism.common.tier.BaseTier;
import mekanism.common.multiblock.IMultiblock;
import mekanism.common.multiblock.IStructuralMultiblock;
import mekanism.common.multiblock.TileEntityInternalMultiblock;
import mekanism.common.tile.TileEntitySuperchargedCoil;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;

import java.util.Locale;
import java.util.TreeSet;
import java.util.UUID;

/** Every storage block that keeps Holding, found among all blocks: placed, filled, saved, broken and placed again, it has its level and all that was in it. */
public class HoldingBlocksCheck extends Gear {

    private static final int LEVEL = 2;
    private static PlacingWorld world;
    private static Wearer player;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        world = placingWorld();
        player = (Wearer) unsafe.allocateInstance(Wearer.class);
        player.world = world;
        player.setUniqueId(new UUID(0, 1));
        registerBlocks();

        TreeSet<String> found = new TreeSet<>();
        for (Block block : ForgeRegistries.BLOCKS)
            for (IBlockState state : block.getBlockState().getValidStates()) {
                if (!block.hasTileEntity(state)) continue;
                world.setBlockState(BlockPos.ORIGIN, state, 3);
                TileEntity tile = world.getTileEntity(BlockPos.ORIGIN);
                if (!(tile instanceof Holding.Tile) || !found.add(tile.getClass().getSimpleName())) continue;
                if (TileEntity.getKey(tile.getClass()) == null) TileEntity.register("devtest:" + tile.getClass().getSimpleName().toLowerCase(Locale.ROOT), tile.getClass());
                try {
                    check(tile.getClass().getSimpleName(), state);
                } catch (Throwable e) {
                    check(tile.getClass().getSimpleName() + ": " + e, false);
                    e.printStackTrace();
                }
            }
        check(found.size() + " kinds: " + found, !found.isEmpty());

        TreeSet<String> wildcards = new TreeSet<>();
        for (Block block : ForgeRegistries.BLOCKS) {
            if (!(block instanceof Holding.TileBlock) || !new ItemStack(block).getHasSubtypes()) continue; // An item of one kind takes any damage as it.
            try {
                if (Holding.isPlacedTile(new ItemStack(block, 1, OreDictionary.WILDCARD_VALUE))) wildcards.add(block + " takes Holding");
            } catch (RuntimeException e) {
                wildcards.add(block + ": " + e.getClass().getSimpleName());
            }
        }
        check("the ore dictionary's wildcard is no kind of a block " + wildcards, wildcards.isEmpty());
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void check(String name, IBlockState state) throws Exception {
        TileEntity tile = world.getTileEntity(BlockPos.ORIGIN);
        fill(tile);
        String plain = contents(tile), plainLoaded = contents(load(tile, state)), plainAgain = contents(place(state, new ItemStack(drop(state).serializeNBT())));
        world.setBlockState(BlockPos.ORIGIN, state, 3);
        ItemStack stack = drop(state);
        stack.addEnchantment(CoreEnchantments.holding, LEVEL);
        check(name + " takes Holding", CoreEnchantments.holding.canApply(stack));
        tile = place(state, stack);
        fill(tile);
        String full = contents(tile);
        check("  placed, it is Holding " + ((Holding.Tile) tile).nin$getHoldingLevel() + " and holds " + full + ", not " + plain, ((Holding.Tile) tile).nin$getHoldingLevel() == LEVEL && (isPartOfMultiblock(tile) || full.isEmpty() || !full.equals(plain)));

        String loaded = contents(load(tile, state));
        check("  loaded, " + loaded + (plainLoaded.equals(plain) ? "" : ", as its mod's own has " + plainLoaded), loaded.equals(plainLoaded.equals(plain) ? full : plainLoaded));

        for (BaseTier tier : BaseTier.values()) {
            tile = world.getTileEntity(BlockPos.ORIGIN);
            if (tier == BaseTier.CREATIVE || !UpgradeUtils.isUpgradeable(tile) || !UpgradeUtils.canInstallUpgrade(tile, tier)) continue;
            IUpgradeData data = UpgradeUtils.getUpgradeData(tile, tier); // As ItemTierInstaller does.
            IBlockState result = UpgradeUtils.getUpgradeResult(tile, tier);
            boolean upgraded = data != null && (result == null ? UpgradeUtils.parseUpgradeData(tile, data) : UpgradeUtils.replaceTileForUpgrade(tile, result, data));
            tile = world.getTileEntity(BlockPos.ORIGIN);
            check("  upgraded to " + tier + ", Holding " + ((Holding.Tile) tile).nin$getHoldingLevel() + " and " + contents(tile), upgraded && ((Holding.Tile) tile).nin$getHoldingLevel() == LEVEL && contents(tile).equals(full));
        }

        state = world.getBlockState(BlockPos.ORIGIN);
        ItemStack dropped = drop(state);
        check("  broken, it leaves Holding " + EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, dropped), EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, dropped) == LEVEL);
        String again = contents(place(state, new ItemStack(dropped.serializeNBT())));
        check("  placed again, " + again + (plainAgain.equals(plain) ? "" : ", as its mod's own has " + plainAgain), again.equals(plainAgain.equals(plain) ? full : plainAgain));
    }

    /** Which holds more, or does, once the multiblock forms. */
    private static boolean isPartOfMultiblock(TileEntity tile) {
        return tile instanceof IMultiblock || tile instanceof IStructuralMultiblock || tile instanceof TileEntityInternalMultiblock || tile instanceof TileEntityThermalEvaporationBlock
                || tile instanceof TileEntityReactorBlock || tile instanceof TileEntityExtraReactorCasing || tile instanceof TileEntitySuperchargedCoil;
    }

    private static TileEntity load(TileEntity tile, IBlockState state) {
        TileEntity loaded = state.getBlock().createTileEntity(world, state);
        loaded.setWorld(world);
        loaded.readFromNBT(tile.writeToNBT(new NBTTagCompound()));
        return loaded;
    }

    private static TileEntity place(IBlockState state, ItemStack stack) {
        world.setBlockToAir(BlockPos.ORIGIN);
        if (stack.getItem() instanceof ISecurityItem) ((ISecurityItem) stack.getItem()).setOwnerUUID(stack, player.getUniqueID()); // As holding it does.
        ((ItemBlock) stack.getItem()).placeBlockAt(stack, player, world, BlockPos.ORIGIN, EnumFacing.UP, 0.5F, 1, 0.5F, state);
        return world.getTileEntity(BlockPos.ORIGIN);
    }

    private static ItemStack drop(IBlockState state) {
        NonNullList<ItemStack> drops = NonNullList.create();
        state.getBlock().getDrops(drops, world, BlockPos.ORIGIN, state, 0);
        return drops.get(0);
    }

    private static void fill(TileEntity tile) {
        if (tile instanceof IStrictEnergyStorage) ((IStrictEnergyStorage) tile).setEnergy(((IStrictEnergyStorage) tile).getMaxEnergy());
        if (!(tile instanceof TileEntityContainerBlock)) return;
        TileEntityContainerBlock block = (TileEntityContainerBlock) tile;
        for (IExtendedGasTank tank : block.getGasTanks(null)) 
            for (Gas gas : new Gas[]{MekanismFluids.Hydrogen, MekanismFluids.NuclearWaste})
                if (tank.isValid(new GasStack(gas, 1))) tank.setStack(new GasStack(gas, tank.getMaxGas()));

        for (IExtendedFluidTank tank : block.getFluidTanks(null)) tank.setStack(new FluidStack(FluidRegistry.WATER, tank.getCapacity()));
        ItemStack diamonds = new ItemStack(Items.DIAMOND);
        for (IInventorySlot slot : block.getInventorySlots(null)) if (slot.isItemValid(diamonds)) slot.setStack(new ItemStack(Items.DIAMOND, slot.getLimit(diamonds)));
    }

    private static String contents(TileEntity tile) {
        StringBuilder contents = new StringBuilder();
        if (tile instanceof IStrictEnergyStorage) contents.append(((IStrictEnergyStorage) tile).getEnergy()).append(" J ");
        if (!(tile instanceof TileEntityContainerBlock)) return contents.toString();
        TileEntityContainerBlock block = (TileEntityContainerBlock) tile;
        for (IExtendedGasTank tank : block.getGasTanks(null)) contents.append(tank.getStored()).append(" gas ");
        for (IExtendedFluidTank tank : block.getFluidTanks(null)) contents.append(tank.getFluidAmount()).append(" fluid ");
        long items = 0;
        for (IInventorySlot slot : block.getInventorySlots(null)) items += slot.getStack().getCount();
        return contents.append(items).append(" items").toString();
    }

}
