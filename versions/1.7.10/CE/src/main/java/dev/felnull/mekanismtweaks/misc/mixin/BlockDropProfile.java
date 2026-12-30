package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest.Part;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;

@Mixin(Block.class)
class BlockDropProfile {

    @WrapOperation(method = "dropBlockAsItemWithChance", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;getDrops(Lnet/minecraft/world/World;IIIII)Ljava/util/ArrayList;", remap = false))
    private ArrayList<ItemStack> recordDrops(Block block, World world, int x, int y, int z, int metadata, int fortune, Operation<ArrayList<ItemStack>> original) {
        long started = Harvest.startPart();
        try {
            return original.call(block, world, x, y, z, metadata, fortune);
        } finally {
            Harvest.finishPart(Part.DROP_ITEMS, started);
        }
    }

    @WrapOperation(method = "harvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;createStackedBlock(I)Lnet/minecraft/item/ItemStack;"))
    private ItemStack recordSilkDrop(Block block, int meta, Operation<ItemStack> original) {
        long started = Harvest.startPart();
        try {
            return original.call(block, meta);
        } finally {
            Harvest.finishPart(Part.DROP_ITEMS, started);
        }
    }

    @WrapOperation(method = "dropBlockAsItem(Lnet/minecraft/world/World;IIILnet/minecraft/item/ItemStack;)V", at = @At(value = "NEW", target = "(Lnet/minecraft/world/World;DDDLnet/minecraft/item/ItemStack;)Lnet/minecraft/entity/item/EntityItem;"))
    private EntityItem recordDropEntity(World worldIn, double x, double y, double z, ItemStack stack, Operation<EntityItem> original) {
        long started = Harvest.startPart();
        try {
            return original.call(worldIn, x, y, z, stack);
        } finally {
            Harvest.finishPart(Part.DROP_ENTITY, started);
        }
    }

    @WrapOperation(method = "dropBlockAsItem(Lnet/minecraft/world/World;IIILnet/minecraft/item/ItemStack;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntityInWorld(Lnet/minecraft/entity/Entity;)Z"))
    private boolean recordSpawn(World world, Entity entityIn, Operation<Boolean> original) {
        long started = Harvest.startPart();
        try {
            return original.call(world, entityIn);
        } finally {
            Harvest.finishPart(Part.DROP_SPAWN, started);
        }
    }

}

@Mixin(value = ForgeEventFactory.class, remap = false)
class HarvestDropEventProfile {

    @WrapMethod(method = "fireBlockHarvesting")
    private static float recordHarvestEvent(ArrayList<ItemStack> drops, World world, Block block, int x, int y, int z, int meta, int fortune,
                                            float dropChance, boolean silkTouch, EntityPlayer player, Operation<Float> original) {
        long started = Harvest.startPart();
        try {
            return original.call(drops, world, block, x, y, z, meta, fortune, dropChance, silkTouch, player);
        } finally {
            Harvest.finishPart(Part.DROP_EVENT, started);
        }
    }

}
