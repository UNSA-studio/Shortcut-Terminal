package unsa.st.com.system;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** One persistent scheduler per dimension. No chunk tickets, client sessions or retained Player objects. */
public final class ServerJobs extends SavedData {
    private record Entry(UUID machine, RackVM vm) {}
    private final LinkedHashMap<Long,Entry> entries = new LinkedHashMap<>();
    public static ServerJobs get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(ServerJobs::new, ServerJobs::load), "shortcutterminal_servers");
    }
    public RackVM refresh(Station st) { return find(st, false); }
    public RackVM find(Station st, boolean create) {
        long key = st.getBlockPos().asLong();
        Entry e = entries.get(key);
        if (e != null && !e.machine.equals(st.identity)) { entries.remove(key); e = null; setDirty(); }
        if (e == null && create) {
            e = new Entry(st.identity, new RackVM()); entries.put(key, e); setDirty();
        }
        if (e == null) return null;
        RackVM vm = e.vm;
        int g = st.gpu(), r = st.ram();
        if (g != vm.gpu || r != vm.ram) { vm.gpu = g; vm.ram = r; setDirty(); }
        return vm;
    }
    public void remove(Station st) {
        long key = st.getBlockPos().asLong();
        Entry entry = entries.get(key);
        if (entry != null && entry.machine.equals(st.identity)) { entries.remove(key); setDirty(); }
    }
    public static void tick(LevelTickEvent.Post e) {
        if (e.getLevel() instanceof ServerLevel level && level.getGameTime() % 5 == 0) get(level).pulse(level);
    }
    private void pulse(ServerLevel level) {
        int budget = Math.min(64, entries.size());
        for (int i = 0; i < budget; i++) {
            var element = entries.pollFirstEntry();
            BlockPos pos = BlockPos.of(element.getKey());
            var e = element.getValue();
            if (level.hasChunkAt(pos) && (!(level.getBlockEntity(pos) instanceof Station st) || !st.identity.equals(e.machine))) {
                setDirty(); continue;
            }
            e.vm.step(level.getGameTime());
            entries.put(element.getKey(), e); setDirty();
        }
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var machines = new ListTag();
        entries.forEach((pos, entry) -> {
            var item = new CompoundTag(); RackVM vm = entry.vm;
            item.putLong("Pos", pos); item.putUUID("Id", entry.machine);
            item.putInt("Cursor", vm.cursor());
            item.putInt("GPU", vm.gpu); item.putInt("RAM", vm.ram); item.putInt("Signal", vm.signal);
            for (int i = 0; i < RackVM.SLOTS; i++) {
                RackVM.Job j = vm.jobs[i]; if (j == null) continue;
                var t = new CompoundTag();
                t.putString("Program", j.source); t.putBoolean("Paused", j.paused); t.putLong("Next", j.next);
                t.putInt("PC", j.pc); t.putLong("Value", j.value); t.putLong("Cycles", j.cycles);
                t.putInt("Errors", j.errors); t.putString("Log", j.last); t.putLongArray("Cache", j.memory.clone());
                item.put("Job" + i, t);
            }
            machines.add(item);
        });
        tag.put("Servers", machines); return tag;
    }
    public static ServerJobs load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new ServerJobs();
        for (Tag element : tag.getList("Servers", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag)element;
            if (!item.hasUUID("Id")) continue;
            RackVM vm = new RackVM();
            vm.gpu = Math.clamp(item.getInt("GPU"), 0, 4); vm.ram = Math.clamp(item.getInt("RAM"), 0, 1024);
            vm.signal = Math.clamp(item.getInt("Signal"), 0, 15);
            vm.restoreCursor(item.getInt("Cursor"));
            for (int i = 0; i < RackVM.SLOTS; i++) {
                if (!item.contains("Job" + i)) continue;
                var t = item.getCompound("Job" + i);
                try {
                    vm.submit(i, t.getString("Program"), t.getLong("Next"));
                    var j = vm.jobs[i]; j.paused = t.getBoolean("Paused");
                    j.value = t.getLong("Value"); j.cycles = Math.max(0, t.getLong("Cycles")); j.errors = Math.clamp(t.getInt("Errors"),0,20);
                    j.last = t.getString("Log"); j.memory = t.getLongArray("Cache");
                    if (j.memory.length > 2120) j.memory = Arrays.copyOf(j.memory,2120);
                    if (j.last.length() > 256) j.last = j.last.substring(0,256);
                    j.restoreCheckpoint(t.getInt("PC"));
                } catch (IllegalArgumentException invalid) {
                    unsa.st.com.ShortcutTerminal.LOGGER.warn("Invalid ST job {} at {}", i, item.getLong("Pos"));
                }
            }
            data.entries.put(item.getLong("Pos"), new Entry(item.getUUID("Id"), vm));
        }
        return data;
    }
}