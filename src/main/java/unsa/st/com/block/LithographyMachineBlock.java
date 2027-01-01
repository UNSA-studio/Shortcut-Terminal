package unsa.st.com.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import unsa.st.com.registry.ModBlockEntities;

/**
 * 光刻机控制器：使用 8 个外壳物品装配；兼容旧存档的 3×3 外壳。
 * 加工 20s/批，消耗 1 逻辑晶圆 + 电源线圈能量，按掩膜等级掷良品率。
 */
public class LithographyMachineBlock extends BaseEntityBlock {

    public static final MapCodec<LithographyMachineBlock> CODEC = simpleCodec(LithographyMachineBlock::new);

    public LithographyMachineBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LithographyMachineBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModBlockEntities.LITHOGRAPHY_MACHINE.get(),
                (lvl, pos, st, be) -> be.serverTick(lvl, pos));
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,
            BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (stack.is(unsa.st.com.registry.ModItems.MACHINE_CASING.get())) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof LithographyMachineBlockEntity machine) {
                machine.installCasing(stack, player.isCreative());
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "st.lithography.casings", machine.casingCount()), true);
            }
            return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        useWithoutItem(state, level, pos, player, hit);
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof LithographyMachineBlockEntity machine) {
                player.openMenu(machine, pos);
            }
        }
        return InteractionResult.SUCCESS;
    }
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof LithographyMachineBlockEntity machine) {
            if (!level.isClientSide) {
                net.minecraft.world.Containers.dropContents(level, pos, machine);
                var casings = machine.takeInstalledCasings();
                if (!casings.isEmpty()) popResource(level, pos, casings);
            }
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, next, moved);
    }

}