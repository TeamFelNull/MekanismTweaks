package dev.felnull.mekanismtweaks.enchant;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.nuclear.common.block.BlockFissionReactorComponent;
import mekanism.nuclear.common.block.BlockSuperchargedCoil;
import mekanism.nuclear.common.content.fission.FissionReactorComponent;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;

/** Keeps the Holding of a block of Mekanism CE's Fission Reactor or Supercritical Phase Shifter that has no tile of its own. */
public class NuclearBlockTile extends TileEntity implements Holding.Tile {

    private int holding;

    public NuclearBlockTile() {
    }

    public NuclearBlockTile(Block block) {
        blockType = block;
    }

    @Override
    public int nin$getHoldingLevel() {
        return holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        holding = level;
        markDirty();
    }

    @Override
    public boolean nin$allowsHolding() {
        Block block = getBlockType();
        if (block instanceof BlockSuperchargedCoil) return MekanismTweaks.allowHoldingSuperchargedCoil;
        FissionReactorComponent component = block instanceof BlockFissionReactorComponent ? ((BlockFissionReactorComponent) block).getComponent() : null;
        return component == FissionReactorComponent.FUEL_ASSEMBLY || component == FissionReactorComponent.CONTROL_ROD ? MekanismTweaks.allowHoldingFissionFuel : MekanismTweaks.allowHoldingMultiblockHousing;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        holding = compound.getInteger(NBT_KEY);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        compound.setInteger(NBT_KEY, holding);
        return super.writeToNBT(compound);
    }

    /** For the item picked from it. */
    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        readFromNBT(pkt.getNbtCompound());
    }

}
