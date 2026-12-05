package com.dmzkicontrol.registry;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.cerealian.CerealScopeItem;
import com.dmzkicontrol.cerealian.CerealShotEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Itens e entidades do add-on. */
public final class ModRegistry {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, KiControlMod.MODID);
    public static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, KiControlMod.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, KiControlMod.MODID);

    public static final RegistryObject<Item> CEREAL_SCOPE = ITEMS.register("cereal_scope",
            () -> new CerealScopeItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    /** Venda de Treino: luta as cegas sentindo o ki. */
    public static final RegistryObject<Item> BLINDFOLD = ITEMS.register("blindfold",
            () -> new com.dmzkicontrol.kivision.BlindfoldItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<EntityType<CerealShotEntity>> CEREAL_SHOT = ENTITIES.register("cereal_shot",
            () -> EntityType.Builder.<CerealShotEntity>of(CerealShotEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("cereal_shot"));

    public static final RegistryObject<EntityType<com.dmzkicontrol.cerealian.CerealBeamEntity>> CEREAL_BEAM = ENTITIES.register("cereal_beam",
            () -> EntityType.Builder.<com.dmzkicontrol.cerealian.CerealBeamEntity>of(com.dmzkicontrol.cerealian.CerealBeamEntity::new, MobCategory.MISC)
                    .sized(0.2f, 0.2f)
                    .clientTrackingRange(10)
                    .updateInterval(20)
                    .noSave()
                    .build("cereal_beam"));

    /** Bubbles, o macaco do Senhor Kaioh (treino de pegar o Bubbles). */
    public static final RegistryObject<EntityType<com.dmzkicontrol.kaio.BubblesEntity>> BUBBLES = ENTITIES.register("bubbles",
            () -> EntityType.Builder.<com.dmzkicontrol.kaio.BubblesEntity>of(com.dmzkicontrol.kaio.BubblesEntity::new, MobCategory.CREATURE)
                    .sized(0.75f, 0.95f)
                    .clientTrackingRange(10)
                    .build("bubbles"));

    /** Drone de treino da Capsule Corp (treino da sala de gravidade). */
    public static final RegistryObject<EntityType<com.dmzkicontrol.training.TrainingDroneEntity>> TRAINING_DRONE = ENTITIES.register("training_drone",
            () -> EntityType.Builder.<com.dmzkicontrol.training.TrainingDroneEntity>of(com.dmzkicontrol.training.TrainingDroneEntity::new, MobCategory.MISC)
                    .sized(0.7f, 0.8f)
                    .clientTrackingRange(8)
                    .noSave()
                    .build("training_drone"));

    public static final RegistryObject<Item> BUBBLES_EGG = ITEMS.register("bubbles_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(BUBBLES, 0x3A2618, 0xD9A877, new Item.Properties()));

    /** Gravador do scouter (saga do Granolah): a ultima mensagem do Bardock, achada nas ruinas do Planeta Cereal. */
    public static final RegistryObject<Item> SCOUTER_RECORDING = ITEMS.register("scouter_recording",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    /**
     * Discos de musica (5.14.0, pedido do dono, com permissao dos artistas Iku the Kid e Yung Exu). O minigame de ritmo
     * do DMZ ({@code RythmGameScreen}) lista todo {@code RecordItem} registrado e monta as notas sozinho pelo audio
     * ({@code RhythmClientCharts.analyze}).
     */
    public static final java.util.List<RegistryObject<Item>> DISCS = new java.util.ArrayList<>();

    private static RegistryObject<Item> disc(String id, int seconds) {
        RegistryObject<net.minecraft.sounds.SoundEvent> sound = SOUNDS.register("music." + id,
                () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(KiControlMod.MODID, "music." + id)));
        RegistryObject<Item> item = ITEMS.register(id, () -> new net.minecraft.world.item.RecordItem(15, sound,
                new Item.Properties().stacksTo(1).rarity(Rarity.RARE), seconds * 20));
        DISCS.add(item);
        DiscKeys.add(KiControlMod.MODID + ":" + id);
        return item;
    }

    public static final RegistryObject<Item> DISC_ROMANCE_DA_0 = disc("disc_romance_da_0", 156);
    public static final RegistryObject<Item> DISC_SET_002_RADIO_MEIA_NOITE = disc("disc_set_002_radio_meia_noite", 363);
    public static final RegistryObject<Item> DISC_DEIXE_INFLAMAR = disc("disc_deixe_inflamar", 159);
    public static final RegistryObject<Item> DISC_QUEM_MATOU_MARIO_COVAS = disc("disc_quem_matou_mario_covas", 173);

    private ModRegistry() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        SOUNDS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(ModRegistry::addToTabs);
        modBus.addListener(ModRegistry::attributes);
    }

    private static void attributes(net.minecraftforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(BUBBLES.get(), com.dmzkicontrol.kaio.BubblesEntity.createAttributes().build());
        event.put(TRAINING_DRONE.get(), com.dmzkicontrol.training.TrainingDroneEntity.createAttributes().build());
    }

    private static void addToTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(BUBBLES_EGG);
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(CEREAL_SCOPE);
            event.accept(BLINDFOLD);
            event.accept(SCOUTER_RECORDING);
            for (RegistryObject<Item> d : DISCS) event.accept(d);
        }
    }
}
