package io.github.yanney.cobblemonfusion.client;

import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import io.github.yanney.cobblemonfusion.network.HudPayload;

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
    /** Tableau affiché ou caché (touche H). */
    static boolean hudVisible = true;
    /** Cartes « nouvelle fusion » en attente d'affichage. */
    static final Deque<FusionRevealPayload> CARDS = new ArrayDeque<>();
    /** Fusiodex : une entrée par type de bloc découvert pendant la partie, dans l'ordre de découverte. */
    static final Map<String, FusionRevealPayload> DEX = new LinkedHashMap<>();
    private static int gameId;

    private ClientGameState() {}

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
    }
}
