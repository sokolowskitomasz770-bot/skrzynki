package pl.skrzynki;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.logging.Logger;

public class Crate {
    public final String id;
    public final String name;
    public final Material keyMaterial;
    public final String keyName;
    public final List<String> keyLore;
    public final Particle particle;
    public final List<String> hologram;
    public final List<Reward> rewards = new ArrayList<>();
    public double totalWeight = 0;
    private final Random random = new Random();

    public Crate(String id, ConfigurationSection cs, Logger log) {
        this.id = id;
        this.name = cs.getString("name", "&f" + id);
        Material km = Material.matchMaterial(cs.getString("key.material", "TRIPWIRE_HOOK"));
        this.keyMaterial = km == null ? Material.TRIPWIRE_HOOK : km;
        this.keyName = cs.getString("key.name", "&eKlucz: " + name);
        this.keyLore = cs.getStringList("key.lore");

        Particle p;
        try {
            p = Particle.valueOf(cs.getString("particle", "END_ROD").toUpperCase());
        } catch (IllegalArgumentException ex) {
            log.warning("Nieznana cząsteczka w skrzynce '" + id + "' - ustawiam END_ROD.");
            p = Particle.END_ROD;
        }
        this.particle = p;
        this.hologram = cs.getStringList("hologram");

        ConfigurationSection rs = cs.getConfigurationSection("rewards");
        if (rs != null) {
            for (String rid : rs.getKeys(false)) {
                ConfigurationSection r = rs.getConfigurationSection(rid);
                if (r == null) continue;
                Reward rw = new Reward(rid, r, log);
                rewards.add(rw);
                totalWeight += rw.weight;
            }
        }
    }

    public Reward roll() {
        double v = random.nextDouble() * totalWeight;
        for (Reward r : rewards) {
            v -= r.weight;
            if (v <= 0) return r;
        }
        return rewards.get(rewards.size() - 1);
    }
}
