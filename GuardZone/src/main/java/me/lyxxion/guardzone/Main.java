package me.lyxxion.guardzone;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.block.BlockID;
import cn.nukkit.block.BlockFlowingLava;
import cn.nukkit.block.BlockFlowingWater;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.entity.item.EntityArmorStand;
import cn.nukkit.entity.item.EntityPainting;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.block.BlockBreakEvent;
import cn.nukkit.event.block.BlockFromToEvent;
import cn.nukkit.event.block.BlockPlaceEvent;
import cn.nukkit.event.block.ItemFrameUseEvent;
import cn.nukkit.event.block.LiquidFlowEvent;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.event.entity.ProjectileLaunchEvent;
import cn.nukkit.event.player.PlayerBucketEmptyEvent;
import cn.nukkit.event.player.PlayerBucketFillEvent;
import cn.nukkit.event.player.PlayerDropItemEvent;
import cn.nukkit.event.player.PlayerFoodLevelChangeEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.form.response.CustomResponse;
import cn.nukkit.form.response.SimpleResponse;
import cn.nukkit.form.window.CustomForm;
import cn.nukkit.form.window.SimpleForm;
import cn.nukkit.level.Level;
import cn.nukkit.math.BlockFace;
import cn.nukkit.math.Vector3;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.TextFormat;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Main extends PluginBase implements Listener {

    private Config regions;
    private final Map<String, Vector3> pos1Selections = new HashMap<>();
    private final Map<String, Vector3> pos2Selections = new HashMap<>();
    private final Map<String, Boolean> bypass = new HashMap<>();
    private final String[] subcommands = {"pos1", "pos2", "create <name>", "list", "delete <name>", "bypass"};

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Could not create data folder: " + getDataFolder().getAbsolutePath());
        }
        this.regions = new Config(new File(getDataFolder(), "guardzones.yml"), Config.YAML);
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info(TextFormat.GREEN + "GuardZone Active - Author: Lyxxion");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("guardzone")) {
            return false;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(TextFormat.RED + "This command can only be used in-game.");
            return true;
        }
        if (!player.isOp() && !player.hasPermission("guardzone.perm")) {
            player.sendMessage(TextFormat.RED + "You do not have permission to use this command.");
            return true;
        }
        if (args.length == 0 || (args.length == 1 && args[0].isBlank())) {
            sendSubcommandList(player);
            return true;
        }
        String sub = args[0].toLowerCase();
        String name = player.getName();
        switch (sub) {
            case "pos1" -> {
                Vector3 position = new Vector3(player.getFloorX(), player.getFloorY(), player.getFloorZ());
                pos1Selections.put(name, position);
                player.sendMessage(TextFormat.GREEN + "First position set at " + position.getFloorX() + ", " + position.getFloorY() + ", " + position.getFloorZ());
            }
            case "pos2" -> {
                Vector3 position = new Vector3(player.getFloorX(), player.getFloorY(), player.getFloorZ());
                pos2Selections.put(name, position);
                player.sendMessage(TextFormat.GREEN + "Second position set at " + position.getFloorX() + ", " + position.getFloorY() + ", " + position.getFloorZ());
            }
            case "create" -> {
                if (args.length < 2) {
                    player.sendMessage(TextFormat.RED + "Usage: /guardzone create <name>");
                    return true;
                }
                createRegion(player, args[1]);
            }
            case "list" -> openRegionList(player);
            case "delete" -> {
                if (args.length < 2) {
                    player.sendMessage(TextFormat.RED + "Usage: /guardzone delete <name>");
                    return true;
                }
                String region = args[1];
                if (!regions.exists(region)) {
                    player.sendMessage(TextFormat.RED + "Region not found.");
                    return true;
                }
                regions.remove(region);
                regions.save();
                player.sendMessage(TextFormat.GREEN + "Region deleted: " + region);
            }
            case "bypass" -> {
                if (bypass.containsKey(name)) {
                    bypass.remove(name);
                    player.sendMessage(TextFormat.RED + "Region bypass disabled.");
                } else {
                    bypass.put(name, true);
                    player.sendMessage(TextFormat.GREEN + "Region bypass enabled.");
                }
            }
            default -> sendSubcommandList(player);
        }
        return true;
    }

    private void sendSubcommandList(Player player) {
        player.sendMessage(TextFormat.GOLD + "=== GuardZone Commands ===");
        for (String cmd : subcommands) {
            player.sendMessage(TextFormat.YELLOW + "/guardzone " + cmd);
        }
    }

    private void createRegion(Player player, String regionName) {
        if (regions.exists(regionName)) {
            player.sendMessage(TextFormat.RED + "A region with that name already exists.");
            return;
        }
        Vector3 pos1 = pos1Selections.get(player.getName());
        Vector3 pos2 = pos2Selections.get(player.getName());
        if (pos1 == null || pos2 == null) {
            player.sendMessage(TextFormat.RED + "Use /guardzone pos1 and /guardzone pos2 to select the area first.");
            return;
        }
        Level level = player.getLevel();
        int minX = Math.min(pos1.getFloorX(), pos2.getFloorX());
        int minY = Math.min(pos1.getFloorY(), pos2.getFloorY());
        int minZ = Math.min(pos1.getFloorZ(), pos2.getFloorZ());
        int maxX = Math.max(pos1.getFloorX(), pos2.getFloorX());
        int maxY = Math.max(pos1.getFloorY(), pos2.getFloorY());
        int maxZ = Math.max(pos1.getFloorZ(), pos2.getFloorZ());
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("break", false);
        settings.put("place", false);
        settings.put("interact", false);
        settings.put("pvp", false);
        settings.put("drop", false);
        settings.put("fall", false);
        settings.put("hunger", false);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("world", level.getFolderName());
        data.put("minX", minX);
        data.put("minY", minY);
        data.put("minZ", minZ);
        data.put("maxX", maxX);
        data.put("maxY", maxY);
        data.put("maxZ", maxZ);
        data.put("settings", settings);
        regions.set(regionName, data);
        regions.save();
        player.sendMessage(TextFormat.GREEN + "Region created! Opening settings menu...");
        openRegionSettings(player, regionName);
    }

    private void openRegionList(Player player) {
        Map<String, Object> all = regions.getAll();
        SimpleForm form = new SimpleForm("Saved Guard Zones").content("Select a region to edit:");
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, Object> entry : all.entrySet()) {
            String region = entry.getKey();
            String world = "?";
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> map && map.get("world") != null) {
                world = String.valueOf(map.get("world"));
            }
            names.add(region);
            form.addButton(TextFormat.BOLD + region + "\n" + TextFormat.GRAY + world);
        }
        form.onSubmit((p, response) -> {
            if (response == null) return;
            int idx = response.buttonId();
            if (idx >= 0 && idx < names.size()) {
                openRegionSettings(p, names.get(idx));
            }
        });
        form.send(player);
    }

    @SuppressWarnings("unchecked")
    private void openRegionSettings(Player player, String regionName) {
        Object raw = regions.get(regionName);
        if (!(raw instanceof Map<?, ?> rawMap)) {
            return;
        }
        Map<String, Object> data = (Map<String, Object>) rawMap;
        Map<String, Object> settings = data.get("settings") instanceof Map<?, ?> existing
                ? new LinkedHashMap<>((Map<String, Object>) existing)
                : new LinkedHashMap<>();
        CustomForm form = new CustomForm("Settings: " + regionName)
                .addToggle("Block Breaking", boolSetting(settings, "break"))
                .addToggle("Block Placing (includes flowing water)", boolSetting(settings, "place"))
                .addToggle("Interaction (frames, armor stands)", boolSetting(settings, "interact"))
                .addToggle("PvP", boolSetting(settings, "pvp"))
                .addToggle("Item Dropping", boolSetting(settings, "drop"))
                .addToggle("Fall Damage", boolSetting(settings, "fall"))
                .addToggle("Hunger", boolSetting(settings, "hunger"))
                .submitButton("Save");
        form.onSubmit((p, response) -> {
            if (response == null) return;
            Map<String, Object> newSettings = new LinkedHashMap<>();
            newSettings.put("break", response.getToggleResponse(1));
            newSettings.put("place", response.getToggleResponse(2));
            newSettings.put("interact", response.getToggleResponse(3));
            newSettings.put("pvp", response.getToggleResponse(4));
            newSettings.put("drop", response.getToggleResponse(5));
            newSettings.put("fall", response.getToggleResponse(6));
            newSettings.put("hunger", response.getToggleResponse(7));
            data.put("settings", newSettings);
            regions.set(regionName, data);
            regions.save();
            StringBuilder status = new StringBuilder();
            status.append(TextFormat.GOLD + "Guard Zone: " + TextFormat.YELLOW + regionName + "\n");
            status.append(TextFormat.WHITE + "Block Break: ").append(stateText((boolean) newSettings.get("break"))).append("\n");
            status.append("Block Place: ").append(stateText((boolean) newSettings.get("place"))).append("\n");
            status.append("Interaction: ").append(stateText((boolean) newSettings.get("interact"))).append("\n");
            status.append("PvP: ").append(stateText((boolean) newSettings.get("pvp"))).append("\n");
            status.append("Drop: ").append(stateText((boolean) newSettings.get("drop"))).append("\n");
            status.append("Fall Damage: ").append(stateText((boolean) newSettings.get("fall"))).append("\n");
            status.append("Hunger: ").append(stateText((boolean) newSettings.get("hunger")));
            p.sendMessage(status.toString());
        });
        form.send(player);
    }

    private String stateText(boolean blocked) {
        return blocked ? TextFormat.RED + "Blocked" : TextFormat.GREEN + "Allowed";
    }

    private boolean boolSetting(Map<String, Object> settings, String key) {
        return settings.getOrDefault(key, false) instanceof Boolean b && b;
    }

    private boolean checkRegion(Block block, String type, Player actor) {
        if (block == null || block.getLevel() == null) {
            return false;
        }
        return checkRegion(block.getFloorX(), block.getFloorY(), block.getFloorZ(), block.getLevel(), type, actor);
    }

    private Block getAdjacentBlock(Block block, BlockFace face) {
        if (block == null || face == null) {
            return null;
        }
        return block.getSide(face);
    }

    private boolean checkRegion(Vector3 pos, Level level, String type, Player actor) {
        if (pos == null || level == null) {
            return false;
        }
        return checkRegion(pos.getFloorX(), pos.getFloorY(), pos.getFloorZ(), level, type, actor);
    }

    @SuppressWarnings("unchecked")
    private boolean checkRegion(int x, int y, int z, Level level, String type, Player actor) {
        if (level == null) {
            return false;
        }
        if (actor != null && actor.isOp() && bypass.containsKey(actor.getName())) {
            return false;
        }
        String world = level.getName();
        for (Object raw : regions.getAll().values()) {
            if (!(raw instanceof Map<?, ?> map)) {
                continue;
            }
            Object worldObj = map.get("world");
            if (worldObj == null || !world.equals(String.valueOf(worldObj))) {
                continue;
            }
            int minX = toInt(map.get("minX"));
            int minY = toInt(map.get("minY"));
            int minZ = toInt(map.get("minZ"));
            int maxX = toInt(map.get("maxX"));
            int maxY = toInt(map.get("maxY"));
            int maxZ = toInt(map.get("maxZ"));
            if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) {
                continue;
            }
            Object settingsObj = map.get("settings");
            if (settingsObj instanceof Map<?, ?> settingsMap) {
                Object flag = ((Map<String, Object>) settingsMap).get(type);
                if (flag instanceof Boolean b && b) {
                    return true;
                }
            }
        }
        return false;
    }

    private int toInt(Object value) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value instanceof String s) {
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        if (checkRegion(event.getBlock(), "break", event.getPlayer())) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        if (checkRegion(event.getBlock(), "place", event.getPlayer())) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onFromTo(BlockFromToEvent event) {
        Block from = event.getFrom();
        Block to = event.getTo();
        if (from == null || to == null || from.getLevel() == null || to.getLevel() == null) {
            return;
        }
        boolean targetProtected = checkRegion(to, "place", null);
        boolean sourceProtected = checkRegion(from, "place", null);
        if (targetProtected && !sourceProtected) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onLiquidFlow(LiquidFlowEvent event) {
        Block from = event.getSource();
        Block to = event.getTo();
        if (from == null || to == null || from.getLevel() == null || to.getLevel() == null) {
            return;
        }
        if (!(from instanceof BlockFlowingWater) && !(from instanceof BlockFlowingLava)) {
            return;
        }
        boolean targetProtected = checkRegion(to, "place", null);
        boolean sourceProtected = checkRegion(from, "place", null);
        if (targetProtected && !sourceProtected) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Block clicked = event.getBlockClicked();
        BlockFace face = event.getBlockFace();
        Block target = getAdjacentBlock(clicked, face);
        if (checkRegion(clicked, "place", event.getPlayer()) || checkRegion(target, "place", event.getPlayer()) ||
                checkRegion(clicked, "interact", event.getPlayer()) || checkRegion(target, "interact", event.getPlayer())) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (checkRegion(event.getBlockClicked(), "break", event.getPlayer())) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        if (block == null) {
            return;
        }
        if (checkRegion(block, "interact", player)) {
            if (event.getAction() == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
                event.setCancelled();
                return;
            }
            if (event.getAction() == PlayerInteractEvent.Action.PHYSICAL && BlockID.FARMLAND.equals(block.getId())) {
                event.setCancelled();
            }
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (checkRegion(event.getPlayer().getPosition(), event.getPlayer().getLevel(), "drop", event.getPlayer())) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onFood(PlayerFoodLevelChangeEvent event) {
        if (checkRegion(event.getPlayer().getPosition(), event.getPlayer().getLevel(), "hunger", event.getPlayer())) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        Entity shooter = event.getShooter();
        if (!(shooter instanceof Player player)) {
            return;
        }
        if (checkRegion(player.getPosition(), player.getLevel(), "interact", player)) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && checkRegion(victim.getPosition(), victim.getLevel(), "fall", victim)) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onAttack(EntityDamageByEntityEvent event) {
        Entity victim = event.getEntity();
        Entity damager = event.getDamager();
        if (!(damager instanceof Player attacker)) {
            return;
        }
        if (victim instanceof Player victimPlayer && checkRegion(victimPlayer.getPosition(), victimPlayer.getLevel(), "pvp", attacker)) {
            event.setCancelled();
            return;
        }
        if (victim instanceof EntityArmorStand || victim instanceof EntityPainting) {
            if (checkRegion(victim.getPosition(), victim.getLevel(), "break", attacker)
                    || checkRegion(victim.getPosition(), victim.getLevel(), "interact", attacker)) {
                event.setCancelled();
            }
        }
    }

    @EventHandler
    public void onItemFrameUse(ItemFrameUseEvent event) {
        Player player = event.getPlayer();
        Block frameBlock = event.getBlock();
        if (frameBlock == null) {
            return;
        }
        if (checkRegion(frameBlock, "interact", player) || checkRegion(frameBlock, "break", player)) {
            event.setCancelled();
        }
    }
}
