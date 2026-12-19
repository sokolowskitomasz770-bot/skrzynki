package pl.skrzynki;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class SkrzynkiPlugin extends JavaPlugin {

    static final class Placed {
        final String world;
        final int x, y, z;
        final String crateId;

        Placed(String world, int x, int y, int z, String crateId) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.crateId = crateId;
        }
    }

    static final class Hologram {
        final List<ArmorStand> stands = new ArrayList<>();
        String title = "";

        void remove() {
            for (ArmorStand s : stands) {
                if (s.isValid()) s.remove();
            }
            stands.clear();
        }
    }

    private static final String HOLO_TAG = "skrzynki_holo";
    private static final String[] HOLO_COLORS = {"e", "6", "c", "d", "b", "a"};

    private final Map<String, Crate> crates = new LinkedHashMap<>();
    private final Map<String, Placed> placed = new HashMap<>();
    private final Map<String, Hologram> holograms = new HashMap<>();
    public final Map<UUID, OpeningSession> sessions = new HashMap<>();

    private File dataFile;
    private YamlConfiguration data;
    private NamespacedKey keyTag;
    private double angle = 0;
    private int holoTick = 0;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        keyTag = new NamespacedKey(this, "crate_key");
        dataFile = new File(getDataFolder(), "data.yml");
        loadAll();

        getServer().getPluginManager().registerEvents(new CrateListener(this), this);
        CrateCommand cc = new CrateCommand(this);
        getCommand("skrzynka").setExecutor(cc);
        getCommand("skrzynka").setTabCompleter(cc);

        Bukkit.getScheduler().runTaskLater(this, this::spawnAllHolograms, 5L);
        Bukkit.getScheduler().runTaskTimer(this, this::particleTick, 20L, 2L);
        Bukkit.getScheduler().runTaskTimer(this, this::hologramTick, 20L, 6L);
        getLogger().info("Wczytano skrzynek: " + crates.size() + ", ustawionych: " + placed.size());
    }

    @Override
    public void onDisable() {
        for (OpeningSession s : new ArrayList<>(sessions.values())) s.forceEnd();
        sessions.clear();
        removeAllHolograms();
    }

    // ---------- wczytywanie ----------

    private void loadAll() {
        reloadConfig();
        crates.clear();
        ConfigurationSection cs = getConfig().getConfigurationSection("crates");
        if (cs != null) {
            for (String id : cs.getKeys(false)) {
                ConfigurationSection s = cs.getConfigurationSection(id);
                if (s == null) continue;
                try {
                    Crate c = new Crate(id.toLowerCase(), s, getLogger());
                    if (c.rewards.isEmpty()) {
                        getLogger().warning("Skrzynka '" + id + "' nie ma nagród - pomijam.");
                        continue;
                    }
                    crates.put(c.id, c);
                } catch (Exception ex) {
                    getLogger().warning("Błąd w skrzynce '" + id + "': " + ex.getMessage());
                }
            }
        }
        placed.clear();
        data = YamlConfiguration.loadConfiguration(dataFile);
        for (String line : data.getStringList("placed")) {
            String[] p = line.split(";");
            if (p.length < 5) continue;
            try {
                int x = Integer.parseInt(p[1]);
                int y = Integer.parseInt(p[2]);
                int z = Integer.parseInt(p[3]);
                placed.put(key(p[0], x, y, z), new Placed(p[0], x, y, z, p[4].toLowerCase()));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    public void reloadAll() {
        removeAllHolograms();
        loadAll();
        spawnAllHolograms();
    }

    private void saveData() {
        List<String> list = new ArrayList<>();
        for (Placed p : placed.values()) {
            list.add(p.world + ";" + p.x + ";" + p.y + ";" + p.z + ";" + p.crateId);
        }
        data.set("placed", list);
        try {
            data.save(dataFile);
        } catch (IOException ex) {
            getLogger().warning("Nie udało się zapisać data.yml: " + ex.getMessage());
        }
    }

    // ---------- dostęp ----------

    private static String key(String world, int x, int y, int z) {
        return world + ";" + x + ";" + y + ";" + z;
    }

    private static String key(Location l) {
        return key(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ());
    }

    public Crate getCrate(String id) {
        return id == null ? null : crates.get(id.toLowerCase());
    }

    public List<String> crateIds() {
        return new ArrayList<>(crates.keySet());
    }

    public Crate getCrateAt(Location l) {
        if (l.getWorld() == null) return null;
        Placed p = placed.get(key(l));
        return p == null ? null : crates.get(p.crateId);
    }

    public int countPlaced(String crateId) {
        int n = 0;
        for (Placed p : placed.values()) if (p.crateId.equals(crateId)) n++;
        return n;
    }

    public String msg(String key, String... kv) {
        String s = getConfig().getString("messages." + key, "&c[brak wiadomości: " + key + "]");
        for (int i = 0; i + 1 < kv.length; i += 2) s = s.replace(kv[i], kv[i + 1]);
        return Util.c(getConfig().getString("messages.prefix", "") + s);
    }

    // ---------- klucze ----------

    public ItemStack createKey(Crate c, int amount) {
        ItemStack it = new ItemStack(c.keyMaterial, amount);
        ItemMeta m = it.getItemMeta();
        if (m != null) {
            m.setDisplayName(Util.c(c.keyName));
            m.setLore(Util.c(c.keyLore));
            Util.glow(m);
            m.getPersistentDataContainer().set(keyTag, PersistentDataType.STRING, c.id);
            it.setItemMeta(m);
        }
        return it;
    }

    public boolean isKey(ItemStack it, Crate c) {
        if (it == null || it.getType() == Material.AIR || !it.hasItemMeta()) return false;
        String v = it.getItemMeta().getPersistentDataContainer().get(keyTag, PersistentDataType.STRING);
        return c.id.equals(v);
    }

    public void giveKeys(Player p, Crate c, int amount) {
        int rem = amount;
        while (rem > 0) {
            int a = Math.min(rem, 64);
            for (ItemStack left : p.getInventory().addItem(createKey(c, a)).values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), left);
            }
            rem -= a;
        }
    }

    // ---------- otwieranie i podgląd ----------

    public void startOpening(Player p, Crate c, Location crateLoc) {
        OpeningSession s = new OpeningSession(this, p, c, crateLoc);
        sessions.put(p.getUniqueId(), s);
        s.start();
    }

    public void openPreview(Player p, Crate c) {
        int n = Math.min(45, c.rewards.size());
        int size = ((n - 1) / 9 + 1) * 9 + 9;
        Inventory inv = Bukkit.createInventory(new CrateHolder(c, true), size, Util.c("&8Podgląd: " + c.name));
        for (int i = 0; i < n; i++) inv.setItem(i, c.rewards.get(i).display(c, true));
        ItemStack filler = Util.named(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = size - 9; i < size; i++) inv.setItem(i, filler);
        p.openInventory(inv);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.2f);
    }

    // ---------- ustawianie skrzynek ----------

    public void placeCrate(Location l, Crate c) {
        String k = key(l);
        placed.put(k, new Placed(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ(), c.id));
        saveData();
        spawnHolo(k);
    }

    public boolean removeCrate(Location l) {
        String k = key(l);
        if (placed.remove(k) == null) return false;
        Hologram h = holograms.remove(k);
        if (h != null) h.remove();
        saveData();
        return true;
    }

    // ---------- hologramy ----------

    private void spawnHolo(String k) {
        Placed p = placed.get(k);
        if (p == null) return;
        Crate c = crates.get(p.crateId);
        if (c == null) return;
        World w = Bukkit.getWorld(p.world);
        if (w == null || !w.isChunkLoaded(p.x >> 4, p.z >> 4)) return;

        Hologram old = holograms.remove(k);
        if (old != null) old.remove();

        Hologram h = new Hologram();
        List<String> lines = c.hologram;
        int n = lines.size();
        h.title = n > 0 ? ChatColor.stripColor(Util.c(lines.get(0))) : "";
        double base = getConfig().getDouble("hologram-height", 0.9);
        for (int i = 0; i < n; i++) {
            Location loc = new Location(w, p.x + 0.5, p.y + base + (n - 1 - i) * 0.27, p.z + 0.5);
            ArmorStand as = w.spawn(loc, ArmorStand.class);
            as.setVisible(false);
            as.setGravity(false);
            as.setMarker(true);
            as.setInvulnerable(true);
            as.setPersistent(false);
            as.setCustomNameVisible(true);
            as.setCustomName(Util.c(lines.get(i)));
            as.addScoreboardTag(HOLO_TAG);
            h.stands.add(as);
        }
        holograms.put(k, h);
    }

    private void spawnAllHolograms() {
        sweepHolograms();
        for (String k : new ArrayList<>(placed.keySet())) spawnHolo(k);
    }

    private void removeAllHolograms() {
        for (Hologram h : holograms.values()) h.remove();
        holograms.clear();
        sweepHolograms();
    }

    /** Usuwa osierocone hologramy (np. po crashu). */
    private void sweepHolograms() {
        for (World w : Bukkit.getWorlds()) {
            for (ArmorStand as : w.getEntitiesByClass(ArmorStand.class)) {
                if (as.getScoreboardTags().contains(HOLO_TAG)) as.remove();
            }
        }
    }

    public void refreshChunk(Chunk chunk) {
        String wn = chunk.getWorld().getName();
        for (Map.Entry<String, Placed> en : new ArrayList<>(placed.entrySet())) {
            Placed p = en.getValue();
            if (p.world.equals(wn) && (p.x >> 4) == chunk.getX() && (p.z >> 4) == chunk.getZ()) {
                final String k = en.getKey();
                Bukkit.getScheduler().runTaskLater(this, () -> spawnHolo(k), 3L);
            }
        }
    }

    // ---------- animacje na świecie ----------

    private void particleTick() {
        angle += 0.35;
        for (Placed p : placed.values()) {
            Crate c = crates.get(p.crateId);
            if (c == null) continue;
            World w = Bukkit.getWorld(p.world);
            if (w == null || !w.isChunkLoaded(p.x >> 4, p.z >> 4)) continue;
            for (int i = 0; i < 2; i++) {
                double a = angle + i * Math.PI;
                double h = 0.1 + (Math.sin(angle * 0.6 + i * Math.PI) + 1) / 2 * 1.3;
                w.spawnParticle(c.particle,
                        p.x + 0.5 + Math.cos(a) * 0.85,
                        p.y + h,
                        p.z + 0.5 + Math.sin(a) * 0.85,
                        1, 0, 0, 0, 0);
            }
        }
    }

    private void hologramTick() {
        holoTick++;
        for (Hologram h : holograms.values()) {
            if (h.stands.isEmpty()) continue;
            ArmorStand s = h.stands.get(0);
            if (!s.isValid()) continue;
            s.setCustomName("§" + HOLO_COLORS[holoTick % HOLO_COLORS.length] + "§l" + h.title);
        }
    }
}
