package pl.ogloszenia;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;

public final class Ogloszenia extends JavaPlugin implements Listener {

    private record Kolor(NamedTextColor text, BossBar.Color bar) {}
    private static final Map<String, Kolor> KOLORY = new LinkedHashMap<>();
    static {
        KOLORY.put("czerwony", new Kolor(NamedTextColor.RED, BossBar.Color.RED));
        KOLORY.put("zielony", new Kolor(NamedTextColor.GREEN, BossBar.Color.GREEN));
        KOLORY.put("niebieski", new Kolor(NamedTextColor.BLUE, BossBar.Color.BLUE));
        KOLORY.put("blekitny", new Kolor(NamedTextColor.AQUA, BossBar.Color.BLUE));
        KOLORY.put("zolty", new Kolor(NamedTextColor.YELLOW, BossBar.Color.YELLOW));
        KOLORY.put("zloty", new Kolor(NamedTextColor.GOLD, BossBar.Color.YELLOW));
        KOLORY.put("rozowy", new Kolor(NamedTextColor.LIGHT_PURPLE, BossBar.Color.PINK));
        KOLORY.put("fioletowy", new Kolor(NamedTextColor.DARK_PURPLE, BossBar.Color.PURPLE));
        KOLORY.put("bialy", new Kolor(NamedTextColor.WHITE, BossBar.Color.WHITE));
    }

    private BossBar bar;
    private BukkitTask task;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public void onDisable() {
        stop();
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!s.hasPermission("ogloszenia.admin")) {
            s.sendMessage(Component.text("Brak uprawnień.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("stop")) {
            stop();
            Bukkit.getOnlinePlayers().forEach(Player::clearTitle);
            s.sendMessage(Component.text("Wyłączono ogłoszenie.", NamedTextColor.GREEN));
            return true;
        }
        // od końca: czas, kolor, a wszystko przed nimi to treść
        Kolor kolor = args.length < 3 ? null : KOLORY.get(args[args.length - 2].toLowerCase(Locale.ROOT));
        int seconds = args.length < 3 ? 0 : seconds(args[args.length - 1]);
        if (kolor == null || seconds == 0) {
            s.sendMessage(Component.text("Użycie: /ogloszenie <treść> <kolor> <czas, np. 30s lub 5m>", NamedTextColor.RED));
            s.sendMessage(Component.text("Kolory: " + String.join(", ", KOLORY.keySet()), NamedTextColor.GRAY));
            return true;
        }
        announce(String.join(" ", Arrays.copyOf(args, args.length - 2)), kolor, seconds);
        return true;
    }

    /** Zwraca czas w sekundach (1 s - 60 min) albo 0, gdy zapis jest zły. */
    private static int seconds(String s) {
        String v = s.toLowerCase(Locale.ROOT);
        if (!v.matches("\\d{1,4}[sm]?")) return 0;
        int n = Integer.parseInt(v.replaceAll("[sm]", ""));
        if (v.endsWith("m")) n *= 60;
        return n <= 3600 ? n : 0;
    }

    private void announce(String message, Kolor kolor, int seconds) {
        stop(); // nowe ogłoszenie zastępuje poprzednie
        Component header = Component.text("OGŁOSZENIE!!!", kolor.text(), TextDecoration.BOLD);
        Component content = Component.text(message, kolor.text());
        bar = BossBar.bossBar(header.append(Component.text("  " + message, NamedTextColor.WHITE)
                .decoration(TextDecoration.BOLD, false)),
                1f, kolor.bar(), BossBar.Overlay.PROGRESS);

        // wielki napis na ekranie najwyżej 6 s, żeby nie zasłaniał gry; pasek u góry zostaje do końca
        Title title = Title.title(header, content, Title.Times.times(
                Duration.ofMillis(300), Duration.ofSeconds(Math.min(seconds, 6)), Duration.ofMillis(500)));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(title);
            p.showBossBar(bar);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f);
        }
        Bukkit.broadcast(Component.text()
                .append(header).append(Component.newline()).append(content).build());

        long end = System.currentTimeMillis() + seconds * 1000L;
        task = Bukkit.getScheduler().runTaskTimer(this, () -> {
            float left = (end - System.currentTimeMillis()) / (seconds * 1000f);
            if (left <= 0) stop();
            else bar.progress(Math.min(1f, left));
        }, 2L, 2L);
    }

    private void stop() {
        if (task != null) task.cancel();
        if (bar != null) Bukkit.getOnlinePlayers().forEach(p -> p.hideBossBar(bar));
        task = null;
        bar = null;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (bar != null) e.getPlayer().showBossBar(bar);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (!s.hasPermission("ogloszenia.admin")) return List.of();
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if (args.length == 1) out.add("stop");
        else if (args.length >= 3 && KOLORY.containsKey(args[args.length - 2].toLowerCase(Locale.ROOT)))
            out.addAll(List.of("10s", "30s", "1m", "5m"));
        else out.addAll(KOLORY.keySet());
        out.removeIf(x -> !x.startsWith(last));
        return out;
    }
}
