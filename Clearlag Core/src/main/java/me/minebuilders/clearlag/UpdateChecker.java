package me.minebuilders.clearlag;

import me.minebuilders.clearlag.modules.EventModule;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Public, read-only Modrinth release checker for the independent ClearLag project. */
public final class UpdateChecker extends EventModule {
    public static final String PROJECT_SLUG = "clearlag-imjakedeason";
    public static final String PROJECT_URL = "https://modrinth.com/project/" + PROJECT_SLUG;
    private static final String API_URL = "https://api.modrinth.com/v2/project/" + PROJECT_SLUG + "/version?include_changelog=false";
    private volatile Release latest;
    private volatile long lastCheck;
    private volatile boolean checking;
    private volatile String lastError;

    public UpdateChecker() { refreshIfNeeded(true); }

    @Override public void setEnabled() {
        super.setEnabled();
        refreshIfNeeded(true);
    }

    public Release getLatest() { return latest; }
    public boolean isChecking() { return checking; }
    public String getLastError() { return lastError; }

    public void refreshIfNeeded(boolean force) {
        if (!Clearlag.getInstance().getConfig().getBoolean("updates.enabled", true)) return;
        long now = System.currentTimeMillis();
        long interval = Math.max(1, Clearlag.getInstance().getConfig().getInt("updates.check-interval-minutes", 15)) * 60_000L;
        if (checking || (!force && now - lastCheck < interval)) return;
        checking = true;
        CompletableFuture.runAsync(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(API_URL).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(7000);
                connection.setRequestProperty("User-Agent", "imjakedeason/ClearLag/1.0.0 (Paper plugin)");
                connection.setRequestProperty("Accept", "application/json");
                int status = connection.getResponseCode();
                if (status == 404) {
                    throw new IllegalStateException("MODRINTH_PROJECT_NOT_PUBLIC: Modrinth does not expose this project or its versions yet. Publish/approve the ClearLag project and its first release, then retry.");
                }
                if (status != 200) throw new IllegalStateException("Modrinth API returned HTTP " + status);
                StringBuilder body = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line; while ((line = reader.readLine()) != null) body.append(line);
                }
                Release found = parseLatest(body.toString());
                if (found == null) throw new IllegalStateException("No listed release version was found");
                latest = found;
                lastError = null;
                lastCheck = System.currentTimeMillis();
            } catch (Exception ex) {
                lastError = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                lastCheck = System.currentTimeMillis();
                Clearlag.getInstance().getLogger().warning("Unable to check Modrinth updates: " + lastError);
            } finally {
                if (connection != null) connection.disconnect();
                checking = false;
            }
        });
    }

    private Release parseLatest(String json) {
        // Split only top-level version objects; each contains nested dependency/file objects.
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        int objectStart = -1;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inString) {
                if (escaped) escaped = false;
                else if (c == '\\') escaped = true;
                else if (c == '\"') inString = false;
                continue;
            }
            if (c == '\"') { inString = true; continue; }
            if (c == '{') {
                if (depth == 0) objectStart = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0 && objectStart >= 0) {
                    String object = json.substring(objectStart, i + 1);
                    String type = field(object, "version_type");
                    String status = field(object, "status");
                    if ("release".equalsIgnoreCase(type) && (status == null || "listed".equalsIgnoreCase(status))) {
                        String version = field(object, "version_number");
                        String url = primaryFileUrl(object);
                        if (version != null) return new Release(version, url == null ? PROJECT_URL : url);
                    }
                    objectStart = -1;
                }
            }
        }
        return null;
    }

    private String primaryFileUrl(String versionObject) {
        // Modrinth version JSON stores direct CDN URLs inside the files array.
        // Prefer the file marked primary; fall back to the first file URL.
        Matcher primary = Pattern.compile("\\{[^{}]*?\\\"url\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"[^{}]*?\\\"primary\\\"\\s*:\\s*true[^{}]*?\\}").matcher(versionObject);
        if (primary.find()) return primary.group(1);
        Matcher reverse = Pattern.compile("\\{[^{}]*?\\\"primary\\\"\\s*:\\s*true[^{}]*?\\\"url\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"[^{}]*?\\}").matcher(versionObject);
        if (reverse.find()) return reverse.group(1);
        return field(versionObject, "url");
    }

    private void sendClickableLink(CommandSender sender, String label, String url, String hoverText) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§d" + label + " §7" + url);
            return;
        }
        TextComponent component = new TextComponent("[" + label + "]");
        component.setColor(ChatColor.LIGHT_PURPLE);
        component.setBold(true);
        component.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url));
        component.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new ComponentBuilder(hoverText).color(ChatColor.GRAY).create()));
        sender.spigot().sendMessage(component);
    }

    private String field(String json, String name) {
        Matcher m = Pattern.compile("\\\"" + Pattern.quote(name) + "\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    public boolean isUpdateAvailable() {
        Release release = latest;
        return release != null && compareVersions(release.version, Clearlag.getInstance().getDescription().getVersion()) > 0;
    }

    private int compareVersions(String a, String b) {
        String[] aa = a.split("[.+-]"), bb = b.split("[.+-]");
        for (int i = 0; i < Math.max(aa.length, bb.length); i++) {
            int av = i < aa.length ? numericPrefix(aa[i]) : 0;
            int bv = i < bb.length ? numericPrefix(bb[i]) : 0;
            if (av != bv) return Integer.compare(av, bv);
        }
        return 0;
    }
    private int numericPrefix(String value) {
        Matcher m = Pattern.compile("^\\d+").matcher(value);
        if (!m.find()) return 0;
        try { return Integer.parseInt(m.group()); } catch (NumberFormatException ignored) { return 0; }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!Clearlag.getInstance().getConfig().getBoolean("updates.notify-on-join", true)) return;
        if (!player.hasPermission("lagg.version")) return;
        refreshIfNeeded(false);
        Release cached = latest;
        if (cached != null) {
            sendJoinStatus(player, cached);
            return;
        }
        if (!checking && lastError != null) {
            if (lastError.startsWith("MODRINTH_PROJECT_NOT_PUBLIC:"))
                player.sendMessage("§5ClearLag §d" + Clearlag.getInstance().getDescription().getVersion() + " §8| Modrinth release pending");
            else
                player.sendMessage("§5ClearLag version: §d" + Clearlag.getInstance().getDescription().getVersion() + " §8(update check unavailable)");
            return;
        }
        // If first check is still in flight, send the result after it completes. Never block the server thread.
        CompletableFuture.runAsync(() -> {
            long until = System.currentTimeMillis() + 9000;
            while (checking && System.currentTimeMillis() < until) {
                try { Thread.sleep(100); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); return; }
            }
            Release result = latest;
            Bukkit.getScheduler().runTask(Clearlag.getInstance(), () -> {
                if (!player.isOnline()) return;
                if (result != null) sendJoinStatus(player, result);
                else if (lastError != null && lastError.startsWith("MODRINTH_PROJECT_NOT_PUBLIC:"))
                    player.sendMessage("§5ClearLag §d" + Clearlag.getInstance().getDescription().getVersion() + " §8| Modrinth release pending");
                else
                    player.sendMessage("§5ClearLag version: §d" + Clearlag.getInstance().getDescription().getVersion() + " §8(update check unavailable)");
            });
        });
    }

    private void sendJoinStatus(Player player, Release release) {
        String installed = Clearlag.getInstance().getDescription().getVersion();
        if (compareVersions(release.version, installed) > 0) {
            player.sendMessage("§5ClearLag §d" + installed + " §8→ §d" + release.version + " §8| §cUpdate available");
            sendClickableLink(player, "Check here", release.downloadUrl, "Download ClearLag " + release.version + " from Modrinth");
        } else {
            player.sendMessage("§5ClearLag version: §d" + installed + " §8(§aLatest§8)");
        }
    }

    public void sendVersion(CommandSender sender) {
        String installed = Clearlag.getInstance().getDescription().getVersion();
        sender.sendMessage("§5§lClearLag §8| §dVersion §f" + installed);
        sender.sendMessage("§7Developer: §dimjakedeason §8| §7Original creator: §dbob7l");
        sendClickableLink(sender, "Modrinth Project", PROJECT_URL, "Open the official ClearLag project page");
        sendClickableLink(sender, "GitHub Source", "https://github.com/imjakedeason/ClearLag", "View the ClearLag source code");
        sender.sendMessage("§8Originally created by bob7l; continued development and maintenance by imjakedeason.");
    }

    public void sendUpdate(CommandSender sender) {
        // Manual checks always request a fresh Modrinth result (subject to an already-running request).
        refreshIfNeeded(true);
        Release release = latest;
        if (release == null && checking) {
            sender.sendMessage("§5Checking Modrinth for ClearLag updates...");
            CompletableFuture.runAsync(() -> {
                long until = System.currentTimeMillis() + 9000;
                while (checking && System.currentTimeMillis() < until) {
                    try { Thread.sleep(100); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); return; }
                }
                Bukkit.getScheduler().runTask(Clearlag.getInstance(), () -> sendUpdateResult(sender));
            });
            return;
        }
        sendUpdateResult(sender);
    }

    private void sendUpdateResult(CommandSender sender) {
        Release release = latest;
        String installed = Clearlag.getInstance().getDescription().getVersion();
        sender.sendMessage("§5§lClearLag Update Check");
        if (release == null) {
            String detail = lastError == null ? "" : lastError;
            if (detail.startsWith("MODRINTH_PROJECT_NOT_PUBLIC:")) {
                sender.sendMessage("§eNo public ClearLag release is available on Modrinth yet.");
                sender.sendMessage("§7Publish/approve the project and upload its first release:");
            } else {
                sender.sendMessage("§cUpdate status unavailable; Modrinth could not be reached.");
            }
            sendClickableLink(sender, "Check here", PROJECT_URL, "Open the ClearLag Modrinth project");
            return;
        }
        if (compareVersions(release.version, installed) > 0) {
            sender.sendMessage("§eUpdate available: §d" + installed + " §7→ §a" + release.version);
            sendClickableLink(sender, "Check here", release.downloadUrl, "Download ClearLag " + release.version + " from Modrinth");
        } else {
            sender.sendMessage("§aYou're running the latest release (§d" + installed + "§a).");
        }
        sendClickableLink(sender, "Modrinth Project", PROJECT_URL, "Open the official ClearLag project page");
    }

    public static final class Release {
        public final String version, downloadUrl;
        Release(String version, String downloadUrl) { this.version = version; this.downloadUrl = downloadUrl; }
    }
}
