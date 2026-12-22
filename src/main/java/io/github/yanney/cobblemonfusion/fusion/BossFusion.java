package io.github.yanney.cobblemonfusion.fusion;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleFaintedEvent;
import com.cobblemon.mod.common.api.events.pokeball.PokemonCatchRateEvent;
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent;
import com.cobblemon.mod.common.api.pokemon.stats.Stats;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.game.GameManager;
import io.github.yanney.cobblemonfusion.game.GameStats;
import io.github.yanney.cobblemonfusion.game.Show;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import io.github.yanney.cobblemonfusion.network.HudPayload;
import io.github.yanney.cobblemonfusion.network.NoticePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Boss fusion géant : un bloc rare fait apparaître une fusion de deux légendaires, énorme et de haut niveau.
 * Le battre donne une grosse récompense ; le capturer est très difficile mais il est alors « cheaté » (IV parfaits).
 */
public final class BossFusion {
    /** Marque posée dans les données persistantes du Pokémon boss. */
    public static final String TAG = "cobblemonfusion_boss";
    private static final double BAR_RANGE = 48;

    private record Boss(ServerLevel level, UUID entity, ServerBossEvent bar) {}

    private static final Map<UUID, Boss> BOSSES = new HashMap<>();

    private BossFusion() {}

