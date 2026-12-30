package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest.Part;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(Block.class)
class BlockDropProfile {

    @WrapOperation(method = "dropBlockAsItemWithChance", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;getDrops(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Ljava/util/List;", remap = false))
    private List<ItemStack> recordDrops(Block block, IBlockAccess world, BlockPos pos, IBlockState state, int fortune, Operation<List<ItemStack>> original) {
        long started = Harvest.startPart();
        try {
            return original.call(block, world, pos, state, fortune);
        } finally {
            Harvest.finishPart(Part.DROP_ITEMS, started);
        }
    }

    @WrapOperation(method = "harvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;getSilkTouchDrop(Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack recordSilkDrop(Block block, IBlockState state, Operation<ItemStack> original) {
        long started = Harvest.startPart();
        try {
            return original.call(block, state);
        } finally {
            Harvest.finishPart(Part.DROP_ITEMS, started);
        }
    }

    @WrapOperation(method = "spawnAsEntity", at = @At(value = "NEW", target = "(Lnet/minecraft/world/World;DDDLnet/minecraft/item/ItemStack;)Lnet/minecraft/entity/item/EntityItem;"))
    private static EntityItem recordDropEntity(World worldIn, double x, double y, double z, ItemStack stack, Operation<EntityItem> original) {
        long started = Harvest.startPart();
        try {
            return original.call(worldIn, x, y, z, stack);
        } finally {
            Harvest.finishPart(Part.DROP_ENTITY, started);
        }
    }

    @WrapOperation(method = "spawnAsEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z"))
    private static boolean recordSpawn(World world, Entity entityIn, Operation<Boolean> original) {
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
    private static float recordHarvestEvent(List<ItemStack> drops, World world, BlockPos pos, IBlockState state, int fortune,
                                            float dropChance, boolean silkTouch, EntityPlayer player, Operation<Float> original) {
        long started = Harvest.startPart();
        try {
            return original.call(drops, world, pos, state, fortune, dropChance, silkTouch, player);
        } finally {
            Harvest.finishPart(Part.DROP_EVENT, started);
        }
    }

}
