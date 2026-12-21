package io.github.yanney.cobblemonfusion.fusion;

import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.game.GameManager;
import io.github.yanney.cobblemonfusion.game.GameStats;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
            if (random.nextDouble() < cfg.blocks.pokemonChance) spawnFusion(level, pos, sp, entry, random);
            if (random.nextDouble() < cfg.blocks.itemChance && !entry.items().isEmpty()) {
                dropItem(level, pos, entry.items().get(random.nextInt(entry.items().size())), random);
            }
        } catch (Exception e) {
            // Une erreur ici ne doit jamais empêcher de casser des blocs.
            CobblemonFusion.LOGGER.error("Drop de fusion pour {} en {}", id, pos.toShortString(), e);
        }
    }

    private static void spawnFusion(ServerLevel level, BlockPos pos, ServerPlayer player, BlockTable.Entry entry, Random random) {
        boolean shiny = random.nextInt(FusionConfig.get().blocks.shinyOneIn) == 0;
        Pokemon fusion = FusionFactory.create(level, entry.head(), entry.body(), FusionFactory.blockLevel(random), shiny);
        Vec3 at = Vec3.atBottomCenterOf(pos);
        FusionFactory.spawn(level, fusion, at, player.position());
        level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 0.6, at.z, 25, 0.4, 0.5, 0.4, 0.05);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 0.7f + random.nextFloat() * 0.6f);
        Component name = fusion.getDisplayName(false).copy().withStyle(shiny ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE);
        player.displayClientMessage(Component.translatable(shiny ? "drop.cobblemonfusion.fusion_shiny" : "drop.cobblemonfusion.fusion",
                name), true);
        GameStats.fusionFound(player);
    }

    private static void dropItem(ServerLevel level, BlockPos pos, Item item, Random random) {
        // Les objets courants (poids élevé) tombent par 1 à 3, les rares un par un.
        int count = BlockTable.weight(item) >= 10 ? 1 + random.nextInt(3) : 1;
        ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(item, count));
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
    }
}
