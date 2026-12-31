package unsa.st.com.system;

import java.util.*;

/** Deterministic, bounded ST programs. No process, network, host file or arbitrary command access. */
public final class RackVM {
    public static final int SLOTS = 16;
    public static final int MAX_SOURCE = 1024;
    public final Job[] jobs = new Job[SLOTS];
    public int gpu, ram, signal, ssd, modules = 1;
    public static final int MAX_CACHE = 8 + 12 * (1024 * 2 + 4 * 16);
    private int cursor;
    static final int HEAT_LIMIT = 12000, MAX_RESTART_HEAT = 2000;
    static final long SELF_TEST_MS = 10 * 60 * 1000L;
    int heat;
    boolean cooler, tripped, controllerDamaged;
    long selfTestUntil;
    private long thermalSample = -1;
    boolean powered() { return !tripped; }
    boolean startColdBoot(long wall) {
        if (!tripped || controllerDamaged || heat > MAX_RESTART_HEAT || selfTestUntil != 0) return false;
        selfTestUntil = wall + SELF_TEST_MS;
        return true;
    }
    String thermalStatus(long wall) {
        if (selfTestUntil != 0) return "POST " + Math.max(0,(selfTestUntil-wall+999)/1000) + "s";
        if (controllerDamaged) return "OVERHEAT: controller damaged";
        if (tripped) return heat > MAX_RESTART_HEAT ? "OVERHEAT: cooling down" : "OFF: cold boot required";
        return (cooler ? "HS OK" : "NO HS") + " " + (100 * heat / HEAT_LIMIT) + "%";
    }
    public int lanes() { return Math.min(SLOTS, 1 + 2 * gpu + tier()); }
    private int tier() { return ram < 1 ? 0 : 32 - Integer.numberOfLeadingZeros(ram); }
    public int ops() { return 2 + gpu * 4 + tier(); }
    public int cache() { return 8 + ram * 2 + gpu * 16; }
    int cursor() { return cursor; }
    void restoreCursor(int saved) { cursor = Math.floorMod(saved, SLOTS); }
    public int count() { int n = 0; for (Job j : jobs) if (j != null) n++; return n; }
    public void submit(int slot, String text, long now) {
        if (slot < 0 || slot >= SLOTS || text == null || text.length() > MAX_SOURCE) throw new IllegalArgumentException("size");
        Job fresh = new Job(text);
        fresh.next = now;
        jobs[slot] = fresh;
    }
    public void step(long now) { step(now, System.currentTimeMillis()); }
    void step(long now, long wall) {
        long elapsed = thermalSample < 0 ? 0 : Math.max(0, wall - thermalSample);
        thermalSample = wall;
        if (tripped || cooler) heat = Math.max(0, heat - (int)Math.min(HEAT_LIMIT, elapsed * (cooler ? 4 : 1) / 50L));
        if (tripped) {
            // Thermal cooldown is real time; the job clock itself stays in game ticks.
            if (selfTestUntil == 0 || wall < selfTestUntil) return;
            selfTestUntil = 0;
            if (controllerDamaged || heat > MAX_RESTART_HEAT) return;
            // Validate saved instruction cursors and isolate jobs whose cache no longer fits.
            for (Job job : jobs) if (job != null && job.restoreCheckpoint(job.pc) && job.memory.length > cache()) {
                job.paused = true;
                job.last = "POST: cache exceeds installed RAM";
            }
            tripped = false;
            for (Job job : jobs) if (job != null && !job.paused) job.next = Math.max(job.next, now);
        }
        // A round-robin slot gets at most one slice even when it is the only job.
        int free = lanes();
        for (int n = 0; n < SLOTS && free > 0; n++) {
            Job j = jobs[cursor];
            cursor = (cursor + 1) % SLOTS;
            if (j == null || j.paused || j.next > now) continue;
            free--;
            j.run(this, now);
            heat = Math.min(HEAT_LIMIT, heat + (cooler ? 1 : 3));
            if (heat == HEAT_LIMIT) {
                tripped = true;
                // Multi-lane/high-power loads can damage the controller on a thermal trip.
                controllerDamaged = !cooler && (gpu > 0 || lanes() > 1);
                signal = 0;
                return;
            }
        }
    }
    public static final class Job {
        public final String source;
        private final String[][] code;
        public final int period;
        private final boolean once;
        public ScriptSandbox.State sandbox = new ScriptSandbox.State();
        public long next, value, cycles;
        public boolean paused;
        public int pc, errors;
        public String last = "";
        long[] memory = new long[0];
        Job(String text) {
            source = text.strip();
            var compiled = ScriptSandbox.compile(source);
            String[] lines = compiled == null ? Arrays.stream(source.split("[;\\r\\n]+")).map(String::strip).filter(s -> !s.isEmpty()).toArray(String[]::new) : compiled.toArray(String[]::new);
            if (lines.length < 2 || lines.length > 65) throw new IllegalArgumentException("lines");
            String[] header = lines[0].strip().split("\\s+");
            once = compiled != null && header[0].equals("once");
            if (header.length != 2 || !header[0].equals("every") && !once) throw new IllegalArgumentException("every");
            period = seconds(header[1]);
            code = new String[lines.length - 1][];
            for (int i = 0; i < code.length; i++) {
                var parts = lines[i+1].strip().split("\\s+", 2);
                if (parts.length != 2 || parts[1].length() > (compiled != null ? 256 : 90)) throw new IllegalArgumentException("argument");
                switch (parts[0]) {
                    case "wait" -> seconds(parts[1]);
                    case "echo" -> { }
                    case "sandbox" -> { if (compiled == null) throw new IllegalArgumentException("instruction"); }
                    case "signal" -> { if (!parts[1].equals("$")) range(parts[1], 0, 15); }
                    case "load", "store" -> range(parts[1], 0, MAX_CACHE - 1);
                    case "set", "add", "sub", "mul", "div", "mod" -> Long.parseLong(parts[1]);
                    default -> throw new IllegalArgumentException("instruction");
                }
                code[i] = parts;
            }
        }
        private static int seconds(String v) { return range(v, 1, 86400); }
        private static int range(String v, int min, int max) {
            int i = Integer.parseInt(v);
            if (i < min || i > max) throw new IllegalArgumentException("range");
            return i;
        }
        /** A corrupt checkpoint must not run or replay previously completed instructions. */
        boolean restoreCheckpoint(int saved) {
            if (saved >= 0 && saved <= code.length) { pc = saved; return true; }
            pc = code.length; paused = true; last = "CHECKPOINT";
            return false;
        }
        public void resume(long now) { next = now; paused = false; errors = 0; }
        public void restart(long now) { pc = 0; value = 0; memory = new long[0]; resume(now); }
        private void run(RackVM vm, long now) {
            int budget = vm.ops();
            try {
                while (pc < code.length && budget-- > 0) {
                    var cmd = code[pc]; String arg = cmd[1];
                    switch (cmd[0]) {
                        case "set" -> value = Long.parseLong(arg);
                        case "add" -> value += Long.parseLong(arg);
                        case "sub" -> value -= Long.parseLong(arg);
                        case "mul" -> value *= Long.parseLong(arg);
                        case "div" -> value /= Long.parseLong(arg);
                        case "mod" -> value %= Long.parseLong(arg);
                        case "store", "load" -> {
                            int address = Integer.parseInt(arg);
                            if (address >= vm.cache()) throw new IllegalStateException("RAM");
                            if (memory.length <= address) memory = Arrays.copyOf(memory, address + 1);
                            if (cmd[0].equals("store")) memory[address] = value; else value = memory[address];
                        }
                        case "signal" -> vm.signal = arg.equals("$") ? Math.floorMod(value, 16) : Integer.parseInt(arg);
                        case "echo" -> last = arg.replace("$", Long.toString(value));
                        case "sandbox" -> {
                            String result = ScriptSandbox.execute(sandbox,arg);
                            if (!result.isEmpty()) last = result.substring(0,Math.min(256,result.length()));
                        }
                        case "wait" -> { pc++; errors = 0; next = now + 20L * seconds(arg); return; }
                    }
                    pc++; errors = 0;
                }
                if (pc == code.length) { cycles++; pc = 0; next = now + period * 20L; if (once) paused = true; }
            } catch (ArithmeticException | IllegalStateException fault) {
                // Retry only the failed instruction, never replay prior side effects.
                errors = Math.min(20, errors + 1);
                next = now + 20L * Math.min(300, 1 << Math.min(errors - 1, 9));
                last = "L" + (pc+2) + ": " + (fault instanceof ArithmeticException ? "DIV/0" : "RAM");
            }
        }
    }
}