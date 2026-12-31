
package com.vip.crates;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Random;

public class CratesPlugin extends JavaPlugin implements Listener, CommandExecutor {

    private NamespacedKey key;
    private final Random random = new Random();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        key = new NamespacedKey(this, "crate_key");

        getServer().getPluginManager().registerEvents(this, this);
        getCommand("crate").setExecutor(this);

        getLogger().info("Crates Plugin enabled!");
    }

    private ItemStack createKey(String crate, int amount) {
        ItemStack item = new ItemStack(Material.TRIPWIRE_HOOK, amount);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatColor.GOLD + crate + " Crate Key");
        meta.setLore(List.of(
            ChatColor.GRAY + "Use this key to open a crate."
        ));
        meta.getPersistentDataContainer().set(
            key, PersistentDataType.STRING, crate
        );

        item.setItemMeta(meta);
        return item;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command,
                             String label, String[] args) {

        if (args.length == 0) {
            sender.sendMessage(ChatColor.YELLOW +
                "/crate set <name>");
            sender.sendMessage(ChatColor.YELLOW +
                "/crate key <player> <name> [amount]");
            sender.sendMessage(ChatColor.YELLOW +
                "/crate reload");
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("crates.admin")) {
                sender.sendMessage(ChatColor.RED + "No permission!");
                return true;
            }
            reloadConfig();
            sender.sendMessage(ChatColor.GREEN + "Config reloaded!");
            return true;
        }

        if (!sender.hasPermission("crates.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission!");
            return true;
        }

        if (args[0].equalsIgnoreCase("set")) {
            if (!(sender instanceof Player player) || args.length < 2) {
                sender.sendMessage("Usage: /crate set <name>");
                return true;
            }

            String name = args[1].toLowerCase();
            Block block = player.getTargetBlockExact(5);

            if (block == null || block.getType() != Material.CHEST) {
                player.sendMessage(ChatColor.RED +
                    "Look at a chest within 5 blocks!");
                return true;
            }

            String path = "crates." + name;
            getConfig().set(path + ".world",
                block.getWorld().getName());
            getConfig().set(path + ".x", block.getX());
            getConfig().set(path + ".y", block.getY());
            getConfig().set(path + ".z", block.getZ());
            saveConfig();

            player.sendMessage(ChatColor.GREEN +
                "Crate " + name + " created!");
            return true;
        }

        if (args[0].equalsIgnoreCase("key")) {
            if (args.length < 3) {
                sender.sendMessage(
                    "Usage: /crate key <player> <name> [amount]");
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[1]);
            String name = args[2].toLowerCase();
            int amount = 1;

            if (args.length >= 4) {
                try {
                    amount = Integer.parseInt(args[3]);
                } catch (NumberFormatException ex) {
                    sender.sendMessage(ChatColor.RED + "Invalid amount!");
                    return true;
                }
            }

            if (target == null || amount < 1 || amount > 64
                    || !getConfig().isConfigurationSection("crates." + name)) {
                sender.sendMessage(ChatColor.RED +
                    "Invalid player, crate or amount!");
                return true;
            }

            target.getInventory().addItem(createKey(name, amount));
            sender.sendMessage(ChatColor.GREEN +
                "Key given to " + target.getName());
            return true;
        }

        return true;
    }

    @EventHandler
    public void onCrateOpen(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getClickedBlock() == null) return;

        Block block = event.getClickedBlock();
        Player player = event.getPlayer();

        for (String crate : getConfig().getConfigurationSection("crates")
                .getKeys(false)) {

            String path = "crates." + crate;

            if (!block.getWorld().getName().equals(
                    getConfig().getString(path + ".world"))) continue;

            if (block.getX() != getConfig().getInt(path + ".x")
                    || block.getY() != getConfig().getInt(path + ".y")
                    || block.getZ() != getConfig().getInt(path + ".z"))
                continue;

            event.setCancelled(true);

            ItemStack held = player.getInventory().getItemInMainHand();
            ItemMeta meta = held.getItemMeta();

            if (meta == null) {
                player.sendMessage(ChatColor.RED + "You need a crate key!");
                return;
            }

            String keyName = meta.getPersistentDataContainer().get(
                key, PersistentDataType.STRING
            );

            if (!crate.equals(keyName) || held.getAmount() < 1) {
                player.sendMessage(ChatColor.RED + "Wrong crate key!");
                return;
            }

            if (held.getAmount() == 1) {
                player.getInventory().setItemInMainHand(null);
            } else {
                held.setAmount(held.getAmount() - 1);
            }

            List<String> rewards = getConfig().getStringList(
                path + ".rewards");

            if (rewards.isEmpty()) {
                player.sendMessage(ChatColor.RED + "No rewards configured!");
                return;
            }

            String reward = rewards.get(random.nextInt(rewards.size()));
            Bukkit.dispatchCommand(
                Bukkit.getConsoleSender(),
                reward.replace("%player%", player.getName())
            );

            player.sendMessage(ChatColor.GOLD +
                "You opened " + crate + " crate!");
            player.playSound(player.getLocation(),
                Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            return;
        }
    }
}
