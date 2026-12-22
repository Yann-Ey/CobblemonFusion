package io.github.yanney.cobblemonfusion.fusion;

import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.game.GameManager;
import io.github.yanney.cobblemonfusion.game.GameStats;
import io.github.yanney.cobblemonfusion.game.Show;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/** Un bloc cassé pendant une partie : boss rare, sinon sa fusion et/ou son objet bonus (le drop normal reste). */
public final class BlockDrops {
    private BlockDrops() {}

    public static void onBreak(Level world, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) return;
        if (!GameManager.isRunning() || sp.isSpectator()) return;
        if (state.isAir()) return;
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        FusionConfig cfg = FusionConfig.get();
        if (cfg.blocks.excludedBlocks.contains(id)) return;
        try {
            Random random = GameManager.random();
            if (cfg.twists.bosses && random.nextInt(cfg.twists.bossOneIn) == 0) {
                BossFusion.spawn(level, pos, sp, random);
                return;
            }
            BlockTable.Entry entry = BlockTable.get(state.getBlock());
            if (random.nextDouble() < cfg.blocks.pokemonChance) spawnFusion(level, pos, sp, id, entry, random);
            if (random.nextDouble() < cfg.blocks.itemChance && !entry.items().isEmpty()) {
                dropItem(level, pos, entry.items().get(random.nextInt(entry.items().size())), random);
            }
        } catch (Exception e) {
            // Une erreur ici ne doit jamais empêcher de casser des blocs.
            CobblemonFusion.LOGGER.error("Drop de fusion pour {} en {}", id, pos.toShortString(), e);
        }
    }

    private static void spawnFusion(ServerLevel level, BlockPos pos, ServerPlayer player, String blockId, BlockTable.Entry entry,
                                    Random random) {
        boolean shiny = random.nextInt(FusionConfig.get().blocks.shinyOneIn) == 0;
        Pokemon fusion = FusionFactory.create(level, entry.head(), entry.body(), FusionFactory.blockLevel(random), shiny);
        Vec3 at = Vec3.atBottomCenterOf(pos);
        // Sans ça, Cobblemon fait disparaître la fusion dès qu'on s'éloigne : elle doit attendre d'être capturée.
        FusionFactory.spawn(level, fusion, at, player.position()).setPersistenceRequired();
        int rarity = FusionReveal.rarity(entry.head(), entry.body(), shiny);
        FusionReveal.effects(level, at, rarity);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 0.7f + random.nextFloat() * 0.6f);
        ChatFormatting color = switch (rarity) {
            case FusionRevealPayload.LEGENDARY -> ChatFormatting.DARK_PURPLE;
            case FusionRevealPayload.SHINY -> ChatFormatting.GOLD;
            default -> ChatFormatting.LIGHT_PURPLE;
        };
        Component name = fusion.getDisplayName(false).copy().withStyle(color);
        GameStats.fusionFound(player);
        boolean first = GameStats.discover(player, blockId);
        if (!FusionReveal.card(player, blockId, entry.head(), entry.body(), fusion, rarity, first)) {
            player.displayClientMessage(Component.translatable(shiny ? "drop.cobblemonfusion.fusion_shiny" : "drop.cobblemonfusion.fusion",
                    name), true);
        }
        if (rarity == FusionRevealPayload.LEGENDARY) {
            Show.noticeOthers(player, Component.translatable("notice.cobblemonfusion.found", name).withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable("drop.cobblemonfusion.legendary", player.getDisplayName(), name)
                            .withStyle(ChatFormatting.DARK_PURPLE));
        } else if (first) {
            announceDiscovery(level, player, blockId, name);
        }
    }

    /** Première fois qu'un joueur sort la fusion d'un type de bloc : les autres en sont prévenus. */
    private static void announceDiscovery(ServerLevel level, ServerPlayer player, String blockId, Component name) {
        Component block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.tryParse(blockId))
                .map(b -> (Component) b.getName()).orElse(Component.literal(blockId));
        Show.noticeOthers(player, Component.translatable("notice.cobblemonfusion.discovery", block, name),
                Component.translatable("drop.cobblemonfusion.discovery", player.getDisplayName(), block, name).withStyle(ChatFormatting.GRAY));
    }

    private static void dropItem(ServerLevel level, BlockPos pos, Item item, Random random) {
        // Les objets courants (poids élevé) tombent par 1 à 3, les rares un par un.
        int count = BlockTable.weight(item) >= 10 ? 1 + random.nextInt(3) : 1;
        ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(item, count));
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
    }
}
