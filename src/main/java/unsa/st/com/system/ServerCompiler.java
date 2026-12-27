package unsa.st.com.system;

import java.util.BitSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import static unsa.st.com.system.STSystem.*;

/** Persistent stock and trays sharing one wall-clock compiler. */
final class ServerCompiler {
    static final int IN = 10, OUT = 11, CONVERT_OUT = 4;
    final SimpleContainer build = new SimpleContainer(12), convert = new SimpleContainer(5);
    private final BitSet stock = new BitSet(SERVER_PART_COUNT);
    private int nextOutput = CONVERSION_COUNT;
    int mode = COMPILE, duration;
    private long due;

    static int number(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        for (int i = 0; i < SERVER_PART_COUNT; i++) if (stack.is(SERVER_PARTS.get(i).get())) return i;
        return -1;
    }
    boolean accepts(int view, int slot, ItemStack stack) {
        if (busy() || view != mode) return false;
        if (view == SERVER_COMPILE) {
            if (slot < COMPILER_GPUS) return stack.is(GPU.get());
            int n = slot == IN ? number(stack) : -1;
            return n >= 0 && !stock.get(n);
        }
        return view == CONVERT && slot < CONVERT_OUT && stack.is(IMAGE.get());
    }
    boolean busy() { return due != 0; }
    int remaining(long now) { return (int)Math.clamp((due - now + 999) / 1000, 0, duration); }
    int collected() { return stock.cardinality(); }
    int partsLeft() { return CONVERSION_COUNT - nextOutput + (convert.getItem(CONVERT_OUT).isEmpty() ? 0 : 1); }
    static int buildTime(int gpu) { return 72_000 - 5_400 * Math.clamp(gpu, 0, COMPILER_GPUS); }
    static int conversionTime(int images) { return (13 - 3 * Math.clamp(images, 1, 4)) * 3600; }
    private int sources() {
        int count = 0;
        for (int i=0; i<CONVERT_OUT; i++) if (convert.getItem(i).is(IMAGE.get())) count++;
        return count;
    }
    boolean start(long now) {
        if (busy()) return false;
        if (mode == SERVER_COMPILE && collected() == SERVER_PART_COUNT && build.getItem(OUT).isEmpty()) {
            int gpu = 0;
            for (int i=0; i<COMPILER_GPUS; i++) if (build.getItem(i).is(GPU.get())) gpu++;
            duration = buildTime(gpu);
        } else if (mode == CONVERT && partsLeft() == 0 && sources() > 0) {
            duration = conversionTime(sources());
        } else return false;
        due = now + duration * 1000L;
        return true;
    }
    boolean step(long now) {
        boolean changed = false;
        if (!busy() && mode == SERVER_COMPILE) {
            var stack = build.getItem(IN);
            int n = number(stack);
            if (n >= 0 && !stock.get(n)) {
                stock.set(n); build.removeItem(IN, 1); changed = true;
            }
        }
        if (busy() && now >= due) {
            if (mode == SERVER_COMPILE && collected() == SERVER_PART_COUNT && build.getItem(OUT).isEmpty()) {
                stock.clear(); build.setItem(OUT, new ItemStack(SERVER_IMAGE.get()));
            } else if (mode == CONVERT && sources() > 0 && partsLeft() == 0) {
                nextOutput = 0;
            }
            duration = 0; due = 0; changed = true;
        }
        if (nextOutput < CONVERSION_COUNT && convert.getItem(CONVERT_OUT).isEmpty()) {
            convert.setItem(CONVERT_OUT, new ItemStack(SERVER_PARTS.get(nextOutput++).get())); changed = true;
        }
        return changed;
    }
    void drop(ServerLevel level, Station station) {
        var p = station.getBlockPos();
        Containers.dropContents(level, p, build); Containers.dropContents(level, p, convert);
        for (int i = stock.nextSetBit(0); i >= 0; i = stock.nextSetBit(i+1))
            Containers.dropItemStack(level, p.getX()+.5, p.getY()+.5, p.getZ()+.5, new ItemStack(SERVER_PARTS.get(i).get()));
        for (int i = nextOutput; i < CONVERSION_COUNT; i++)
            Containers.dropItemStack(level, p.getX()+.5, p.getY()+.5, p.getZ()+.5, new ItemStack(SERVER_PARTS.get(i).get()));
    }
    CompoundTag save(HolderLookup.Provider regs) {
        var tag = new CompoundTag();
        tag.putInt("Mode", mode); tag.putInt("Seconds", duration); tag.putLong("Due", due);
        tag.putInt("Next", nextOutput); tag.putLongArray("Stock", stock.toLongArray());
        saveTray(tag, build, "Build", regs); saveTray(tag, convert, "Convert", regs);
        return tag;
    }
    void load(CompoundTag tag, HolderLookup.Provider regs) {
        int saved = tag.getInt("Mode");
        mode = saved == SERVER_COMPILE || saved == CONVERT ? saved : COMPILE;
        due = mode == COMPILE ? 0 : Math.max(0, tag.getLong("Due"));
        duration = due == 0 ? 0 : Math.clamp(tag.getInt("Seconds"), 1, 72_000);
        nextOutput = tag.contains("Next") ? Math.clamp(tag.getInt("Next"), 0, CONVERSION_COUNT) : CONVERSION_COUNT;
        stock.clear(); stock.or(BitSet.valueOf(tag.getLongArray("Stock")).get(0, SERVER_PART_COUNT));
        loadTray(tag, build, "Build", regs); loadTray(tag, convert, "Convert", regs);
    }
    private static void saveTray(CompoundTag tag, SimpleContainer tray, String prefix, HolderLookup.Provider regs) {
        for (int i=0; i<tray.getContainerSize(); i++) if (!tray.getItem(i).isEmpty()) tag.put(prefix+i, tray.getItem(i).save(regs));
    }
    private static void loadTray(CompoundTag tag, SimpleContainer tray, String prefix, HolderLookup.Provider regs) {
        for (int i=0; i<tray.getContainerSize(); i++) tray.setItem(i, ItemStack.parseOptional(regs, tag.getCompound(prefix+i)));
    }
}
