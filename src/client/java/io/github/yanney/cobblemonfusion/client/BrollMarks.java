package io.github.yanney.cobblemonfusion.client;

import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import io.github.yanney.cobblemonfusion.network.NoticePayload;
import io.github.yanney.cobblemonfusion.network.ScenePayload;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.function.BiConsumer;

/** Annonce les grands moments de la partie au mod B-roll, qui les marque pour le montage. Sans lui, il ne se passe rien. */
final class BrollMarks {
    private BrollMarks() {}

    static void scene(ScenePayload scene) {
        switch (scene.kind()) {
            case ScenePayload.SIGN, ScenePayload.HALL -> mark(scene.title(), true);
            case ScenePayload.BOSS -> mark(scene.title().getString() + " " + scene.subtitle().getString(), true);
            case ScenePayload.VERSUS -> mark(scene.subtitle(), false);
            default -> {}
        }
    }

    /** Une fusion sort d'un bloc : seule la légendaire se marque ici, le B-roll reconnaît déjà les shiny et les captures. */
    static void reveal(FusionRevealPayload card) {
        if (card.rarity() == FusionRevealPayload.LEGENDARY) {
            mark(Component.translatable("broll.cobblemonfusion.legendary", card.fusionName()), true);
        }
    }

    static void notice(NoticePayload notice) {
        switch (key(notice.text())) {
            case "notice.cobblemonfusion.reward" -> mark(notice.text(), false);
            case "notice.cobblemonfusion.captured" -> {
                // Ses propres captures ont déjà leur repère.
                if (!notice.player().equals(Minecraft.getInstance().getUser().getName())) markPlayer(notice);
            }
            case "notice.cobblemonfusion.absorbed", "notice.cobblemonfusion.boss", "notice.cobblemonfusion.found" -> markPlayer(notice);
            default -> {}
        }
    }

    private static void markPlayer(NoticePayload notice) {
        mark(notice.player() + " " + notice.text().getString(), false);
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    private static void mark(Component name, boolean big) {
        mark(name.getString(), big);
    }

    @SuppressWarnings("unchecked")
    private static void mark(String name, boolean big) {
        if (FabricLoader.getInstance().getObjectShare().get("brollstudio:moment") instanceof BiConsumer<?, ?> moment) {
            ((BiConsumer<String, Boolean>) moment).accept(name, big);
        }
    }
}
