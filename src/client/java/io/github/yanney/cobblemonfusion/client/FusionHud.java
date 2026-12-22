package io.github.yanney.cobblemonfusion.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.gui.summary.widgets.ModelWidget;
import io.github.yanney.cobblemonfusion.client.FairGui.Sprite;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import io.github.yanney.cobblemonfusion.network.HudPayload;
import io.github.yanney.cobblemonfusion.network.ScenePayload;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Ce qui s'affiche par-dessus le jeu pendant une partie, sans panneau :
 * <ul>
 *   <li>en bas à droite, l'heure, puis la tête de chaque joueur et ses fusions trouvées (et ses boss, avec Tab) ;</li>
 *   <li>à droite, « tête + corps = fusion » quand une fusion sort d'un bloc, sous les notifications ;</li>
 *   <li>en haut, la barre du boss fusion quand on est près de lui.</li>
 * </ul>
 * La touche H cache tout. En jeu, ni bois ni cadre : la fête foraine est réservée aux menus.
 */
final class FusionHud {
    private static final int MAX_ROWS = 4;
    private static final int CARD_W = 158, PORTRAIT = 36;
    private static final int SLIDE_IN = 6, HOLD = 90, HOLD_FAST = 45, SLIDE_OUT = 8;
    private static final int RED_TEAM = 0xFFFF8A7A, BLUE_TEAM = 0xFF9AC8FF, PURPLE = 0xFFE6A8FF;

    private static long ticks;
    private static FusionRevealPayload card;
    private static long cardStart;
    private static ModelWidget fusionModel;
    /** Arrivée de la barre de boss (0 : pas de boss), dernière image, jauge affichée et trace de ce qui vient d'être perdu. */
    private static long bossSince, bossLast;
    private static float bossHealth, bossGhost;

    private FusionHud() {}

    static void tick() {
        ticks++;
        // Une carte cachée par un combat ou une scène attend son tour.
        if (covered()) {
            cardStart++;
            return;
        }
        if (card != null && ticks - cardStart > cardLength()) card = null;
        if (card == null && !ClientGameState.CARDS.isEmpty()) {
            card = ClientGameState.CARDS.pollFirst();
            cardStart = ticks;
            fusionModel = FusionModels.create(card.head(), card.aspects(), 56, 56, 1.2f);
        }
    }

    /** En combat, l'interface de Cobblemon prend toute la place ; pendant une scène, il n'y a qu'elle. */
    private static boolean covered() {
        return Scenes.playing() || CobblemonClient.INSTANCE.getBattle() != null;
    }

