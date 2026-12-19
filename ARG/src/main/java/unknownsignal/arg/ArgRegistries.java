package unknownsignal.arg;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import unknownsignal.arg.entity.ScoutEntity;

/** Registers the ARG scout entity (rendered from a GLB via GemRender) and its spawn-egg item. */
public final class ArgRegistries {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ArgMod.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ArgMod.MODID);

    /** The scout: a mob whose body is the bundled GLB model. */
    public static final DeferredHolder<EntityType<?>, EntityType<ScoutEntity>> SCOUT =
            ENTITIES.register("scout", () -> EntityType.Builder
                    .of(ScoutEntity::new, MobCategory.MISC)
                    .sized(1.8f, 1.4f)
                    .clientTrackingRange(10)
                    .build("arg:scout"));

    /** Model item: a spawn egg that places the scout. */
    public static final DeferredItem<SpawnEggItem> SCOUT_SPAWN_EGG = ITEMS.register("scout_spawn_egg",
            () -> new SpawnEggItem(SCOUT.get(), 0x5A6E6A, 0xC2D8D0, new Item.Properties()));

    private ArgRegistries() {}

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        ITEMS.register(modEventBus);
        modEventBus.addListener(ArgRegistries::onEntityAttributeCreation);
    }

    private static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(SCOUT.get(), ScoutEntity.createAttributes().build());
    }
}