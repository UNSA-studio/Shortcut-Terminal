package unsa.st.com.registry;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;
import unsa.st.com.ShortcutTerminal;
import unsa.st.com.item.TerminalPanelItem;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ShortcutTerminal.MODID);

    public static final DeferredItem<Item> MACHINE_CASING = ITEMS.register("machine_casing",
            () -> new Item(new Item.Properties()));

    // ===== Tier 0: raw starting materials =====
    /** Raw silicon chunk, base of all electronics. */
    public static final DeferredItem<Item> RAW_SILICON = ITEMS.register("raw_silicon",
            () -> new Item(new Item.Properties()));
    /** Purified silicon wafer. */
    public static final DeferredItem<Item> SILICON_WAFER = ITEMS.register("silicon_wafer",
            () -> new Item(new Item.Properties()));
    /** Etched wafer carrying tiny logic circuits. */
    public static final DeferredItem<Item> LOGIC_WAFER = ITEMS.register("logic_wafer",
            () -> new Item(new Item.Properties()));
    /** Single logic chip cut from a wafer. */
    public static final DeferredItem<Item> LOGIC_CHIP = ITEMS.register("logic_chip",
            () -> new Item(new Item.Properties()));
    /** Refined metal plate used in casings. */
    public static final DeferredItem<Item> REFINED_IRON = ITEMS.register("refined_iron",
            () -> new Item(new Item.Properties()));
    /** Conductive wiring. */
    public static final DeferredItem<Item> COPPER_WIRE = ITEMS.register("copper_wire",
            () -> new Item(new Item.Properties()));
    /** Basic circuit board. */
    public static final DeferredItem<Item> CIRCUIT_BOARD = ITEMS.register("circuit_board",
            () -> new Item(new Item.Properties()));
    /** Advanced board with redstone signal processing. */
    public static final DeferredItem<Item> ADVANCED_CIRCUIT = ITEMS.register("advanced_circuit",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> SERVER_HEATSINK = ITEMS.register("server_heatsink",
            () -> new Item(new Item.Properties()));
    /** Processing unit (legacy tier item; superseded by processor_l1-l9 ladder). */
    public static final DeferredItem<Item> PROCESSING_UNIT = ITEMS.register("processing_unit",
            () -> new Item(new Item.Properties()));
    /** Data storage cell. */
    public static final DeferredItem<Item> MEMORY_BANK = ITEMS.register("memory_bank",
            () -> new Item(new Item.Properties()));
    /** Glass display component. */
    public static final DeferredItem<Item> DISPLAY_SCREEN = ITEMS.register("display_screen",
            () -> new Item(new Item.Properties()));
    /** Power coil for stable energy. */
    public static final DeferredItem<Item> POWER_COIL = ITEMS.register("power_coil",
            () -> new Item(new Item.Properties()));

    // ===== Assembly bench parts (CASING → PANEL production chain) =====
    /** Iron shell: the metal housing of a terminal panel (step 1 of assembly). */
    public static final DeferredItem<Item> IRON_SHELL = ITEMS.register("iron_shell",
            () -> new Item(new Item.Properties()));
    /** Bonding glue: seals the shell and all parts into a finished panel (last step). */
    public static final DeferredItem<Item> BONDING_GLUE = ITEMS.register("bonding_glue",
            () -> new Item(new Item.Properties()));

    // ===== Processor L1-L9 (produce by lithography machine only) =====
    /** Ladder of processors produced by the lithography machine, shared texture. */
    public static final java.util.Map<Integer, DeferredItem<Item>> PROCESSORS = new java.util.HashMap<>();
    static {
        for (int l = 1; l <= 9; l++) {
            final int lvl = l;
            PROCESSORS.put(l, ITEMS.register("processor_l" + lvl,
                    () -> new Item(new Item.Properties())));
        }
    }

    // ===== RAM modules (5 tiers, shared texture) =====
    /** RAM ladder produced by crafting; capacity keyed by tier 1..5. */
    public static final java.util.Map<Integer, DeferredItem<Item>> RAM_MODULES = new java.util.HashMap<>();
    static {
        String[] names = {"ram_1gb", "ram_4gb", "ram_16gb", "ram_64gb", "ram_256gb"};
        for (int i = 0; i < names.length; i++) {
            final String nm = names[i];
            final int tier = i + 1;
            RAM_MODULES.put(tier, ITEMS.register(nm, () -> new Item(new Item.Properties())));
        }
    }

    // ===== SSD modules (5 tiers, shared texture) =====
    /** SSD ladder produced by crafting; capacity keyed by tier 1..5. */
    public static final java.util.Map<Integer, DeferredItem<Item>> SSD_MODULES = new java.util.HashMap<>();
    static {
        String[] names = {"ssd_64gb", "ssd_256gb", "ssd_1tb", "ssd_4tb", "ssd_16tb"};
        for (int i = 0; i < names.length; i++) {
            final String nm = names[i];
            final int tier = i + 1;
            SSD_MODULES.put(tier, ITEMS.register(nm, () -> new Item(new Item.Properties())));
        }
    }

    // ===== Lithography masks L1-L9 (permanent blueprints, shared texture) =====
    public static final java.util.Map<Integer, DeferredItem<Item>> LITHO_MASKS = new java.util.HashMap<>();
    static {
        for (int l = 1; l <= 9; l++) {
            final int lvl = l;
            LITHO_MASKS.put(l, ITEMS.register("lithography_mask_l" + lvl,
                    () -> new Item(new Item.Properties())));
        }
    }

    // ===== Terminal motherboard (replaces terminal_core) =====
    public static final DeferredItem<Item> TERMINAL_MOTHERBOARD = ITEMS.register("terminal_motherboard",
            () -> new Item(new Item.Properties()));

    // ===== Final products =====
    public static final DeferredItem<Item> TERMINAL_PANEL = ITEMS.register("terminal_panel",
            () -> new TerminalPanelItem(new Item.Properties().stacksTo(1)));
}