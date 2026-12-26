package unsa.st.com.system;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.common.loot.*;
import net.neoforged.neoforge.registries.*;
import unsa.st.com.ShortcutTerminal;
import unsa.st.com.compute.*;
import unsa.st.com.item.TerminalPanelItem;

public final class STSystem {
    static final String ID = ShortcutTerminal.MODID;
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ID);
    public static final int COMPILE = 0, FLASH = 1, SERVER = 2;
    public static final List<DeferredItem<Item>> PARTS = new ArrayList<>();
    static {
        for (int i = 1; i <= 60; i++) PARTS.add(ITEMS.register(String.format(Locale.ROOT, "os_code_%02d", i), () -> new Item(new Item.Properties())));
        LOOT.register("os_fragments", () -> Fragments.CODEC);
    }
    public static final DeferredItem<Item> IMAGE = ITEMS.register("system_data_package", () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> GPU = ITEMS.register("gpu", () -> new Item(new Item.Properties()));
    private static Supplier<StationBlock> station(String name) {
        var block = BLOCKS.register(name, () -> new StationBlock(BlockBehaviour.Properties.of().strength(3.5f, 6f).sound(SoundType.METAL)));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }
    public static final Supplier<StationBlock> COMPILER = station("system_compiler");
    public static final Supplier<StationBlock> FLASHER = station("data_flasher");
    public static final Supplier<StationBlock> RACK = station("server");
    public static final Supplier<BlockEntityType<Station>> ENTITY = ENTITIES.register("system_station", () ->
            BlockEntityType.Builder.of(Station::new, COMPILER.get(), FLASHER.get(), RACK.get()).build(null));
    public static final Supplier<MenuType<StationMenu>> MENU = MENUS.register("system_station", () -> IMenuTypeExtension.create(StationMenu::new));
    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); MENUS.register(bus); LOOT.register(bus);
        bus.addListener(RackPacket::register);
        NeoForge.EVENT_BUS.addListener(ServerJobs::tick);
    }
    public static void tab(CreativeModeTab.Output out) {
        out.accept(COMPILER.get()); out.accept(FLASHER.get()); out.accept(RACK.get()); out.accept(GPU.get()); out.accept(IMAGE.get());
        PARTS.forEach(p -> out.accept(p.get()));
    }
    public static boolean flashed(ItemStack stack) { return Integer.valueOf(1).equals(TerminalPanelItem.getCustomInt(stack, "STSystem")); }
    public static boolean boots(ItemStack stack) {
        return flashed(stack) && ProcessorCapability.getInstalledLevel(stack) >= 2 && HardwareSpec.getRamMb(stack) >= 4096 && HardwareSpec.getSsdGb(stack) >= 64;
    }
    public static final class Fragments extends LootModifier {
        static final MapCodec<Fragments> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance).apply(instance, Fragments::new));
        public Fragments(LootItemCondition[] conditions) { super(conditions); }
        @Override public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
        @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> drops, LootContext ctx) {
            var table = ctx.getQueriedLootTableId();
            if (table != null && table.getPath().startsWith("chests/") && ctx.getRandom().nextFloat() < .65f) {
                int first = ctx.getRandom().nextInt(60);
                drops.add(new ItemStack(PARTS.get(first).get()));
                if (ctx.getRandom().nextBoolean()) drops.add(new ItemStack(PARTS.get((first + 1 + ctx.getRandom().nextInt(59)) % 60).get()));
            }
            return drops;
        }
    }
}
