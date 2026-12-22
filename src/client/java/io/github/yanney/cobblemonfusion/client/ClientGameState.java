package io.github.yanney.cobblemonfusion.client;

import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import io.github.yanney.cobblemonfusion.network.HudPayload;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ce que le client sait de la partie : dernier tableau reçu, cartes à afficher, Fusiodex des blocs. */
public final class ClientGameState {
    /** Dernier tableau reçu (null : pas de partie). */
    static HudPayload hud;
    /** Ce fichier existe quand le tableau est caché : le choix de la touche H reste d'un lancement à l'autre. */
    private static final Path HUD_HIDDEN = FabricLoader.getInstance().getConfigDir().resolve("cobblemonfusion-tableau-cache");
    /** Tableau affiché ou caché (touche H). */
    static boolean hudVisible = !Files.exists(HUD_HIDDEN);
    /** Cartes « nouvelle fusion » en attente d'affichage. */
    static final Deque<FusionRevealPayload> CARDS = new ArrayDeque<>();
    /** Fusiodex : une entrée par type de bloc découvert pendant la partie, dans l'ordre de découverte. */
    static final Map<String, FusionRevealPayload> DEX = new LinkedHashMap<>();
    private static int gameId;

    private ClientGameState() {}

    static void toggleHud() {
        hudVisible = !hudVisible;
        try {
            if (hudVisible) Files.deleteIfExists(HUD_HIDDEN);
            else if (!Files.exists(HUD_HIDDEN)) Files.createFile(HUD_HIDDEN);
        } catch (IOException e) {
            CobblemonFusion.LOGGER.warn("Choix d'affichage du tableau non enregistré", e);
        }
    }

    static void onHud(HudPayload payload) {
        if (!payload.running()) {
            hud = null;
            return;
        }
        newGame(payload.gameId());
        hud = payload;
    }

    static void onReveal(FusionRevealPayload payload) {
        newGame(payload.gameId());
        // Trop de cartes d'un coup (on casse vite) : on garde les plus récentes.
        while (CARDS.size() >= 4) CARDS.pollFirst();
        CARDS.addLast(payload);
        if (payload.rarity() == FusionRevealPayload.BOSS || payload.block().isEmpty()) return;
        FusionRevealPayload old = DEX.get(payload.block());
        // Un shiny ou un légendaire du même bloc remplace l'entrée simple (plus joli dans le Fusiodex).
        if (old == null || payload.rarity() > old.rarity()) DEX.put(payload.block(), payload);
    }

    /** Une nouvelle partie commence : on vide le Fusiodex de la précédente. */
    private static void newGame(int id) {
        if (id == gameId) return;
        gameId = id;
        DEX.clear();
        CARDS.clear();
    }

    static List<FusionRevealPayload> dexEntries() {
        return new ArrayList<>(DEX.values());
    }

    static void disconnect() {
        hud = null;
        CARDS.clear();
        Scenes.clear();
        Notices.clear();
        PokeArt.clear();
    }
}
