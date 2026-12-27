package unsa.st.com.system;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import static unsa.st.com.system.STSystem.*;

public final class StationMenu extends AbstractContainerMenu {
    final Station station;
    public final int kind, inputs;
    private final Container contents;
    private final ContainerData clock;
    public StationMenu(int id, Inventory player, RegistryFriendlyByteBuf buf) { this(id, player, null, buf.readUnsignedByte()); }
    StationMenu(int id, Inventory player, Station st, int mode) {
        super(MENU.get(), id);
        station = st; kind = mode;
        contents = st == null ? new SimpleContainer(Station.size(kind)) : st.tray(kind);
        inputs = contents.getContainerSize() - (kind == SERVER ? 0 : 1);
        clock = st == null ? new SimpleContainerData(5) : new ContainerData() {
            public int getCount() { return 5; }
            public int get(int i) {
                if (i == 2) return kind == SERVER_COMPILE ? st.compiler.collected() : kind == CONVERT ? st.compiler.partsLeft() : 0;
                boolean remaining = i == 0 || i == 3;
                int value = extended() ? (remaining ? st.compiler.remaining(System.currentTimeMillis()) : st.compiler.duration)
                        : (remaining ? st.remaining(System.currentTimeMillis()) : st.duration);
                return i >= 3 ? value >>> 15 : value & 0x7fff;
            }
            public void set(int i, int value) {}
        };
        addDataSlots(clock);
        for (int i = 0; i < contents.getContainerSize(); i++) {
            int n = i;
            int x = switch (kind) { case COMPILE -> n < 60 ? 10 + 18 * (n%10) : 207; case FLASH -> 44 + n*67; case SERVER_COMPILE -> n < 10 ? 20+n*18 : n == 10 ? 50 : 180; case CONVERT -> n < 4 ? 38+n*23 : 180; default -> 43 + (n%4)*18 + (n/4)*112; };
            int y = kind == COMPILE ? (n < 60 ? 21 + n/10*18 : 63) : kind == FLASH ? 50 : kind == SERVER_COMPILE ? (n < 10 ? 27 : 57) : kind == CONVERT ? 48 : 21;
            addSlot(new Slot(contents, i, x, y) {
                @Override public boolean mayPlace(ItemStack s) { if (busy() || n >= inputs || s.isEmpty()) return false;
                    if (extended()) return station == null ? (kind == CONVERT ? s.is(IMAGE.get()) : n < 10 ? s.is(GPU.get()) : ServerCompiler.number(s) >= 0) : station.compiler.accepts(kind,n,s);
                    return kind == FLASH && station != null ? station.mayFlash(n,s) : Station.accepts(kind,n,s); }
                @Override public boolean mayPickup(Player p) { return stillValid(p) && !busy(); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        for (int i = 0; i < 36; i++) addSlot(new Slot(player, i < 27 ? i+9 : i-27, 40 + 18*(i%9), i < 27 ? 139 + i/9*18 : 197));
    }
    public boolean extended() { return kind == SERVER_COMPILE || kind == CONVERT; }
    public int seconds() { return clock.get(0) | (clock.get(3) << 15); }
    public int stock() { return clock.get(2); }
    @Override public boolean clickMenuButton(Player p, int id) {
        if (station == null || station.compiler == null || !stillValid(p) || busy()) return false;
        if (id == 3 && extended()) {
            if (!station.compiler.start(System.currentTimeMillis())) return false;
            station.setChanged(); return true;
        }
        if (id < 0 || id > 2) return false;
        int next = id == 0 ? COMPILE : id == 1 ? SERVER_COMPILE : CONVERT;
        if (kind == next) return false;
        if (station.compiler.step(System.currentTimeMillis())) station.setChanged();
        station.compiler.mode = next;
        if (next == COMPILE) station.changed();
        station.setChanged();
        station.open(p);
        return true;
    }
    public int duration() { return clock.get(1) | (clock.get(4) << 15); }
    private boolean busy() { return station != null ? extended() ? station.compiler.busy() : station.busy() : duration() > 0; }
    @Override public boolean stillValid(Player p) {
        return station == null || (station.getLevel() == p.level() && !station.isRemoved() && station.allowed(p) && station.view() == kind
                && p.level().getBlockEntity(station.getBlockPos()) == station && p.distanceToSqr(station.getBlockPos().getCenter()) <= 64);
    }
    @Override public ItemStack quickMoveStack(Player p, int index) {
        if (!stillValid(p) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(p)) return ItemStack.EMPTY;
        var stack = slot.getItem(); var copy = stack.copy();
        int size = contents.getContainerSize();
        if (index < size) {
            if (!moveItemStackTo(stack, size, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            // Only fill a matching empty socket. A duplicate cannot merge into a full numbered slot.
            int target = -1;
            for (int i=0; i<inputs; i++) if (!slots.get(i).hasItem() && slots.get(i).mayPlace(stack)) { target = i; break; }
            if (target < 0) return ItemStack.EMPTY;
            slots.get(target).set(stack.split(1));
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(p, stack); return copy;
    }
}
