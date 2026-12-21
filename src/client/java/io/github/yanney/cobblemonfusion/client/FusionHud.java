package io.github.yanney.cobblemonfusion.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.gui.summary.widgets.ModelWidget;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import io.github.yanney.cobblemonfusion.network.HudPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Ce qui s'affiche par-dessus le jeu pendant une partie :
 * <ul>
 *   <li>en bas à droite, le tableau de partie (temps, fusions et boss de chaque joueur, prochain événement) ;</li>
 *   <li>à droite, au-dessus du tableau, la carte « tête + corps = fusion » avec les vrais modèles 3D, quand une fusion sort d'un bloc.</li>
 * </ul>
 * Style « infobulle Minecraft » (fond sombre, liseré violet) pour rester lisible sans cacher le jeu.
 */
final class FusionHud {
    private static final int CARD_W = 196, CARD_H = 82;
    private static final int SLIDE_IN = 6, HOLD = 90, HOLD_FAST = 45, SLIDE_OUT = 8;

    private static long ticks;
    private static FusionRevealPayload card;
    private static long cardStart;
    private static ModelWidget headModel, bodyModel, fusionModel;

    private FusionHud() {}

    static void tick() {
        ticks++;
        if (card != null && ticks - cardStart > cardLength()) card = null;
        if (card == null && !ClientGameState.CARDS.isEmpty()) showCard(ClientGameState.CARDS.pollFirst());
    }

    private static int cardLength() {
        // Plusieurs fusions en attente : chaque carte reste moins longtemps.
        return SLIDE_IN + (ClientGameState.CARDS.isEmpty() ? HOLD : HOLD_FAST) + SLIDE_OUT;
    }

    private static void showCard(FusionRevealPayload next) {
        card = next;
        cardStart = ticks;
        headModel = FusionModels.create(next.head(), null, 46, 44, 0.75f);
        bodyModel = FusionModels.create(next.body(), null, 46, 44, 0.75f);
        fusionModel = FusionModels.create(next.head(), next.aspects(), 76, 44, 0.85f);
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        float partial = delta.getGameTimeDeltaPartialTick(false);
        boardTop = Integer.MAX_VALUE;
        // En combat, Cobblemon affiche son journal au même endroit : on lui laisse la place.
        boolean inBattle = CobblemonClient.INSTANCE.getBattle() != null;
        if (!inBattle && ClientGameState.hudVisible && ClientGameState.hud != null) renderBoard(g, mc, ClientGameState.hud);
        if (card != null) renderCard(g, mc, partial);
    }

    // ---------------------------------------------------------------- tableau de partie

    /** Haut du tableau de partie (la carte de fusion se place au-dessus). */
    private static int boardTop;

