package com.example.dragonblessing;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.bukkit.Particle;
import org.bukkit.Sound;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DragonBlessing extends JavaPlugin implements Listener {

    private final Map<Player, PotionEffectType> activeEffects = new HashMap<>();
    private final Map<UUID, Long> lastSneakTime = new HashMap<>();
    private final long dashCooldown = 5000;
    private final long doubleSneakThreshold = 300;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("DragonBlessing v1.3 enabled!");

        // Task to update player names based on holding Dragon Egg
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    ItemStack item = player.getInventory().getItemInMainHand();
                    if (item != null && item.getType() == Material.DRAGON_EGG) {
                        String magentaName = "§d" + player.getName();
                        player.setPlayerListName(magentaName);
                        player.setDisplayName(magentaName);
                    } else {
                        // Reset to default
                        player.setPlayerListName(player.getName());
                        player.setDisplayName(player.getName());
                    }
                }
            }
        }.runTaskTimer(this, 0, 20); // every second
    }

    @Override
    public void onDisable() {
        getLogger().info("DragonBlessing v1.3 disabled!");
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (event.getBlock().getType() == Material.DRAGON_EGG) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§4You cannot place the Dragon Egg!");
        }
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;
        if (event.getClickedBlock().getType() != Material.DRAGON_EGG) return;

        event.setCancelled(true);
        Player player = event.getPlayer();

        player.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(40.0);
        player.setHealth(40.0);
        player.sendMessage("§5You have been blessed by the Dragon Egg! You now have §c20 hearts§5.");

        openEffectMenu(player);
    }

    private void openEffectMenu(Player player) {
        Inventory menu = Bukkit.createInventory(null, 9, "§dChoose Your Effect");

        menu.addItem(createMenuItem(Material.SUGAR, "§bSpeed"));
        menu.addItem(createMenuItem(Material.BLAZE_POWDER, "§cStrength"));
        menu.addItem(createMenuItem(Material.IRON_CHESTPLATE, "§7Resistance"));
        menu.addItem(createMenuItem(Material.GOLDEN_APPLE, "§6Regeneration"));

        player.openInventory(menu);
    }

    private ItemStack createMenuItem(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!event.getView().getTitle().equals("§dChoose Your Effect")) return;
        event.setCancelled(true);

        Player player = (Player) event.getWhoClicked();
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        String name = clicked.getItemMeta().getDisplayName();
        PotionEffectType chosen = null;

        switch (name) {
            case "§bSpeed":
                chosen = PotionEffectType.SPEED;
                break;
            case "§cStrength":
                chosen = PotionEffectType.INCREASE_DAMAGE;
                break;
            case "§7Resistance":
                chosen = PotionEffectType.DAMAGE_RESISTANCE;
                break;
            case "§6Regeneration":
                chosen = PotionEffectType.REGENERATION;
                break;
        }

        if (chosen != null) {
            player.closeInventory();
            applyEffect(player, chosen);
            player.sendMessage("§aYou have chosen the " + name + " §aeffect!");
            // Play sound and particle effect
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            player.getWorld().spawnParticle(Particle.SPELL_WITCH, player.getLocation().add(0,1,0), 30, 0.5,0.5,0.5, 0.1);
        }
    }

    private void applyEffect(Player player, PotionEffectType effectType) {
        if (activeEffects.containsKey(player)) {
            player.removePotionEffect(activeEffects.get(player));
        }
        player.addPotionEffect(new PotionEffect(effectType, Integer.MAX_VALUE, 0, true, false, true));
        activeEffects.put(player, effectType);
    }

    @EventHandler
    public void onPlayerSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        if (!event.isSneaking()) return;

        long now = System.currentTimeMillis();
        long last = lastSneakTime.getOrDefault(player.getUniqueId(), 0L);
        long since = now - last;

        if (since < doubleSneakThreshold) {
            if (player.hasCooldown(Material.FEATHER)) {
                player.sendMessage("§cYour dash is on cooldown!");
                return;
            }

            dashPlayer(player);
            player.setCooldown(Material.FEATHER, (int) (dashCooldown / 50));
        }

        lastSneakTime.put(player.getUniqueId(), now);
    }

    private void dashPlayer(Player player) {
        Vector dir = player.getLocation().getDirection().normalize().multiply(2.5);
        dir.setY(0.3);
        player.setVelocity(dir);
        player.sendMessage("§bYou dashed forward!");
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1.0f, 1.5f);

        // Particle trail following the player for ~1 second (20 ticks)
        new BukkitRunnable() {
            int count = 0;
            @Override
            public void run() {
                if (count++ > 20) {
                    cancel();
                    return;
                }
                player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(0,1,0), 10, 0.2,0.2,0.2, 0.05);
                player.getWorld().spawnParticle(Particle.DRAGON_BREATH, player.getLocation().add(0,1,0), 5, 0.2,0.2,0.2, 0.05);
            }
        }.runTaskTimer(this, 0, 1);
    }
}
