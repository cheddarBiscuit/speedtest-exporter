package io.github.cheddarbiscuit.speedtest;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigTest {
    @Test
    void defaultsMatchUpstream() {
        assertEquals(new Config(Config.DEFAULT_PORT, Config.DEFAULT_TIMEOUT_SECONDS, Config.DEFAULT_CACHE_SECONDS,
                Config.DEFAULT_SERVER, Config.DEFAULT_BINARY), Config.fromEnvironment(Map.of()));
    }

    @Test
    void acceptsConfiguration() {
        assertEquals(new Config(8080, 30, 600, "1234", "/usr/bin/speedtest"),
                Config.fromEnvironment(Map.of(Config.ENV_PORT, "8080", Config.ENV_TIMEOUT, "30",
                        Config.ENV_CACHE_FOR, "600", Config.ENV_SERVER, "1234",
                        Config.ENV_BINARY, "/usr/bin/speedtest")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "65536", "abc", "2147483648"})
    void rejectsInvalidPorts(String port) {
        assertThrows(IllegalArgumentException.class,
                () -> Config.fromEnvironment(Map.of(Config.ENV_PORT, port)));
    }

    @Test
    void rejectsInvalidTimeoutCacheAndServer() {
        for (var entry : Map.of(Config.ENV_TIMEOUT, "0", Config.ENV_CACHE_FOR, "-1",
                Config.ENV_SERVER, "123 --anything", Config.ENV_BINARY, " ").entrySet()) {
            assertThrows(IllegalArgumentException.class,
                    () -> Config.fromEnvironment(Map.of(entry.getKey(), entry.getValue())));
        }
    }
}
