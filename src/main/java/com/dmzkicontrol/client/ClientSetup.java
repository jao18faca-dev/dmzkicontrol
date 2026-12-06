package com.dmzkicontrol.client;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlClientConfig;
import com.dmzkicontrol.network.KiControlNetwork;
import com.dmzkicontrol.network.ToggleSealC2S;
import com.dragonminez.client.gui.UtilityMenuScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

/** Tudo que so existe no cliente: tecla, HUD, cutscene e o botao no menu utilitario do DMZ. */
public final class ClientSetup {

    /**
     * Padrao: N. O G e a tecla de acao/transformacao do DMZ, entao saimos dela.
     * (Id novo de proposito: quem tinha o G salvo da versao anterior ganha o N automaticamente.)
     */
    public static final KeyMapping SEAL_KEY = new KeyMapping(
            "key.dmzkicontrol.seal_aura",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            "key.categories.dmzkicontrol");

    private static final ResourceLocation CUTSCENE_OVERLAY = new ResourceLocation(KiControlMod.MODID, "aura_cutscene");
    private static final ResourceLocation FORM_SCENE_OVERLAY = new ResourceLocation(KiControlMod.MODID, "form_scene");
    private static final ResourceLocation ENCOUNTER_OVERLAY = new ResourceLocation(KiControlMod.MODID, "encounter");
    private static boolean wasDown;

    private ClientSetup() {}

    public static boolean cutsceneEnabled() {
        return switch (KiControlClientConfig.INSTANCE.cutscene.get()) {
            case ALWAYS -> true;
            case ONCE_PER_SESSION -> !CutsceneController.playedThisSession();
            case OFF -> false;
        };
    }