    public static void register() {
        CobblemonEvents.POKEMON_CATCH_RATE.subscribe(Priority.NORMAL, (Consumer<PokemonCatchRateEvent>) BossFusion::onCatchRate);
        CobblemonEvents.BATTLE_FAINTED.subscribe(Priority.NORMAL, (Consumer<BattleFaintedEvent>) BossFusion::onFainted);
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL, (Consumer<PokemonCapturedEvent>) BossFusion::onCaptured);
    }

    public static boolean isBoss(Pokemon pokemon) {
        return pokemon != null && pokemon.getPersistentData().getBoolean(TAG);
    }

    public static PokemonEntity spawn(ServerLevel level, BlockPos pos, ServerPlayer player, Random random) {
        FusionConfig.TwistSettings cfg = FusionConfig.get().twists;
        var head = FusionFactory.randomLegendary(random);
        var body = FusionFactory.randomOther(random, 1.0, head);
        Pokemon boss = FusionFactory.create(level, head, body, cfg.bossLevel, random.nextInt(FusionConfig.get().blocks.shinyOneIn) == 0);
        boss.getPersistentData().putBoolean(TAG, true);
        boss.setScaleModifier(cfg.bossScale);
        Vec3 at = Vec3.atBottomCenterOf(pos);
        PokemonEntity entity = FusionFactory.spawn(level, boss, at, player.position());
        entity.setPersistenceRequired();
        Component name = boss.getDisplayName(false).copy().withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        ServerBossEvent bar = new ServerBossEvent(Component.translatable("boss.cobblemonfusion.bar", name),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        BOSSES.put(entity.getUUID(), new Boss(level, entity.getUUID(), bar));
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.DRAGON_BREATH, at.x, at.y + 1, at.z, 120, 1.5, 2, 1.5, 0.05);
        level.playSound(null, pos, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2f, 0.8f);
        Show.noticeOthers(player, Component.translatable("notice.cobblemonfusion.boss").withStyle(ChatFormatting.RED),
                Component.translatable("boss.cobblemonfusion.spawned", player.getDisplayName(), name).withStyle(ChatFormatting.RED));
        // L'entrée en scène est pour ceux qui ont le boss sous les yeux : ailleurs, elle couperait la partie des autres.
        List<ServerPlayer> viewers = new ArrayList<>(level.getPlayers(p -> p == player || p.distanceToSqr(at) < BAR_RANGE * BAR_RANGE));
        Show.boss(viewers, boss, Component.translatable("boss.cobblemonfusion.title").withStyle(ChatFormatting.DARK_RED), name);
        FusionReveal.card(player, "", head, body, boss, FusionRevealPayload.BOSS, false);
        CobblemonFusion.LOGGER.info("Boss fusion {} en {}", boss.getSpecies().getName(), pos.toShortString());
        return entity;
    }

    /** Boss sauvage le plus proche du joueur, pour la barre de son HUD. */
    public static Optional<HudPayload.Boss> near(ServerPlayer player) {
        PokemonEntity best = null;
        for (Boss b : BOSSES.values()) {
            if (b.level() != player.level() || !(b.level().getEntity(b.entity()) instanceof PokemonEntity e) || !fighting(e)) continue;
            double d = player.distanceTo(e);
            if (d <= BAR_RANGE && (best == null || d < player.distanceTo(best))) best = e;
        }
        if (best == null) return Optional.empty();
        Pokemon pk = best.getPokemon();
        return Optional.of(new HudPayload.Boss(Show.mon(pk), pk.getCurrentHealth() * 1000 / Math.max(1, pk.getMaxHealth())));
    }

    private static boolean fighting(PokemonEntity e) {
        return e.isAlive() && e.getOwnerUUID() == null && !e.getPokemon().isFainted();
    }

    /** Barres de vie des boss, visibles des joueurs proches qui n'ont pas celle du HUD. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) return;
        Iterator<Boss> it = BOSSES.values().iterator();
        while (it.hasNext()) {
            Boss b = it.next();
            Entity e = b.level().getEntity(b.entity());
            if (!(e instanceof PokemonEntity pe) || !fighting(pe)) {
                b.bar().removeAllPlayers();
                it.remove();
                continue;
            }
            float max = Math.max(1, pe.getPokemon().getMaxHealth());
            b.bar().setProgress(Math.max(0f, Math.min(1f, pe.getPokemon().getCurrentHealth() / max)));
            for (ServerPlayer p : List.copyOf(b.bar().getPlayers())) {
                if (p.level() != b.level() || p.distanceTo(pe) > BAR_RANGE || GameManager.showsHud(p)) b.bar().removePlayer(p);
            }
            for (ServerPlayer p : b.level().players()) {
                if (p.distanceTo(pe) <= BAR_RANGE && !GameManager.showsHud(p)) b.bar().addPlayer(p);
            }
        }
    }

    public static void clear() {
        for (Boss b : BOSSES.values()) b.bar().removeAllPlayers();
        BOSSES.clear();
    }

    private static void onCatchRate(PokemonCatchRateEvent event) {
        if (isBoss(event.getPokemonEntity().getPokemon())) {
            event.setCatchRate((float) (event.getCatchRate() * FusionConfig.get().twists.bossCatchMultiplier));
        }
    }

    /** Boss mis K.O. en combat : récompense pour chaque joueur du combat. */
    private static void onFainted(BattleFaintedEvent event) {
        Pokemon killed = event.getKilled().getOriginalPokemon();
        if (!isBoss(killed) || killed.isPlayerOwned()) return;
        Map<String, Integer> rewards = FusionConfig.get().twists.bossRewards;
        List<Map.Entry<String, Integer>> list = new ArrayList<>(rewards.entrySet());
        if (list.isEmpty()) return;
        for (ServerPlayer p : event.getBattle().getPlayers()) {
            Map.Entry<String, Integer> pick = list.get(GameManager.random().nextInt(list.size()));
            ResourceLocation rl = ResourceLocation.tryParse(pick.getKey());
            if (rl == null) continue;
            BuiltInRegistries.ITEM.getOptional(rl).ifPresent(item -> {
                ItemStack stack = new ItemStack(item, Math.max(1, pick.getValue()));
                Show.notice(p, NoticePayload.STAR, null,
                        Component.translatable("notice.cobblemonfusion.reward", stack.getCount(), stack.getHoverName()).withStyle(ChatFormatting.GOLD),
                        Component.translatable("boss.cobblemonfusion.defeated", stack.getCount(), stack.getHoverName()).withStyle(ChatFormatting.GOLD));
                if (!p.getInventory().add(stack)) p.drop(stack, false);
            });
            p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1f, 1f);
            GameStats.bossDefeated(p);
        }
    }

    /** Boss capturé : il reprend une taille normale et devient « cheaté ». */
    private static void onCaptured(PokemonCapturedEvent event) {
        Pokemon pk = event.getPokemon();
        if (!isBoss(pk)) return;
        pk.setScaleModifier(1f);
        if (FusionConfig.get().twists.bossPerfectIvs) {
            for (var stat : Stats.Companion.getPERMANENT()) pk.setIV(stat, 31);
        }
        ServerPlayer p = event.getPlayer();
        Component name = pk.getDisplayName(false);
        Show.notice(p, Component.translatable("notice.cobblemonfusion.captured", name).withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.translatable("boss.cobblemonfusion.captured", p.getDisplayName(), name).withStyle(ChatFormatting.LIGHT_PURPLE));
        GameStats.bossCaptured(p);
    }
}
