package unsa.st.com.system;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;

public final class StationBlock extends BaseEntityBlock {
    public static final MapCodec<StationBlock> CODEC = simpleCodec(StationBlock::new);
    public StationBlock(Properties p) { super(p); }
    @Override protected MapCodec<StationBlock> codec() { return CODEC; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Station(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, STSystem.ENTITY.get(), Station::tick);
    }
    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity entity, ItemStack item) {
        super.setPlacedBy(l, p, s, entity, item);
        if (!l.isClientSide && l.getBlockEntity(p) instanceof Station station) {
            if (entity instanceof Player player) station.claim(player);
            if (station.kind == STSystem.SERVER) { station.serverOS = STSystem.serverInstalled(item); station.setChanged(); ServerJobs.get((ServerLevel)l).refresh(station); }
        }
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        useWithoutItem(s, level, p, player, hit);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos p, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(p) instanceof Station station) {
            station.claim(player);
            if (station.allowed(player)) station.open(player);
            else player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stsystem.private"), true);
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected boolean isSignalSource(BlockState s) { return s.is(STSystem.RACK.get()); }
    @Override protected int getSignal(BlockState s, BlockGetter level, BlockPos pos, Direction dir) {
        return level.getBlockEntity(pos) instanceof Station station ? station.signal : 0;
    }
    @Override protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!s.is(next.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof Station st) {
            st.finish(System.currentTimeMillis());
            if (st.kind == STSystem.SERVER) ServerJobs.get(server).remove(st);
            Containers.dropContents(level, pos, st.storage);
            if (st.compiler != null) { st.compiler.step(System.currentTimeMillis()); st.compiler.drop(server,st); }
            level.updateNeighborsAt(pos, this);
        }
        super.onRemove(s, level, pos, next, moved);
    }
}