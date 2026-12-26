package unsa.st.com.system;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import unsa.st.com.compute.HardwareSpec;
import unsa.st.com.item.TerminalPanelItem;
import unsa.st.com.registry.ModItems;
import static unsa.st.com.system.STSystem.*;

public final class Station extends BlockEntity implements MenuProvider {
    public final int kind;
    public final SimpleContainer storage;
    UUID owner, identity = UUID.randomUUID();
    int signal, duration;
    private long due;
    private boolean updating;
    public Station(BlockPos pos, BlockState state) {
        super(ENTITY.get(), pos, state);
        kind = state.is(COMPILER.get()) ? COMPILE : state.is(FLASHER.get()) ? FLASH : SERVER;
        storage = new SimpleContainer(size(kind));
        storage.addListener(ignored -> changed());
    }
    static int size(int kind) { return kind == COMPILE ? 61 : kind == FLASH ? 3 : 8; }
    void claim(Player p) { if (owner == null) { owner = p.getUUID(); setChanged(); } }
    boolean allowed(Player p) { return kind != SERVER || p.getUUID().equals(owner) || p.hasPermissions(2); }
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return allowed(player) ? new StationMenu(id, inv, this, kind) : null;
    }
    static boolean accepts(int kind, int index, ItemStack s) {
        if (s.isEmpty()) return false;
        return switch (kind) {
            case COMPILE -> index < 60 && s.is(PARTS.get(index).get());
            case FLASH -> index == 0 ? s.is(IMAGE.get()) : index == 1 && s.is(ModItems.TERMINAL_PANEL.get()) && !flashed(s);
            default -> index < 4 ? s.is(GPU.get()) : ModItems.RAM_MODULES.values().stream().anyMatch(r -> s.is(r.get()));
        };
    }
    private boolean ready() {
        int out = storage.getContainerSize() - 1;
        if (kind == SERVER || !storage.getItem(out).isEmpty()) return false;
        for (int i = 0; i < out; i++) {
            ItemStack s = storage.getItem(i);
            if (s.getCount() != 1 || !accepts(kind, i, s)) return false;
        }
        return true;
    }
    private void changed() {
        if (updating || !(level instanceof ServerLevel server)) return;
        if (kind == SERVER) {
            ServerJobs.get(server).refresh(this);
        } else if (!ready()) {
            due = 0; duration = 0;
        } else if (due == 0) {
            duration = kind == COMPILE ? 21600 : 600 + server.random.nextInt(301);
            due = System.currentTimeMillis() + duration * 1000L;
        }
        setChanged();
    }
    public int remaining(long now) { return (int)Math.clamp((due - now + 999L) / 1000L, 0L, (long)duration); }
    public boolean busy() { return due != 0; }
    public void finish(long now) {
        if (!busy() || now < due || !(level instanceof ServerLevel)) return;
        updating = true;
        try {
            if (ready()) {
                if (kind == COMPILE) {
                    for (int i = 0; i < 60; i++) storage.removeItemNoUpdate(i);
                    storage.setItem(60, new ItemStack(IMAGE.get()));
                } else {
                    ItemStack panel = storage.removeItemNoUpdate(1);
                    TerminalPanelItem.setCustomInt(panel, "STSystem", 1);
                    storage.setItem(2, panel);
                }
            }
            due = 0; duration = 0; setChanged();
        } finally { updating = false; }
    }
    int gpu() {
        int count = 0;
        for (int i = 0; i < 4; i++) if (storage.getItem(i).is(GPU.get())) count++;
        return count;
    }
    int ram() {
        int gb = 0;
        for (int i = 4; i < 8; i++) gb += Math.max(0, HardwareSpec.ramMbOfItem(storage.getItem(i))) / 1024;
        return gb;
    }
    static void tick(Level level, BlockPos pos, BlockState state, Station st) {
        if (st.kind != SERVER) { st.finish(System.currentTimeMillis()); return; }
        if (level.getGameTime() % 10 != 0) return;
        var runtime = ServerJobs.get((ServerLevel)level).refresh(st);
        int next = runtime == null ? 0 : runtime.signal;
        if (next != st.signal) {
            st.signal = next;
            level.updateNeighborsAt(pos, state.getBlock());
        }
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.saveAdditional(tag, regs);
        tag.putUUID("Machine", identity);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putLong("Due", due); tag.putInt("Duration", duration);
        for (int i = 0; i < storage.getContainerSize(); i++) {
            var stack = storage.getItem(i);
            if (!stack.isEmpty()) tag.put("Slot" + i, stack.save(regs));
        }
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.loadAdditional(tag, regs);
        updating = true;
        try {
            if (tag.hasUUID("Machine")) identity = tag.getUUID("Machine");
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            due = tag.getLong("Due"); duration = tag.getInt("Duration");
            for (int i = 0; i < storage.getContainerSize(); i++)
                storage.setItem(i, ItemStack.parseOptional(regs, tag.getCompound("Slot" + i)));
            if (!ready()) { due = 0; duration = 0; }
        } finally { updating = false; }
    }
}