    private static void renderBoard(GuiGraphics g, Minecraft mc, HudPayload hud) {
        Font font = mc.font;
        // En bas à droite, à côté de la barre d'objets : en haut à gauche il y a l'équipe Cobblemon, au centre la
        // barre de boss du chrono, en haut à droite les notifications Minecraft (recettes, progrès, tutoriel).
        int w = 118;
        int rows = Math.min(hud.rows().size(), 6);
        int h = 14 + rows * 10 + 14;
        int x = g.guiWidth() - w - 4;
        int y = g.guiHeight() - h - 4;
        boardTop = y;
        tooltipBox(g, x, y, w, h, 0x50A040FF, 0x506020A0);
        g.drawString(font, Component.literal("FUSION").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), x + 4, y + 4, 0xFFFFFFFF);
        String time = clock(hud.secondsLeft());
        int timeColor = hud.secondsLeft() <= 60 ? 0xFFFF5555 : 0xFFFFFFFF;
        g.drawString(font, "⌚ " + time, x + w - 4 - font.width("⌚ " + time), y + 4, timeColor);
        g.fill(x + 3, y + 13, x + w - 3, y + 14, 0x40FFFFFF);
        String me = mc.player.getGameProfile().getName();
        int ry = y + 16;
        for (int i = 0; i < rows; i++) {
            HudPayload.Row r = hud.rows().get(i);
            if (r.name().equals(me)) g.fill(x + 2, ry - 1, x + w - 2, ry + 9, 0x30FFFFFF);
            int sideColor = r.side() == 0 ? 0xFFFF5555 : r.side() == 1 ? 0xFF5599FF : 0xFFC080FF;
            g.fill(x + 4, ry, x + 7, ry + 8, sideColor);
            String name = font.plainSubstrByWidth(r.name(), 56);
            g.drawString(font, name, x + 10, ry, 0xFFFFFFFF);
            String stats = "◆" + r.fusions() + (r.bosses() > 0 ? " ★" + r.bosses() : "");
            Component statsC = Component.literal("◆" + r.fusions()).withStyle(ChatFormatting.LIGHT_PURPLE)
                    .append(r.bosses() > 0 ? Component.literal(" ★" + r.bosses()).withStyle(ChatFormatting.GOLD) : Component.empty());
            g.drawString(font, statsC, x + w - 4 - font.width(stats), ry, 0xFFFFFFFF);
            ry += 10;
        }
        g.fill(x + 3, ry + 1, x + w - 3, ry + 2, 0x40FFFFFF);
        Component event = switch (hud.nextEvent()) {
            case HudPayload.EVENT_DUEL -> Component.translatable("hud.cobblemonfusion.duel_in", clock(hud.eventIn()))
                    .withStyle(ChatFormatting.GOLD);
            case HudPayload.EVENT_DUEL_NOW -> Component.translatable("hud.cobblemonfusion.duel_now")
                    .withStyle((ticks / 10) % 2 == 0 ? ChatFormatting.GOLD : ChatFormatting.YELLOW);
            case HudPayload.EVENT_ARENA -> Component.translatable("hud.cobblemonfusion.arena_in", clock(hud.eventIn()))
                    .withStyle(hud.eventIn() <= 60 ? ChatFormatting.RED : ChatFormatting.AQUA);
            default -> Component.empty();
        };
        g.drawString(font, event, x + 4, ry + 4, 0xFFFFFFFF);
    }

    // ---------------------------------------------------------------- carte de fusion

    private static void renderCard(GuiGraphics g, Minecraft mc, float partial) {
        Font font = mc.font;
        float age = ticks - cardStart + partial;
        float length = cardLength();
        // Glisse depuis la droite, reste, repart vers la droite.
        float slide;
        if (age < SLIDE_IN) slide = 1f - easeOut(age / SLIDE_IN);
        else if (age > length - SLIDE_OUT) slide = easeIn((age - (length - SLIDE_OUT)) / SLIDE_OUT);
        else slide = 0f;
        int sw = g.guiWidth(), sh = g.guiHeight();
        int x = sw - CARD_W - 4 + Math.round(slide * (CARD_W + 8));
        int y = Math.max(4, Math.min(sh / 2 - CARD_H / 2, boardTop - CARD_H - 6));

        int[] border = borderColors(card.rarity(), age);
        tooltipBox(g, x, y, CARD_W, CARD_H, border[0], border[1]);
        if (card.rarity() == FusionRevealPayload.SHINY || card.rarity() == FusionRevealPayload.LEGENDARY) sparkles(g, x, y, age);

        // En-tête : titre selon la rareté, et l'icône du bloc d'origine.
        Component title = switch (card.rarity()) {
            case FusionRevealPayload.BOSS -> Component.translatable("card.cobblemonfusion.boss").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            case FusionRevealPayload.LEGENDARY -> Component.translatable("card.cobblemonfusion.legendary").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
            case FusionRevealPayload.SHINY -> Component.translatable("card.cobblemonfusion.shiny").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
            default -> card.firstTime()
                    ? Component.translatable("card.cobblemonfusion.new").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                    : Component.translatable("card.cobblemonfusion.fusion").withStyle(ChatFormatting.LIGHT_PURPLE);
        };
        g.drawString(font, title, x + 5, y + 5, 0xFFFFFFFF);
        ItemStack icon = blockIcon(card.block());
        g.renderItem(icon, x + CARD_W - 20, y + 2);

        // Tête + corps = fusion, en 3D.
        float time = ticks + partial;
        int my = y + 19;
        boolean ok = FusionModels.draw(headModel, g, x + 3, my - 6, time, partial);
        if (!ok) centered(g, font, FusionModels.speciesName(card.head()), x + 26, my + 14, 0xFFDDDDDD);
        g.drawString(font, "+", x + 50, my + 14, 0xFFFFFFFF);
        ok = FusionModels.draw(bodyModel, g, x + 57, my - 6, time, partial);
        if (!ok) centered(g, font, FusionModels.speciesName(card.body()), x + 80, my + 14, 0xFFDDDDDD);
        g.drawString(font, "=", x + 105, my + 14, 0xFFFFFFFF);
        if (!FusionModels.draw(fusionModel, g, x + 114, my - 6, time, partial)) {
            g.drawString(font, "?", x + 149, my + 14, 0xFFC080FF);
        }

        // Noms : espèces sous leurs modèles (en petit), fusion en grand en bas.
        small(g, font, FusionModels.speciesName(card.head()), x + 26, my + 39);
        small(g, font, FusionModels.speciesName(card.body()), x + 80, my + 39);
        int nameColor = switch (card.rarity()) {
            case FusionRevealPayload.BOSS -> 0xFFFF5555;
            case FusionRevealPayload.LEGENDARY -> 0xFFD080FF;
            case FusionRevealPayload.SHINY -> 0xFFFFD040;
            default -> 0xFFFFFFFF;
        };
        String name = font.plainSubstrByWidth(card.fusionName(), CARD_W - 10);
        g.drawString(font, name, x + (CARD_W - font.width(name)) / 2, y + CARD_H - 12, nameColor);
    }

    private static int[] borderColors(int rarity, float age) {
        return switch (rarity) {
            case FusionRevealPayload.BOSS -> new int[]{0xF0FF3030, 0xF0801010};
            case FusionRevealPayload.SHINY -> new int[]{0xF0FFE070, 0xF0C08010};
            case FusionRevealPayload.LEGENDARY -> {
                // Liseré qui ondule entre le violet et le rose.
                float t = (Mth.sin(age * 0.25f) + 1f) / 2f;
                int top = lerpColor(0xFFB040FF, 0xFFFF60D0, t);
                yield new int[]{top, lerpColor(0xFF5010A0, 0xFF9020A0, t)};
            }
            default -> new int[]{0x90A040FF, 0x906020A0};
        };
    }

    /** Petites étoiles pixel qui clignotent autour de la carte (shiny et légendaire). */
    private static void sparkles(GuiGraphics g, int x, int y, float age) {
        int seed = (int) (age / 3);
        for (int i = 0; i < 6; i++) {
            int h = (seed * 31 + i * 97) * 2654435;
            int px = x + Math.floorMod(h, CARD_W);
            int py = y + (i % 2 == 0 ? -2 : CARD_H + 1) + Math.floorMod(h >> 8, 3) - 1;
            int c = card.rarity() == FusionRevealPayload.SHINY ? 0xFFFFF0A0 : 0xFFF0C0FF;
            g.fill(px, py - 1, px + 1, py + 2, c);
            g.fill(px - 1, py, px + 2, py + 1, c);
        }
    }

    // ---------------------------------------------------------------- outils de dessin

    /** Fond d'infobulle Minecraft : rectangle sombre et liseré dégradé. */
    static void tooltipBox(GuiGraphics g, int x, int y, int w, int h, int borderTop, int borderBottom) {
        int bg = 0xE0100010;
        g.fill(x + 1, y, x + w - 1, y + 1, bg);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, bg);
        g.fill(x, y + 1, x + w, y + h - 1, bg);
        g.fillGradient(x + 1, y + 1, x + 2, y + h - 1, borderTop, borderBottom);
        g.fillGradient(x + w - 2, y + 1, x + w - 1, y + h - 1, borderTop, borderBottom);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, borderTop);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, borderBottom);
    }

    static ItemStack blockIcon(String blockId) {
        ResourceLocation rl = ResourceLocation.tryParse(blockId);
        if (rl == null || blockId.isEmpty()) return new ItemStack(Items.NETHER_STAR);
        var item = BuiltInRegistries.BLOCK.getOptional(rl).map(b -> b.asItem()).orElse(Items.AIR);
        return item == Items.AIR ? new ItemStack(Items.NETHER_STAR) : new ItemStack(item);
    }

    private static void centered(GuiGraphics g, Font font, Component text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color);
    }

    /** Texte à demi-taille, centré. */
    private static void small(GuiGraphics g, Font font, Component text, int cx, int y) {
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(0.5f, 0.5f, 1f);
        String s = font.plainSubstrByWidth(text.getString(), 80);
        g.drawString(font, s, -font.width(s) / 2, 0, 0xFFBBBBBB);
        g.pose().popPose();
    }

    static String clock(int seconds) {
        seconds = Math.max(0, seconds);
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0f, 1f);
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    private static float easeIn(float t) {
        t = Mth.clamp(t, 0f, 1f);
        return t * t * t;
    }

    private static int lerpColor(int a, int b, float t) {
        int r = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int ca = (a >>> shift) & 0xFF, cb = (b >>> shift) & 0xFF;
            r |= (Math.round(ca + (cb - ca) * t) & 0xFF) << shift;
        }
        return r;
    }
}
