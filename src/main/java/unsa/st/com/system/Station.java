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
    boolean serverOS;
    final ServerCompiler compiler;
    private boolean updating;
    public Station(BlockPos pos, BlockState state) {
        super(ENTITY.get(), pos, state);
        kind = state.is(COMPILER.get()) ? COMPILE : state.is(FLASHER.get()) ? FLASH : SERVER;
        storage = new SimpleContainer(size(kind));
        compiler = kind == COMPILE ? new ServerCompiler() : null;
        if (compiler != null) {
            compiler.build.addListener(c -> setChanged());
            compiler.convert.addListener(c -> setChanged());
        }
        storage.addListener(ignored -> changed());
    }
    static int size(int kind) { return switch (kind) { case COMPILE -> 61; case FLASH -> 3; case SERVER_COMPILE -> 12; case CONVERT -> 5; default -> 12; }; }
    void claim(Player p) { if (owner == null) { owner = p.getUUID(); setChanged(); } }
    boolean allowed(Player p) { return kind != SERVER || p.getUUID().equals(owner) || p.hasPermissions(2); }
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return allowed(player) ? new StationMenu(id, inv, this, view()) : null;
    }
    int view() { return compiler == null ? kind : compiler.mode; }
    void open(Player p) { p.openMenu(this, buf -> buf.writeByte(view())); }
    SimpleContainer tray(int view) { return switch (view) {
        case SERVER_COMPILE -> compiler.build; case CONVERT -> compiler.convert; default -> storage;
    }; }
    static boolean accepts(int kind, int index, ItemStack s) {
        if (s.isEmpty()) return false;
        return switch (kind) {
            case COMPILE -> index < 60 && s.is(PARTS.get(index).get());
            case FLASH -> index == 0 ? s.is(IMAGE.get()) || s.is(SERVER_IMAGE.get()) : index == 1 &&
                    (s.is(ModItems.TERMINAL_PANEL.get()) && !flashed(s) || s.is(RACK.get().asItem()) && !serverInstalled(s));
            case SERVER -> index >= 0 && index < 12 && (index < 4 ? s.is(GPU.get()) : index < 8
                    ? ModItems.RAM_MODULES.values().stream().anyMatch(i -> s.is(i.get()))
                    : ModItems.SSD_MODULES.values().stream().anyMatch(i -> s.is(i.get())));
            default -> false;
        };
    }
    private boolean ready() {
        int out = storage.getContainerSize() - 1;
        if (kind == SERVER || !storage.getItem(out).isEmpty()) return false;
        if (kind == FLASH && !matchingImage(storage.getItem(0), storage.getItem(1))) return false;
        for (int i = 0; i < out; i++) {
            ItemStack s = storage.getItem(i);
            if (s.getCount() != 1 || !accepts(kind, i, s)) return false;
        }
        return true;
    }
    private static boolean matchingImage(ItemStack image, ItemStack target) {
        return image.is(IMAGE.get()) && target.is(ModItems.TERMINAL_PANEL.get()) || image.is(SERVER_IMAGE.get()) && target.is(RACK.get().asItem());
    }
    boolean mayFlash(int slot, ItemStack stack) {
        if (!accepts(FLASH, slot, stack)) return false;
        var other = storage.getItem(1-slot);
        return other.isEmpty() || (slot == 0 ? matchingImage(stack,other) : matchingImage(other,stack));
    }
    void changed() {
        if (updating || !(level instanceof ServerLevel server)) return;
        if (kind == SERVER) {
            ServerJobs.get(server).refresh(this);
        } else if (!ready()) {
            due = 0; duration = 0;
        } else if (due == 0) {
            if (compiler != null && compiler.mode != COMPILE) { setChanged(); return; }
            duration = kind == COMPILE ? 21600 : (storage.getItem(0).is(SERVER_IMAGE.get()) ? 900 : 600) + server.random.nextInt(301);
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
                    TerminalPanelItem.setCustomInt(panel, panel.is(RACK.get().asItem()) ? "ServerOS" : "STSystem", 1);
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
    int ssd() {
        int gb = 0;
        for (int i=8; i<12; i++) gb += Math.max(0, HardwareSpec.ssdGbOfItem(storage.getItem(i)));
        return gb;
    }
    int ram() {
        int gb = 0;
        for (int i = 4; i < 8; i++) gb += Math.max(0, HardwareSpec.ramMbOfItem(storage.getItem(i))) / 1024;
        return gb;
    }
    static void tick(Level level, BlockPos pos, BlockState state, Station st) {
        if (st.kind != SERVER) {
            long now = System.currentTimeMillis();
            st.finish(now);
            if (st.compiler != null && st.compiler.step(now)) st.setChanged();
            return;
        }
        if (level.getGameTime() % 10 != 0) return;
        var runtime = ServerJobs.get((ServerLevel)level).refresh(st);
        int next = runtime == null || !runtime.powered() ? 0 : runtime.signal;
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
        if (compiler != null) tag.put("ServerCompiler", compiler.save(regs));
        if (kind == SERVER) tag.putInt("ServerOS", serverOS ? 1 : 0);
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
            if (compiler != null) compiler.load(tag.getCompound("ServerCompiler"), regs);
            if (kind == SERVER) serverOS = !tag.contains("ServerOS") || tag.getInt("ServerOS") == 1;
            for (int i = 0; i < storage.getContainerSize(); i++)
                storage.setItem(i, ItemStack.parseOptional(regs, tag.getCompound("Slot" + i)));
            if (!ready()) { due = 0; duration = 0; }
        } finally { updating = false; }
    }
}
