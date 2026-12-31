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
    final RackGrid grid = new RackGrid();
    private boolean hasJobs(BlockPos pos) {
        var entry=entries.get(pos.asLong());
        return entry!=null && (entry.vm.count()!=0 || entry.vm.cooler || entry.vm.tripped || entry.vm.heat!=0);
    }
    private void detach(RackGrid.Node old, long now) {
        var bank=entries.remove(old.root.asLong());
        var successor=grid.remove(old,now);
        if (bank!=null && successor!=null) {
            grid.pool(successor).apply(bank.vm);
            entries.put(successor.pos.asLong(),new Entry(successor.id,bank.vm));
        }
        setDirty();
    }
    RackGrid.Node observe(Station st,long now) {
        BlockPos pos=st.getBlockPos();
        var n=grid.at(pos);
        if (n!=null && (!n.id.equals(st.identity) || !Objects.equals(n.owner,st.owner))) {
            detach(n,now); n=null;
        }
        if (n==null) {
            var legacy=entries.get(pos.asLong());
            if (legacy!=null && !legacy.machine.equals(st.identity)) entries.remove(pos.asLong());
            n=new RackGrid.Node(pos,st.identity,st.owner,st.serverOS);
            grid.add(n,now,this::hasJobs);
            setDirty();
        }
        int gpu=st.gpu(), ram=st.ram(), ssd=st.ssd();
        if (n.gpu!=gpu || n.ram!=ram || n.ssd!=ssd) {
            n.gpu=gpu; n.ram=ram; n.ssd=ssd; setDirty();
        }
        if (grid.settle(n.root,now)) setDirty();
        if (n.installed && !st.serverOS) { st.serverOS=true; st.setChanged(); }
        var bank=entries.get(n.root.asLong());
        if (bank!=null) grid.pool(n).apply(bank.vm);
        return n;
    }
    public RackVM refresh(Station st) { return find(st, false); }
    public RackVM find(Station st, boolean create) {
        var n=observe(st,System.currentTimeMillis());
        if (!n.active()) return null;
        var pool=grid.pool(n);
        long key=pool.root().asLong();
        var bank=entries.get(key);
        if (bank==null && create) {
            bank=new Entry(pool.id(),new RackVM()); entries.put(key,bank); setDirty();
        }
        if (bank==null) return null;
        pool.apply(bank.vm); return bank.vm;
    }
    void forgetEmpty(Station st) {
        var n=grid.at(st.getBlockPos());
        if (n!=null && n.id.equals(st.identity) && !hasJobs(n.root)) {
            entries.remove(n.root.asLong()); setDirty();
        }
    }
    public void remove(Station st) {
        var n=grid.at(st.getBlockPos());
        if (n!=null && n.id.equals(st.identity)) detach(n,System.currentTimeMillis());
        else if (n==null) {
            long key=st.getBlockPos().asLong(); var legacy=entries.get(key);
            if (legacy!=null && legacy.machine.equals(st.identity)) { entries.remove(key); setDirty(); }
        }
    }
    public static void tick(LevelTickEvent.Post e) {
        if (e.getLevel() instanceof ServerLevel level && level.getGameTime() % 5 == 0) get(level).pulse(level);
    }
    private void pulse(ServerLevel level) {
        int budget=Math.min(64,entries.size());
        long now=System.currentTimeMillis();
        for (int i=0;i<budget && !entries.isEmpty();i++) {
            var element=entries.firstEntry(); long key=element.getKey();
            BlockPos pos=BlockPos.of(key); var entry=element.getValue();
            var n=grid.at(pos);
            var loaded=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if (loaded!=null && (!(loaded.getBlockEntity(pos) instanceof Station st) || !st.identity.equals(entry.machine))) {
                if (n!=null) detach(n,now); else entries.remove(key);
                setDirty(); continue;
            }
            if (n!=null && grid.settle(n.root,now)) grid.pool(n).apply(entry.vm);
            entries.putLast(key,entry);
            entry.vm.step(level.getGameTime(), now);
            setDirty();
        }
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var machines = new ListTag();
        entries.forEach((pos, entry) -> {
            var item=encode(entry.vm);
            item.putLong("Pos",pos); item.putUUID("Id",entry.machine); machines.add(item);
        });
        tag.put("Servers",machines); tag.put("Topology",grid.save()); return tag;
    }
    static CompoundTag encode(RackVM vm) {
        var item=new CompoundTag(); item.putInt("SSD",vm.ssd);
        item.putInt("Cursor", vm.cursor());
        item.putInt("Heat",vm.heat); item.putBoolean("Cooler",vm.cooler);
        item.putBoolean("ThermalTrip",vm.tripped); item.putBoolean("ControllerDamaged",vm.controllerDamaged);
        item.putLong("SelfTestUntil",vm.selfTestUntil);
        item.putInt("GPU", vm.gpu); item.putInt("RAM", vm.ram); item.putInt("Signal", vm.signal);
        for (int i = 0; i < RackVM.SLOTS; i++) {
            RackVM.Job j = vm.jobs[i]; if (j == null) continue;
            var t = new CompoundTag();
            t.putString("Program", j.source); t.putBoolean("Paused", j.paused); t.putLong("Next", j.next);
            t.putInt("PC", j.pc); t.putLong("Value", j.value); t.putLong("Cycles", j.cycles);
            t.putInt("Errors", j.errors); t.putString("Log", j.last); t.putLongArray("Cache", j.memory.clone());
            var sandbox = new CompoundTag(); sandbox.putUUID("Id",j.sandbox.id());
            sandbox.putString("Cwd",j.sandbox.cwd()); var files=new ListTag();
            j.sandbox.files().forEach((path,content) -> {
                var f=new CompoundTag(); f.putString("Path",path); f.putString("Content",content); files.add(f);
            });
            sandbox.put("Files",files); t.put("Sandbox",sandbox);
            item.put("Job" + i, t);
        }
        return item;
    }
    static RackVM decode(CompoundTag item) {
        RackVM vm = new RackVM();
        vm.gpu = Math.clamp(item.getInt("GPU"), 0, 48); vm.ram = Math.clamp(item.getInt("RAM"), 0, 12288);
        vm.signal = Math.clamp(item.getInt("Signal"), 0, 15);
        vm.restoreCursor(item.getInt("Cursor"));
        vm.heat=Math.clamp(item.getInt("Heat"),0,RackVM.HEAT_LIMIT);
        vm.cooler=item.getBoolean("Cooler"); vm.controllerDamaged=item.getBoolean("ControllerDamaged");
        vm.tripped=item.getBoolean("ThermalTrip") || vm.controllerDamaged || vm.heat==RackVM.HEAT_LIMIT;
        vm.selfTestUntil=vm.tripped && !vm.controllerDamaged ? Math.max(0,item.getLong("SelfTestUntil")) : 0;
        for (int i = 0; i < RackVM.SLOTS; i++) {
            if (!item.contains("Job" + i)) continue;
            var t = item.getCompound("Job" + i);
            try {
                vm.submit(i, t.getString("Program"), t.getLong("Next"));
                var j = vm.jobs[i]; j.paused = t.getBoolean("Paused");
                j.value = t.getLong("Value"); j.cycles = Math.max(0, t.getLong("Cycles")); j.errors = Math.clamp(t.getInt("Errors"),0,20);
                j.last = t.getString("Log"); j.memory = t.getLongArray("Cache");
                if (j.memory.length > RackVM.MAX_CACHE) j.memory = Arrays.copyOf(j.memory,RackVM.MAX_CACHE);
                if (j.last.length() > 256) j.last = j.last.substring(0,256);
                if (t.contains("Sandbox",Tag.TAG_COMPOUND)) {
                    var sandbox=t.getCompound("Sandbox");
                    boolean valid=sandbox.hasUUID("Id");
                    if (valid) {
                        j.sandbox=new ScriptSandbox.State(sandbox.getUUID("Id"));
                        var files=sandbox.getList("Files",Tag.TAG_COMPOUND);
                        if (files.size()>ScriptSandbox.MAX_FILES) valid=false;
                        for (int f=0;valid && f<files.size();f++) {
                            var file=files.getCompound(f);
                            valid=j.sandbox.restoreFile(file.getString("Path"),file.getString("Content"));
                        }
                        j.sandbox.restoreCwd(sandbox.getString("Cwd"));
                    }
                    if (!valid) { j.paused=true; j.last="SANDBOX CHECKPOINT"; }
                }
                j.restoreCheckpoint(t.getInt("PC"));
            } catch (IllegalArgumentException invalid) {
                unsa.st.com.ShortcutTerminal.LOGGER.warn("Invalid ST job {} at {}", i, item.getLong("Pos"));
            }
        }
        vm.ssd=Math.clamp(item.getInt("SSD"),0,786432);
        return vm;
    }
    public static ServerJobs load(CompoundTag tag, HolderLookup.Provider registries) {
        var data=new ServerJobs(); data.grid.load(tag.getList("Topology",Tag.TAG_COMPOUND));
        for (Tag element : tag.getList("Servers",Tag.TAG_COMPOUND)) {
            var item=(CompoundTag)element;
            if (item.hasUUID("Id")) data.entries.put(item.getLong("Pos"),new Entry(item.getUUID("Id"),decode(item)));
        }
        return data;
    }
}
