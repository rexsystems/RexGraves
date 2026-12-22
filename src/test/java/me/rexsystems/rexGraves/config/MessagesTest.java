package me.rexsystems.rexGraves.config;

import me.rexsystems.rexGraves.util.MessageService;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class MessagesTest {

    private static final Pattern KEY = Pattern.compile("(?:prefixed|message)\\(\"([a-z-]+)\"");

    private final YamlConfiguration config =
            YamlConfiguration.loadConfiguration(Path.of("src/main/resources/config.yml").toFile());

    @Test
    void everyMessageUsedInCodeIsInTheConfig() throws IOException {
        Set<String> missing = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher matcher = KEY.matcher(Files.readString(file));
                while (matcher.find()) {
                    if (!config.isString("messages." + matcher.group(1))) {
                        missing.add(matcher.group(1));
                    }
                }
            }
        }
        assertEquals(Set.of(), missing);
    }

    @Test
    void noMessageShowsRawTags() {
        for (String key : config.getConfigurationSection("messages").getKeys(false)) {
            String raw = config.getString("messages." + key).replace("<prefix>", "");
            String text = PlainTextComponentSerializer.plainText().serialize(MessageService.parse(raw));
            String withoutUsage = text.replaceAll("<(id|index|player|page|command)>", "");
            assertFalse(withoutUsage.contains("<") || withoutUsage.contains(">"), key + ": " + text);
        }
    }

    @Test
    void defaultVersionMatchesTheUpdater() {
        assertEquals(ConfigAutoUpdater.CURRENT_CONFIG_VERSION, config.getInt("config-version"));
    }
}
