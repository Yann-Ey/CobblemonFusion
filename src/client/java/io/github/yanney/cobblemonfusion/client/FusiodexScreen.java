package io.github.yanney.cobblemonfusion.client;

import com.cobblemon.mod.common.client.gui.summary.widgets.ModelWidget;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Fusiodex (touche J) : chaque type de bloc dont on a sorti la fusion pendant la partie, avec sa fusion en 3D.
 * Pratique en tournage pour montrer « la terre donne tel Pokémon, la pierre tel autre ».
 */
final class FusiodexScreen extends Screen {
    private static final int W = 250, H = 170;
    private static final int COLS = 6, ROWS = 7, CELL = 18;

    private final List<FusionRevealPayload> entries;
    private int selected;
    private int page;
    private int left, top;
    private ModelWidget model;
    private int modelFor = -1;
    private float time;

    FusiodexScreen() {
        super(Component.translatable("dex.cobblemonfusion.title"));
        entries = ClientGameState.dexEntries();
        selected = entries.isEmpty() ? -1 : entries.size() - 1;
        page = selected < 0 ? 0 : selected / (COLS * ROWS);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        time += partialTick;
        int x = left, y = top;
        FairGui.shadow(g, x, y, W, H);
        FairGui.board(g, x, y, W, H, false);
        FairGui.board(g, x, y, W, 18, true);
        FairGui.sprite(g, FairGui.Sprite.MASCOT, x + 4, y - 14);
        Component title = Component.translatable("dex.cobblemonfusion.header", entries.size());
        FairGui.text(g, font, title.getString(), x + 28, y + 5, FairGui.YELLOW);

        // Grille des blocs découverts.
        int gx = x + 8, gy = y + 22;
        FusionRevealPayload hovered = null;
        int perPage = COLS * ROWS;
        for (int i = 0; i < perPage; i++) {
            int index = page * perPage + i;
            int sx = gx + (i % COLS) * CELL, sy = gy + (i / COLS) * CELL;
            g.fill(sx, sy, sx + CELL, sy + CELL, FairGui.INK);
            g.fill(sx + 1, sy + 1, sx + CELL - 1, sy + CELL - 1,
                    index == selected ? FairGui.YELLOW : index < entries.size() ? FairGui.PAPER : FairGui.PAPER_OFF);
            if (index >= entries.size()) continue;
            FusionRevealPayload e = entries.get(index);
            g.renderItem(FusionHud.blockIcon(e.block()), sx + 1, sy + 1);
            if (e.rarity() == FusionRevealPayload.SHINY) g.fill(sx + 13, sy + 2, sx + 16, sy + 5, 0xFFFFD040);
            if (e.rarity() == FusionRevealPayload.LEGENDARY) g.fill(sx + 13, sy + 2, sx + 16, sy + 5, 0xFFC060FF);
            if (mouseX >= sx && mouseX < sx + CELL && mouseY >= sy && mouseY < sy + CELL) hovered = e;
        }
        int pages = Math.max(1, (entries.size() + perPage - 1) / perPage);
        if (pages > 1) {
            String p = (page + 1) + "/" + pages;
            FairGui.centered(g, font, p, gx + COLS * CELL / 2, gy + ROWS * CELL + 4, FairGui.CREAM);
        }

        // Fiche de la fusion choisie.
        int px = x + 124, py = y + 22, pw = W - 132, ph = 94;
        FairGui.paper(g, px, py, pw, H - 30, FairGui.PAPER, FairGui.PAPER_DARK);
        FairGui.pin(g, px + pw / 2 - 2, py - 1, 0xFFD8443A);
        if (selected < 0) {
            List<net.minecraft.util.FormattedCharSequence> lines =
                    font.split(Component.translatable("dex.cobblemonfusion.empty"), pw - 8);
            int ly = py + ph / 2 - lines.size() * 5;
            for (var line : lines) {
                g.drawString(font, line, px + (pw - font.width(line)) / 2, ly, FairGui.PAPER_INK, false);
                ly += 10;
            }
            return;
        }
        FusionRevealPayload e = entries.get(selected);
        if (modelFor != selected) {
            model = FusionModels.create(e.head(), e.aspects(), pw - 4, ph - 4, 1.8f);
            modelFor = selected;
        }
        if (!FusionModels.draw(model, g, px + 2, py + 2, time, partialTick)) {
            g.drawString(font, "?", px + pw / 2 - 3, py + ph / 2 - 4, FairGui.PAPER_INK, false);
        }
        int ty = py + ph + 4;
        int nameColor = e.rarity() == FusionRevealPayload.SHINY ? 0xFFB07800
                : e.rarity() == FusionRevealPayload.LEGENDARY ? 0xFF7A20B0 : FairGui.PAPER_VALUE;
        String name = font.plainSubstrByWidth(e.fusionName(), pw);
        g.drawString(font, name, px + (pw - font.width(name)) / 2, ty, nameColor, false);
        line(g, Component.translatable("dex.cobblemonfusion.head", FusionModels.speciesName(e.head())), px, ty + 11, pw);
        line(g, Component.translatable("dex.cobblemonfusion.body", FusionModels.speciesName(e.body())), px, ty + 21, pw);
        line(g, Component.translatable("dex.cobblemonfusion.block", FusionHud.blockIcon(e.block()).getHoverName()), px, ty + 31, pw);

        if (hovered != null) {
            FairGui.tooltip(g, font, Component.literal(hovered.fusionName()), FusionHud.blockIcon(hovered.block()).getHoverName(), mouseX, mouseY);
        }
    }

    private void line(GuiGraphics g, Component text, int x, int y, int w) {
        String s = font.plainSubstrByWidth(text.getString(), w - 10);
        g.drawString(font, s, x + 5, y, FairGui.PAPER_INK, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int gx = left + 8, gy = top + 22;
        int col = (int) Math.floor((mouseX - gx) / CELL), row = (int) Math.floor((mouseY - gy) / CELL);
        if (col >= 0 && col < COLS && row >= 0 && row < ROWS) {
            int index = page * COLS * ROWS + row * COLS + col;
            if (index < entries.size()) {
                selected = index;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int pages = Math.max(1, (entries.size() + COLS * ROWS - 1) / (COLS * ROWS));
        page = Math.floorMod(page - (int) Math.signum(scrollY), pages);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (CobblemonFusionClient.DEX_KEY.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