    /** Uma acao por aperto (segurar a tecla nao fica alternando). */
    public static void onSealPressed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (CutsceneController.isActive()) {          // pular a cena: o selo vale na hora
            CutsceneController.stop();
            KiControlNetwork.CHANNEL.sendToServer(new ToggleSealC2S(false));
            return;
        }
        boolean cinematic = !ClientSealState.sealed && !ClientSealState.pending && cutsceneEnabled();
        KiControlNetwork.CHANNEL.sendToServer(new ToggleSealC2S(cinematic));
    }

    @Mod.EventBusSubscriber(modid = KiControlMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        /** Nomes de formas corrigidos por cima das traducoes do DMZ (reaplicado a cada recarga). */
        @SubscribeEvent
        public static void onReloadListeners(net.minecraftforge.client.event.RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm ->
                    com.dmzkicontrol.client.lang.LangPatch.apply());
        }

        /** Pacote de texturas HD do ZoneMC, embutido no mod (resourcepacks/dmz_hd), sempre por cima. */
        @SubscribeEvent
        public static void addPacks(net.minecraftforge.event.AddPackFindersEvent event) {
            if (event.getPackType() != net.minecraft.server.packs.PackType.CLIENT_RESOURCES) return;
            // corpos com partes separadas (barriga do Cell afunda no soco): sempre ligado, por cima do DMZ
            try {
                java.nio.file.Path bodies = net.minecraftforge.fml.ModList.get().getModFileById(KiControlMod.MODID).getFile().findResource("resourcepacks/dmz_bodies");
                net.minecraft.server.packs.repository.Pack bp = net.minecraft.server.packs.repository.Pack.readMetaAndCreate(
                        "builtin/dmzkicontrol_bodies", net.minecraft.network.chat.Component.literal("DragonMineZ Evolution: corpos"), true,
                        id -> new net.minecraft.server.packs.PathPackResources(id, bodies, true),
                        net.minecraft.server.packs.PackType.CLIENT_RESOURCES, net.minecraft.server.packs.repository.Pack.Position.TOP,
                        net.minecraft.server.packs.repository.PackSource.BUILT_IN);
                if (bp != null) event.addRepositorySource(consumer -> consumer.accept(bp));
            } catch (Throwable t) {
                KiControlMod.LOGGER.warn("Pacote de corpos nao carregou: {}", t.toString());
            }
            try {
                if (!com.dmzkicontrol.config.KiControlConfig.get().textures.hdPack) return;
            } catch (Throwable ignored) {
            }
            try {
                java.nio.file.Path path = net.minecraftforge.fml.ModList.get().getModFileById(KiControlMod.MODID).getFile().findResource("resourcepacks/dmz_hd");
                net.minecraft.server.packs.repository.Pack pack = net.minecraft.server.packs.repository.Pack.readMetaAndCreate(
                        "builtin/dmzkicontrol_hd", net.minecraft.network.chat.Component.literal("DMZ HD (ZoneMC)"), true,
                        id -> new net.minecraft.server.packs.PathPackResources(id, path, true),
                        net.minecraft.server.packs.PackType.CLIENT_RESOURCES, net.minecraft.server.packs.repository.Pack.Position.TOP,
                        net.minecraft.server.packs.repository.PackSource.BUILT_IN);
                if (pack != null) event.addRepositorySource(consumer -> consumer.accept(pack));
            } catch (Throwable t) {
                KiControlMod.LOGGER.warn("Pacote HD nao carregou: {}", t.toString());
            }
        }

        private ModBus() {}

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> UtilityMenuScreen.addMenuSlot(new SealMenuSlot()));
            // Mods > DragonMineZ Evolution > Config: escolha da HUD (com o DMZ Ultra)
            net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new HudChoiceScreen(parent)));
        }

        @SubscribeEvent
        public static void onLayerDefinitions(net.minecraftforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(CerealPartsLayer.LAYER, CerealPartsLayer::createLayer);
        }

        @SubscribeEvent
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static void onAddLayers(net.minecraftforge.client.event.EntityRenderersEvent.AddLayers event) {
            for (String skin : event.getSkins()) {
                var renderer = event.getSkin(skin);
                if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) {
                    pr.addLayer(new CerealPartsLayer(pr, event.getEntityModels().bakeLayer(CerealPartsLayer.LAYER)));
                    pr.addLayer(new KiBowLayer(pr));
                    pr.addLayer(new BonePoints.Layer(pr));
                }
            }
        }

        @SubscribeEvent
        public static void onRegisterRenderers(net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(com.dmzkicontrol.registry.ModRegistry.CEREAL_SHOT.get(), CerealShotRenderer::new);
            event.registerEntityRenderer(com.dmzkicontrol.registry.ModRegistry.CEREAL_BEAM.get(), CerealBeamRenderer::new);
            event.registerEntityRenderer(com.dmzkicontrol.registry.ModRegistry.BUBBLES.get(), BubblesRenderer::new);
            event.registerEntityRenderer(com.dmzkicontrol.registry.ModRegistry.TRAINING_DRONE.get(), TrainingDroneRenderer::new);
            // inimigos das sagas do Moro e do Granolah: renderizador de saga do proprio DMZ (aura, voo, ki)
            com.dmzkicontrol.saga.SagaEnemies.ALL.values().forEach(t ->
                    event.registerEntityRenderer(t.get(), com.dragonminez.client.init.entities.renderer.sagas.DBSagasRenderer::new));
        }

        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(SEAL_KEY);
            event.register(CerealianEyeClient.EYE_KEY);
            event.register(com.dmzkicontrol.client.scene.SceneKeys.SKIP);
        }

        @SubscribeEvent
        public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "aura_seal", SealHudOverlay.INSTANCE);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "cereal_eye", CerealianEyeClient.OVERLAY);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "ki_vision", KiVision.OVERLAY);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "bubbles_training", BubblesHud.OVERLAY);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "story_trial", com.dmzkicontrol.client.trial.TrialHud.OVERLAY);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "story_deadline", PrepHud.OVERLAY);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "open_combo", com.dmzkicontrol.client.combat.OpenCombat.OVERLAY);
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "fight_hud", com.dmzkicontrol.client.hud.FightHud.INSTANCE);
            event.registerAboveAll("aura_cutscene", CutsceneOverlay.INSTANCE);
            event.registerAboveAll("form_scene", com.dmzkicontrol.client.scene.SceneOverlay.INSTANCE);
            event.registerAboveAll("encounter", com.dmzkicontrol.client.encounter.EncHud.INSTANCE);
        }
    }

    @Mod.EventBusSubscriber(modid = KiControlMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ForgeBus {
        private ForgeBus() {}

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.START) {
                com.dmzkicontrol.client.scene.SceneKeys.clientTickStart();
                com.dmzkicontrol.client.encounter.EncClient.clientTickStart();
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            boolean down = SEAL_KEY.isDown();
            if (down && !wasDown && mc.screen == null && mc.player != null) onSealPressed();
            wasDown = down;
            while (SEAL_KEY.consumeClick()) { /* descarta repeticoes do teclado */ }

            CutsceneController.clientTick();
            com.dmzkicontrol.client.scene.ScenePlayback.clientTick();
            com.dmzkicontrol.client.encounter.EncClient.clientTick();
            if (!mc.isPaused()) com.dmzkicontrol.client.training.TrainingFx.tick();
            SealAnimations.clientTick();
            CerealianEyeClient.clientTick();
            KiBowRenderer.clientTick();
            ArmAnimDriver.clientTick();
            com.dmzkicontrol.client.anime.AnimeFx.tick();
            // a traducao do DMZ pode chegar depois (baixada da internet) e trocar a lingua: confere de vez em quando
            if (Minecraft.getInstance().level != null && Minecraft.getInstance().level.getGameTime() % 40 == 0) com.dmzkicontrol.client.lang.LangPatch.apply();
            SealFxRenderer.clientTick();
            KiVision.clientTick();
            BubblesHud.clientTick();
            com.dmzkicontrol.client.trial.TrialHud.clientTick();
            if (mc.player != null && mc.player.tickCount % 20 == 0) SealAnimations.ensureInjected();
        }

        @SubscribeEvent
        public static void onRenderLevel(net.minecraftforge.client.event.RenderLevelStageEvent event) {
            BonePoints.onRenderLevel(event);
            WeakPointRenderer.render(event);
            KiBowRenderer.render(event);
            SealFxRenderer.render(event);
            KiVision.render(event);
            EyeReticleRenderer.render(event);
            LaserAimFx.render(event);
            com.dmzkicontrol.client.scene.SceneFx.render(event);
            com.dmzkicontrol.client.anime.AnimeBackdrop.render(event);
            com.dmzkicontrol.client.training.TrainingFx.render(event);
            com.dmzkicontrol.client.encounter.EncBeams.render(event);
            com.dmzkicontrol.client.encounter.EncFx.render(event);
            com.dmzkicontrol.client.encounter.EncRocks.render(event);
        }

        /** Visao de ki: o mundo apaga em volta (neblina escura de poucos blocos). */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onFog(ViewportEvent.RenderFog event) {
            KiVision.onFog(event);
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onFogColor(ViewportEvent.ComputeFogColor event) {
            KiVision.onFogColor(event);
        }

        @SubscribeEvent
        public static void onNameTag(net.minecraftforge.client.event.RenderNameTagEvent event) {
            KiVision.onNameTag(event);
        }

        @SubscribeEvent
        public static void onRenderTick(TickEvent.RenderTickEvent event) {
            CutsceneController.lockRotation();
            com.dmzkicontrol.client.scene.SceneCamera.renderTickLock();
            com.dmzkicontrol.client.encounter.EncClient.renderTickLock();
            if (event.phase == TickEvent.Phase.START) {
                SealAnimations.suppressShootPose();
                SealAnimations.hideAurasForFrame();
            }
            else SealAnimations.restoreAurasAfterFrame();
        }

        @SubscribeEvent
        public static void onRenderLiving(net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
            com.dmzkicontrol.client.encounter.EncCamera.onRenderLiving(event);
        }

        /** Amassa e tomba quem apanhou (mobs comuns); roda por ultimo para nao empilhar se outro cancelar. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onRenderLivingJolt(net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
            com.dmzkicontrol.client.anime.AnimeFx.renderPre(event);
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onGeoRenderJolt(software.bernie.geckolib.event.GeoRenderEvent.Entity.Pre event) {
            com.dmzkicontrol.client.anime.AnimeFx.geoPre(event);
        }

        @SubscribeEvent
        public static void onGeoRenderJoltEnd(software.bernie.geckolib.event.GeoRenderEvent.Entity.Post event) {
            com.dmzkicontrol.client.anime.AnimeFx.geoPost(event);
            try {
                com.dmzkicontrol.client.body.Hands.capture(event.getEntity());
            } catch (Throwable ignored) {
            }
        }

        @SubscribeEvent
        public static void onRenderLivingJoltEnd(net.minecraftforge.client.event.RenderLivingEvent.Post<?, ?> event) {
            com.dmzkicontrol.client.anime.AnimeFx.renderPost(event);
        }

        @SubscribeEvent
        public static void onGeoRender(software.bernie.geckolib.event.GeoRenderEvent.Entity.Pre event) {
            com.dmzkicontrol.client.body.BossPose.face(event.getEntity(), net.minecraft.client.Minecraft.getInstance().getFrameTime());
            com.dmzkicontrol.client.encounter.EncCamera.onGeoRender(event);
            // inchaco da cena empilha antes do tranco do AnimeFx (LOWEST) e sai depois dele
            com.dmzkicontrol.client.encounter.EncProps.geoPre(event);
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onGeoRenderProps(software.bernie.geckolib.event.GeoRenderEvent.Entity.Post event) {
            com.dmzkicontrol.client.encounter.EncProps.geoPost(event);
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
            CutsceneController.onCameraAngles(event);
            com.dmzkicontrol.client.scene.SceneCamera.onCameraAngles(event);
            com.dmzkicontrol.client.encounter.EncCamera.onCameraAngles(event);
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onFov(ViewportEvent.ComputeFov event) {
            CutsceneController.onFov(event);
            com.dmzkicontrol.client.scene.SceneCamera.onFov(event);
            com.dmzkicontrol.client.encounter.EncCamera.onFov(event);
            CerealianEyeClient.onFov(event);
        }

        /** Roda depois do DMZ: libera andar enquanto carrega o ki. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onMovementCharge(MovementInputUpdateEvent event) {
            ChargeMovement.onMovement(event);
        }

        /** Luta cinematografica: o proprio corpo anda so pelo roteiro (depois de tudo, logo antes de andar). */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onLocalLivingTick(net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent event) {
            if (event.getEntity() instanceof net.minecraft.client.player.LocalPlayer lp && lp == net.minecraft.client.Minecraft.getInstance().player)
                com.dmzkicontrol.client.encounter.EncClient.onLocalTick(lp);
        }

        /** Durante a cena o personagem fica parado. */
        @SubscribeEvent
        public static void onMovement(MovementInputUpdateEvent event) {
            if (!CutsceneController.isActive() && !com.dmzkicontrol.client.scene.ScenePlayback.isLocalActive()
                    && !com.dmzkicontrol.client.encounter.EncClient.active()) return;
            var in = event.getInput();
            in.forwardImpulse = 0f;
            in.leftImpulse = 0f;
            in.up = in.down = in.left = in.right = false;
            in.jumping = false;
            in.shiftKeyDown = false;
        }

        @SubscribeEvent
        public static void onInteract(InputEvent.InteractionKeyMappingTriggered event) {
            if (!CutsceneController.isActive() && !com.dmzkicontrol.client.scene.ScenePlayback.isLocalActive()
                    && !com.dmzkicontrol.client.encounter.EncClient.active()) {
                com.dmzkicontrol.client.combat.OpenCombat.onAttackKey(event);
                return;
            }
            event.setCanceled(true);
            event.setSwingHand(false);
        }

        /** Esconde o resto do HUD (vanilla e DMZ) durante a cena. */
        @SubscribeEvent
        public static void onOverlay(RenderGuiOverlayEvent.Pre event) {
            if (CutsceneController.isActive() && !CUTSCENE_OVERLAY.equals(event.getOverlay().id())) event.setCanceled(true);
            if (com.dmzkicontrol.client.scene.ScenePlayback.isLocalActive() && !FORM_SCENE_OVERLAY.equals(event.getOverlay().id())) event.setCanceled(true);
            if (com.dmzkicontrol.client.encounter.EncClient.active() && !ENCOUNTER_OVERLAY.equals(event.getOverlay().id())) event.setCanceled(true);
            // HUD de luta: as barras do DMZ saem (a moldura mostra vida, ki e stamina)
            if (com.dmzkicontrol.client.hud.FightHud.REPLACES.contains(event.getOverlay().id()) && com.dmzkicontrol.client.hud.FightHud.enabled())
                event.setCanceled(true);
        }

        /** Renascer/trocar de dimensao recria o jogador local com outro id: zera os estados por id. */
        @SubscribeEvent
        public static void onClientClone(ClientPlayerNetworkEvent.Clone event) {
            SealAnimations.clearSealed();
            CutsceneController.stop();
            com.dmzkicontrol.client.scene.ScenePlayback.clear();
            com.dmzkicontrol.client.encounter.EncClient.stop();
            CerealianEyeClient.reset();
            KiVision.reset();
            BubblesHud.reset();
            com.dmzkicontrol.client.trial.TrialHud.reset();
            com.dmzkicontrol.client.hud.FightHud.reset();
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientSealState.reset();
            com.dmzkicontrol.client.encounter.EncClient.stop();
            CutsceneController.resetSession();
            SealAnimations.clearSealed();
            EyeReticleRenderer.clear();
            CerealianEyeClient.reset();
            KiVision.reset();
            BubblesHud.reset();
            com.dmzkicontrol.client.trial.TrialHud.reset();
            com.dmzkicontrol.client.hud.FightHud.reset();
            PrepHud.reset();
        }
    }
}
