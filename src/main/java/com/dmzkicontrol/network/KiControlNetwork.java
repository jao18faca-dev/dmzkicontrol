package com.dmzkicontrol.network;

import com.dmzkicontrol.KiControlMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Canal proprio do addon (a wiki do DMZ pede: nunca registre pacotes no canal do DMZ). */
public final class KiControlNetwork {
    /**
     * Versao do protocolo = versao do mod: jars diferentes nao entram juntos (antes o "10" deixava um amigo com
     * jar antigo entrar, e as lutas dele seguiam outro roteiro).
     */
    private static final String PROTOCOL = protocol();

    private static String protocol() {
        try {
            return net.minecraftforge.fml.ModList.get().getModContainerById(KiControlMod.MODID)
                    .map(c -> c.getModInfo().getVersion().toString()).orElse("11");
        } catch (Throwable t) {
            return "11";
        }
    }

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(KiControlMod.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private KiControlNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(ToggleSealC2S.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleSealC2S::encode)
                .decoder(ToggleSealC2S::decode)
                .consumerMainThread(ToggleSealC2S::handle)
                .add();
        CHANNEL.messageBuilder(SealStateS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SealStateS2C::encode)
                .decoder(SealStateS2C::decode)
                .consumerMainThread(SealStateS2C::handle)
                .add();
        CHANNEL.messageBuilder(SealAnimS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SealAnimS2C::encode)
                .decoder(SealAnimS2C::decode)
                .consumerMainThread(SealAnimS2C::handle)
                .add();
        CHANNEL.messageBuilder(EyeStateC2S.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(EyeStateC2S::encode)
                .decoder(EyeStateC2S::decode)
                .consumerMainThread(EyeStateC2S::handle)
                .add();
        CHANNEL.messageBuilder(EyeMarkS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(EyeMarkS2C::encode)
                .decoder(EyeMarkS2C::decode)
                .consumerMainThread(EyeMarkS2C::handle)
                .add();
        CHANNEL.messageBuilder(BubblesHudS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BubblesHudS2C::encode)
                .decoder(BubblesHudS2C::decode)
                .consumerMainThread(BubblesHudS2C::handle)
                .add();
        CHANNEL.messageBuilder(FormSceneS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FormSceneS2C::encode)
                .decoder(FormSceneS2C::decode)
                .consumerMainThread(FormSceneS2C::handle)
                .add();
        CHANNEL.messageBuilder(FormSceneSkipC2S.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(FormSceneSkipC2S::encode)
                .decoder(FormSceneSkipC2S::decode)
                .consumerMainThread(FormSceneSkipC2S::handle)
                .add();
        CHANNEL.messageBuilder(CombatFxS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CombatFxS2C::encode)
                .decoder(CombatFxS2C::decode)
                .consumerMainThread(CombatFxS2C::handle)
                .add();
        CHANNEL.messageBuilder(PrepHudS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PrepHudS2C::encode)
                .decoder(PrepHudS2C::decode)
                .consumerMainThread(PrepHudS2C::handle)
                .add();
        CHANNEL.messageBuilder(EncStateS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(EncStateS2C::encode)
                .decoder(EncStateS2C::decode)
                .consumerMainThread(EncStateS2C::handle)
                .add();
        CHANNEL.messageBuilder(EncEventS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(EncEventS2C::encode)
                .decoder(EncEventS2C::decode)
                .consumerMainThread(EncEventS2C::handle)
                .add();
        CHANNEL.messageBuilder(EncInputC2S.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(EncInputC2S::encode)
                .decoder(EncInputC2S::decode)
                .consumerMainThread(EncInputC2S::handle)
                .add();
        CHANNEL.messageBuilder(EncMashC2S.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(EncMashC2S::encode)
                .decoder(EncMashC2S::decode)
                .consumerMainThread(EncMashC2S::handle)
                .add();
        CHANNEL.messageBuilder(ComboHitS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ComboHitS2C::encode)
                .decoder(ComboHitS2C::decode)
                .consumerMainThread(ComboHitS2C::handle)
                .add();
        CHANNEL.messageBuilder(TrainBlastS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TrainBlastS2C::encode)
                .decoder(TrainBlastS2C::decode)
                .consumerMainThread(TrainBlastS2C::handle)
                .add();
        CHANNEL.messageBuilder(AgeS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AgeS2C::encode)
                .decoder(AgeS2C::decode)
                .consumerMainThread(AgeS2C::handle)
                .add();
        // 5.3: HUD dos treinos da historia
        CHANNEL.messageBuilder(TrialHudS2C.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TrialHudS2C::encode)
                .decoder(TrialHudS2C::decode)
                .consumerMainThread(TrialHudS2C::handle)
                .add();
    }
}
