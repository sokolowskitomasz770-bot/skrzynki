package pl.skrzynki;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CrateCommand implements CommandExecutor, TabCompleter {
    private final SkrzynkiPlugin plugin;

    public CrateCommand(SkrzynkiPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("skrzynki.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return true;
        }
        if (args.length == 0) {
            help(sender, label);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "give":
                give(sender, args);
                break;
            case "giveall":
                giveAll(sender, args);
                break;
            case "set":
                set(sender, args);
                break;
            case "remove":
                remove(sender);
                break;
            case "list":
                list(sender);
                break;
            case "reload":
                plugin.reloadAll();
                sender.sendMessage(plugin.msg("reloaded"));
                break;
            default:
                help(sender, label);
        }
        return true;
    }

    private void help(CommandSender s, String label) {
        s.sendMessage("§6§lSkrzynki §7- komendy:");
        s.sendMessage("§e/" + label + " give <gracz> <skrzynka> [ilość] §7- daj klucze");
        s.sendMessage("§e/" + label + " giveall <skrzynka> [ilość] §7- klucze dla wszystkich online");
        s.sendMessage("§e/" + label + " set <skrzynka> §7- zrób skrzynkę z bloku, na który patrzysz");
        s.sendMessage("§e/" + label + " remove §7- usuń skrzynkę z bloku, na który patrzysz");
        s.sendMessage("§e/" + label + " list §7- lista skrzynek");
        s.sendMessage("§e/" + label + " reload §7- przeładuj config");
    }

    private int parseAmount(String[] args, int idx) {
        if (args.length <= idx) return 1;
        try {
            return Math.max(1, Math.min(2304, Integer.parseInt(args[idx])));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private void give(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(plugin.msg("usage-give"));
            return;
        }
        Player t = Bukkit.getPlayerExact(args[1]);
        if (t == null) {
            sender.sendMessage(plugin.msg("player-offline", "%gracz%", args[1]));
            return;
        }
        Crate c = plugin.getCrate(args[2]);
        if (c == null) {
            sender.sendMessage(plugin.msg("unknown-crate"));
            return;
        }
        int amount = parseAmount(args, 3);
        if (amount < 0) {
            sender.sendMessage(plugin.msg("usage-give"));
            return;
        }
        plugin.giveKeys(t, c, amount);
        sender.sendMessage(plugin.msg("key-given", "%gracz%", t.getName(), "%ilosc%", "" + amount, "%skrzynka%", Util.c(c.name)));
        t.sendMessage(plugin.msg("key-received", "%ilosc%", "" + amount, "%skrzynka%", Util.c(c.name)));
    }

    private void giveAll(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(plugin.msg("usage-giveall"));
            return;
        }
        Crate c = plugin.getCrate(args[1]);
        if (c == null) {
            sender.sendMessage(plugin.msg("unknown-crate"));
            return;
        }
        int amount = parseAmount(args, 2);
        if (amount < 0) {
            sender.sendMessage(plugin.msg("usage-giveall"));
            return;
        }
        for (Player t : Bukkit.getOnlinePlayers()) {
            plugin.giveKeys(t, c, amount);
            t.sendMessage(plugin.msg("key-received", "%ilosc%", "" + amount, "%skrzynka%", Util.c(c.name)));
        }
        sender.sendMessage(plugin.msg("key-given", "%gracz%", "wszyscy", "%ilosc%", "" + amount, "%skrzynka%", Util.c(c.name)));
    }

    private Block target(Player p) {
        Block b = p.getTargetBlockExact(6);
        if (b == null || b.getType().isAir()) return null;
        return b;
    }

    private void set(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.msg("player-only"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(plugin.msg("unknown-crate"));
            return;
        }
        Crate c = plugin.getCrate(args[1]);
        if (c == null) {
            sender.sendMessage(plugin.msg("unknown-crate"));
            return;
        }
        Block b = target((Player) sender);
        if (b == null) {
            sender.sendMessage(plugin.msg("no-block"));
            return;
        }
        plugin.placeCrate(b.getLocation(), c);
        sender.sendMessage(plugin.msg("crate-set", "%skrzynka%", Util.c(c.name)));
    }

    private void remove(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.msg("player-only"));
            return;
        }
        Block b = target((Player) sender);
        if (b == null) {
            sender.sendMessage(plugin.msg("no-block"));
            return;
        }
        if (plugin.removeCrate(b.getLocation())) {
            sender.sendMessage(plugin.msg("crate-removed"));
        } else {
            sender.sendMessage(plugin.msg("not-a-crate"));
        }
    }

    private void list(CommandSender sender) {
        sender.sendMessage("§6§lSkrzynki:");
        for (String id : plugin.crateIds()) {
            Crate c = plugin.getCrate(id);
            sender.sendMessage("§8- §e" + id + " §7(" + Util.c(c.name) + "§7) §8| §7ustawione: §f"
                    + plugin.countPlaced(id) + " §8| §7nagrody: §f" + c.rewards.size());
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.hasPermission("skrzynki.admin")) return new ArrayList<>();
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(Arrays.asList("give", "giveall", "set", "remove", "list", "reload"));
        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "give":
                    for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                    break;
                case "giveall":
                case "set":
                    out.addAll(plugin.crateIds());
                    break;
                default:
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            out.addAll(plugin.crateIds());
        }
        String last = args[args.length - 1].toLowerCase();
        out.removeIf(s -> !s.toLowerCase().startsWith(last));
        return out;
    }
}
