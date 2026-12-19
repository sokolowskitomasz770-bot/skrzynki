package pl.skrzynki;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class Reward {
    public final String id;
    public final ItemStack item;
    public final double weight;
    public final List<String> commands;
    public final boolean giveItem;
    public final boolean broadcast;
    public final String label;

    public Reward(String id, ConfigurationSection cs, Logger log) {
        this.id = id;
        Material m = Material.matchMaterial(cs.getString("material", "STONE"));
        if (m == null || m.isAir() || !m.isItem()) {
            log.warning("Nieznany materiał w nagrodzie '" + id + "' - ustawiam BARRIER.");
            m = Material.BARRIER;
        }
        int amount = Math.max(1, Math.min(64, cs.getInt("amount", 1)));
        ItemStack it = new ItemStack(m, amount);
        ItemMeta meta = it.getItemMeta();
        String name = cs.getString("name");
        if (meta != null) {
            if (name != null) meta.setDisplayName(Util.c(name));
            List<String> lore = cs.getStringList("lore");
            if (!lore.isEmpty()) meta.setLore(Util.c(lore));
            if (cs.getBoolean("glow", false)) Util.glow(meta);
            it.setItemMeta(meta);
        }
        this.item = it;
        this.weight = Math.max(0.0001, cs.getDouble("chance", 1));
        this.commands = cs.getStringList("commands");
        this.giveItem = cs.getBoolean("give-item", this.commands.isEmpty());
        this.broadcast = cs.getBoolean("broadcast", false);
        String base = name != null ? Util.c(name) : Util.pretty(m);
        this.label = (amount > 1 && name == null) ? base + " §7x" + amount : base;
    }

    /** Przedmiot do podglądu, opcjonalnie z linijką szansy. */
    public ItemStack display(Crate crate, boolean withChance) {
        ItemStack it = item.clone();
        if (!withChance) return it;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;
        List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        double pct = weight / crate.totalWeight * 100.0;
        lore.add("");
        lore.add(Util.c("&7Szansa: &e" + String.format("%.1f", pct) + "%"));
        meta.setLore(lore);
        it.setItemMeta(meta);
        return it;
    }
}