    private static int cardLength() {
        // Plusieurs fusions en attente : chaque carte reste moins longtemps.
        return SLIDE_IN + (ClientGameState.CARDS.isEmpty() ? HOLD : HOLD_FAST) + SLIDE_OUT;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || !ClientGameState.hudVisible || covered()) return;
        Notices.render(g, mc.font);
        HudPayload hud = ClientGameState.hud;
        if (hud == null) {
            bossSince = 0;
        } else {
            renderBoss(g, mc.font, hud);
            renderPlayers(g, mc, hud, mc.options.keyPlayerList.isDown());
        }
        if (card != null) renderCard(g, mc.font, delta.getGameTimeDeltaPartialTick(false));
    }

    // ---------------------------------------------------------------- joueurs

    /** L'heure, la tête et les fusions de chacun, et ses boss quand on demande les détails. */
    private static void renderPlayers(GuiGraphics g, Minecraft mc, HudPayload hud, boolean details) {
        Font font = mc.font;
        List<HudPayload.Row> rows = hud.rows().subList(0, Math.min(hud.rows().size(), MAX_ROWS));
        String me = mc.player.getGameProfile().getName();
        int w = 0;
        for (HudPayload.Row r : rows) w = Math.max(w, font.width(String.valueOf(r.fusions())));
        int right = g.guiWidth() - 6, x = right - w, y = g.guiHeight() - 4 - 13 * rows.size();
        for (int i = 0; i < rows.size(); i++) {
            HudPayload.Row r = rows.get(i);
            int ry = y + i * 13;
            // En 2 contre 2, la couleur dit l'équipe ; sinon le jaune, c'est moi.
            int color = r.side() == 0 ? RED_TEAM : r.side() == 1 ? BLUE_TEAM : r.name().equals(me) ? FairGui.YELLOW : FairGui.CREAM;
            FairGui.text(g, font, String.valueOf(r.fusions()), x, ry + 2, color);
            FairGui.sprite(g, Sprite.FUSION, x - 12, ry + 2);
            FairGui.face(g, r.name(), x - 25, ry, 1);
            if (details) {
                String n = String.valueOf(r.bosses());
                FairGui.text(g, font, n, x - 31 - font.width(n), ry + 2, color);
                FairGui.sprite(g, Sprite.STAR, x - 42 - font.width(n), ry + 1);
            }
        }
        boolean duel = hud.nextEvent() == HudPayload.EVENT_DUEL_NOW;
        String time = duel ? I18n.get("hud.cobblemonfusion.duel") : HudPayload.clock(hud.secondsLeft());
        FairGui.text(g, font, time, right - font.width(time), y - 11,
                duel ? FairGui.YELLOW : hud.secondsLeft() <= 60 ? FairGui.RED : FairGui.CREAM);
        // Le mini-duel approche : on a une minute pour préparer son équipe.
        if (hud.nextEvent() == HudPayload.EVENT_DUEL && hud.eventIn() <= 60) {
            String in = I18n.get("hud.cobblemonfusion.duel") + " " + HudPayload.clock(hud.eventIn());
            FairGui.text(g, font, in, right - font.width(in), y - 24, FairGui.YELLOW);
        }
    }

    // ---------------------------------------------------------------- barre de boss

    /** Portrait rond, nom, niveau et jauge en gélule, en haut au centre ; elle descend quand le boss arrive. */
    private static void renderBoss(GuiGraphics g, Font font, HudPayload hud) {
        if (hud.boss().isEmpty()) {
            bossSince = 0;
            return;
        }
        HudPayload.Boss boss = hud.boss().get();
        long now = Util.getMillis();
        float health = boss.health() / 1000f;
        if (bossSince == 0) {
            bossSince = now;
            bossHealth = bossGhost = 0;
        }
        float t = (now - bossSince) / 1000f, step = Math.min(.1f, (now - bossLast) / 1000f);
        bossLast = now;
        // La jauge se remplit à l'arrivée, puis suit les PV ; la partie perdue s'efface plus lentement.
        if (t > .3f) bossHealth = Mth.approach(bossHealth, health, step * 1.6f);
        bossGhost = Math.max(bossHealth, bossGhost - step * .35f);
        int x = g.guiWidth() / 2 - 84, y = Math.round(-44 + 50 * Scenes.overshoot(t / .42f));
        ScenePayload.Mon mon = boss.mon();
        FairGui.gauge(g, x + 30, y + 17, 138, 9, bossHealth, bossGhost, 0xFFD07AF0, 0xFF9A3FD0, 0xFF64208F);
        portrait(g, mon, x, y, mon.shiny() ? 0xFFFFD45A : FairGui.CREAM);
        String level = String.valueOf(mon.level());
        FairGui.text(g, font, font.plainSubstrByWidth(mon.name().getString(), 120 - font.width(level)), x + 40, y + 6, FairGui.CREAM);
        FairGui.text(g, font, level, x + 166 - font.width(level), y + 6, FairGui.YELLOW);
        if (mon.shiny()) FairGui.sprite(g, Sprite.SPARKLE, x + 27, y - 4);
    }

    private static void portrait(GuiGraphics g, ScenePayload.Mon mon, int x, int y, int ring) {
        FairGui.round(g, x, y, PORTRAIT, PORTRAIT, 10, FairGui.INK);
        FairGui.round(g, x + 1, y + 1, PORTRAIT - 2, PORTRAIT - 2, 9, ring);
        PokeArt.of(mon).head(g, x + 2, y + 2, 8);
    }

    // ---------------------------------------------------------------- carte de fusion

    /** Les deux Pokémon de départ, la fusion en 3D et son nom, sans cadre ; la couleur du nom dit la rareté. */
    private static void renderCard(GuiGraphics g, Font font, float partial) {
        float age = ticks - cardStart + partial, length = cardLength();
        // Glisse depuis la droite, reste, repart vers la droite.
        float slide = 0;
        if (age < SLIDE_IN) slide = 1 - easeOut(age / SLIDE_IN);
        else if (age > length - SLIDE_OUT) slide = 1 - easeOut((length - age) / SLIDE_OUT);
        int x = g.guiWidth() - CARD_W - 4 + Math.round(slide * (CARD_W + 8));
        int y = g.guiHeight() * 18 / 100 + Notices.height();
        int color = switch (card.rarity()) {
            case FusionRevealPayload.BOSS -> FairGui.RED;
            case FusionRevealPayload.LEGENDARY -> PURPLE;
            case FusionRevealPayload.SHINY -> FairGui.YELLOW;
            default -> FairGui.CREAM;
        };
        int mid = y + 10;
        portrait(g, FusionModels.mon(card.head()), x, mid, FairGui.CREAM);
        FairGui.centered(g, font, "+", x + 43, mid + 14, FairGui.CREAM);
        portrait(g, FusionModels.mon(card.body()), x + 50, mid, FairGui.CREAM);
        FairGui.centered(g, font, "=", x + 94, mid + 14, FairGui.CREAM);
        if (!FusionModels.draw(fusionModel, g, x + 100, y + 6, ticks + partial, partial)) {
            FairGui.centered(g, font, "?", x + 128, mid + 14, color);
        }
        String name = font.plainSubstrByWidth(card.fusionName(), CARD_W - 22);
        int nx = x + CARD_W - 2 - font.width(name), ny = mid + PORTRAIT + 8;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        FairGui.text(g, font, name, nx, ny, color);
        if (card.rarity() == FusionRevealPayload.SHINY || card.rarity() == FusionRevealPayload.LEGENDARY) {
            FairGui.sprite(g, Sprite.SPARKLE, x + CARD_W - 13, y - 2);
        }
        g.renderItem(blockIcon(card.block()), nx - 19, ny - 4);
        g.pose().popPose();
    }

    static ItemStack blockIcon(String blockId) {
        ResourceLocation rl = ResourceLocation.tryParse(blockId);
        if (rl == null || blockId.isEmpty()) return new ItemStack(Items.NETHER_STAR);
        var item = BuiltInRegistries.BLOCK.getOptional(rl).map(b -> b.asItem()).orElse(Items.AIR);
        return item == Items.AIR ? new ItemStack(Items.NETHER_STAR) : new ItemStack(item);
    }

    private static float easeOut(float t) {
        t = 1 - Mth.clamp(t, 0, 1);
        return 1 - t * t * t;
    }
}
