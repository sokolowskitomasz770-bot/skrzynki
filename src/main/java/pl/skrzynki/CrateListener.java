package pl.skrzynki;

import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class CrateListener implements Listener {
    private final SkrzynkiPlugin plugin;

    public CrateListener(SkrzynkiPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_BLOCK && a != Action.LEFT_CLICK_BLOCK) return;
        Crate crate = plugin.getCrateAt(b.getLocation());
        if (crate == null) return;

        e.setCancelled(true);
        Player p = e.getPlayer();

        if (a == Action.LEFT_CLICK_BLOCK) {
            plugin.openPreview(p, crate);
            return;
        }
        if (plugin.sessions.containsKey(p.getUniqueId())) return;

        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!plugin.isKey(hand, crate)) {
            p.sendMessage(plugin.msg("no-key"));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            p.setVelocity(p.getLocation().getDirection().multiply(-0.5).setY(0.25));
            return;
        }
        if (hand.getAmount() <= 1) {
            p.getInventory().setItemInMainHand(null);
        } else {
            hand.setAmount(hand.getAmount() - 1);
        }
        plugin.startOpening(p, crate, b.getLocation());
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (plugin.getCrateAt(e.getBlock().getLocation()) != null) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(plugin.msg("cant-break"));
        }
    }

    @EventHandler
    public void onEntityExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.getCrateAt(b.getLocation()) != null);
    }

    @EventHandler
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.getCrateAt(b.getLocation()) != null);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getInventory().getHolder() instanceof CrateHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof CrateHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof CrateHolder)) return;
        OpeningSession s = plugin.sessions.get(e.getPlayer().getUniqueId());
        if (s != null) s.onClose();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        OpeningSession s = plugin.sessions.get(e.getPlayer().getUniqueId());
        if (s != null) s.onClose();
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        plugin.refreshChunk(e.getChunk());
    }
}
