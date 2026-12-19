package pl.skrzynki;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Znacznik inwentarzy pluginu (animacja i podgląd), żeby można je było zablokować. */
public class CrateHolder implements InventoryHolder {
    public final Crate crate;
    public final boolean preview;

    public CrateHolder(Crate crate, boolean preview) {
        this.crate = crate;
        this.preview = preview;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
