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
        contents = st == null ? new SimpleContainer(Station.size(kind)) : st.storage;
        inputs = contents.getContainerSize() - (kind == SERVER ? 0 : 1);
        clock = st == null ? new SimpleContainerData(2) : new ContainerData() {
            public int getCount() { return 2; }
            public int get(int i) { return i == 0 ? st.remaining(System.currentTimeMillis()) : st.duration; }
            public void set(int i, int value) {}
        };
        addDataSlots(clock);
        for (int i = 0; i < contents.getContainerSize(); i++) {
            int n = i;
            int x = switch (kind) { case COMPILE -> n < 60 ? 10 + 18 * (n%10) : 207; case FLASH -> 44 + n*67; default -> 43 + (n%4)*18 + (n/4)*112; };
            int y = kind == COMPILE ? (n < 60 ? 21 + n/10*18 : 63) : kind == FLASH ? 50 : 21;
            addSlot(new Slot(contents, i, x, y) {
                @Override public boolean mayPlace(ItemStack s) { return !busy() && Station.accepts(kind,n,s); }
                @Override public boolean mayPickup(Player p) { return !busy(); }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        for (int i = 0; i < 36; i++) addSlot(new Slot(player, i < 27 ? i+9 : i-27, 40 + 18*(i%9), i < 27 ? 139 + i/9*18 : 197));
    }
    public int seconds() { return clock.get(0); }
    public int duration() { return clock.get(1); }
    private boolean busy() { return station != null ? station.busy() : duration() > 0; }
    @Override public boolean stillValid(Player p) {
        return station == null || (station.getLevel() == p.level() && !station.isRemoved() && station.allowed(p)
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