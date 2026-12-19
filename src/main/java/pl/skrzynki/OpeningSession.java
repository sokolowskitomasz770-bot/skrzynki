package pl.skrzynki;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Jedno otwieranie skrzynki: przewijające się nagrody, które zwalniają i zatrzymują się na wygranej. */
public class OpeningSession {
    private static final int TOTAL = 34;
    private static final Material[] PANES = {
            Material.RED_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE,
            Material.YELLOW_STAINED_GLASS_PANE, Material.LIME_STAINED_GLASS_PANE,
            Material.LIGHT_BLUE_STAINED_GLASS_PANE, Material.BLUE_STAINED_GLASS_PANE,
            Material.PURPLE_STAINED_GLASS_PANE, Material.MAGENTA_STAINED_GLASS_PANE,
            Material.PINK_STAINED_GLASS_PANE
    };
    private static final Material[] FLASH = {
            Material.YELLOW_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE,
            Material.LIME_STAINED_GLASS_PANE, Material.WHITE_STAINED_GLASS_PANE
    };

    private final SkrzynkiPlugin plugin;
    private final Player player;
    private final Crate crate;
    private final Location crateLoc;
    private final Reward winner;
    private final Inventory inv;
    private final List<Reward> strip = new ArrayList<>();
    private final Random rnd = new Random();

    private int step = 0;
    private int flashes = 0;
    private boolean rewarded = false;
    private boolean ended = false;
    private BukkitTask task;

    public OpeningSession(SkrzynkiPlugin plugin, Player player, Crate crate, Location crateLoc) {
        this.plugin = plugin;
        this.player = player;
        this.crate = crate;
        this.crateLoc = crateLoc;
        this.winner = crate.roll();
        for (int i = 0; i < TOTAL + 8; i++) strip.add(crate.roll());
        // ostatnia klatka animacji ma na środku (kolumna 4) element TOTAL+3
        strip.set(TOTAL + 3, winner);
        this.inv = Bukkit.createInventory(new CrateHolder(crate, false), 27, Util.c(crate.name));
    }

    public void start() {
        shuffleBorder();
        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 1f, 1f);
        task = Bukkit.getScheduler().runTaskLater(plugin, this::tick, 8L);
    }

    private int delayFor(int s) {
        if (s < 18) return 2;
        if (s < 24) return 3;
        if (s < 28) return 4;
        if (s < 31) return 6;
        return 9;
    }

    private void tick() {
        if (ended) return;
        if (step >= TOTAL) {
            reveal();
            return;
        }
        for (int i = 0; i < 9; i++) {
            inv.setItem(9 + i, strip.get(step + i).item.clone());
        }
        shuffleBorder();
        float pitch = 0.6f + 1.4f * step / TOTAL;
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, pitch);
        step++;
        task = Bukkit.getScheduler().runTaskLater(plugin, this::tick, delayFor(step));
    }

    private void shuffleBorder() {
        for (int i = 0; i < 9; i++) {
            inv.setItem(i, Util.named(PANES[rnd.nextInt(PANES.length)], " "));
            inv.setItem(18 + i, Util.named(PANES[rnd.nextInt(PANES.length)], " "));
        }
        inv.setItem(4, Util.named(Material.HOPPER, "&e&l▼"));
        inv.setItem(22, Util.named(Material.END_ROD, "&e&l▲"));
    }

    private void reveal() {
        giveReward();
        for (int i = 9; i < 18; i++) {
            if (i != 13) inv.setItem(i, Util.named(Material.BLACK_STAINED_GLASS_PANE, " "));
        }
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (ended) return;
            Material m = FLASH[flashes % FLASH.length];
            for (int i = 0; i < 9; i++) {
                inv.setItem(i, Util.named(m, " "));
                inv.setItem(18 + i, Util.named(m, " "));
            }
            flashes++;
            if (flashes >= 14) {
                end();
                player.closeInventory();
            }
        }, 0L, 3L);
    }

    private void giveReward() {
        if (rewarded) return;
        rewarded = true;
        Reward r = winner;
        if (r.giveItem) {
            for (ItemStack left : player.getInventory().addItem(r.item.clone()).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), left);
            }
        }
        for (String cmd : r.commands) {
            String c = cmd.startsWith("/") ? cmd.substring(1) : cmd;
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), c.replace("%player%", player.getName()));
        }
        player.sendMessage(plugin.msg("reward", "%reward%", r.label));
        if (r.broadcast) {
            Bukkit.broadcastMessage(plugin.msg("broadcast",
                    "%player%", player.getName(),
                    "%reward%", r.label,
                    "%crate%", Util.c(crate.name)));
        }
        celebrate();
    }

    private void celebrate() {
        World w = crateLoc.getWorld();
        if (w == null) return;
        Location l = crateLoc.clone().add(0.5, 1.2, 0.5);
        Firework fw = w.spawn(l, Firework.class);
        FireworkMeta fm = fw.getFireworkMeta();
        fm.addEffect(FireworkEffect.builder()
                .with(FireworkEffect.Type.BALL_LARGE)
                .withColor(Color.YELLOW, Color.ORANGE)
                .withFade(Color.WHITE)
                .flicker(true)
                .trail(true)
                .build());
        fw.setFireworkMeta(fm);
        fw.detonate();
        w.spawnParticle(Particle.END_ROD, l, 40, 0.4, 0.5, 0.4, 0.15);
    }

    private void end() {
        if (ended) return;
        ended = true;
        if (task != null) task.cancel();
        plugin.sessions.remove(player.getUniqueId());
    }

    /** Gracz zamknął okno / wyszedł w trakcie - nagroda i tak jest wydawana. */
    public void onClose() {
        if (ended) return;
        giveReward();
        end();
    }

    /** Wywoływane przy wyłączaniu pluginu. */
    public void forceEnd() {
        if (ended) return;
        giveReward();
        end();
        player.closeInventory();
    }
}
