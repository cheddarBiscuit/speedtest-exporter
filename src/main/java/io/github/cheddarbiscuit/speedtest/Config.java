package io.github.cheddarbiscuit.speedtest;

import java.util.Map;

record Config(int port, int timeoutSeconds, int cacheSeconds, String server, String binary) {
    static final String ENV_SERVER = "SPEEDTEST_SERVER";
    static final String ENV_BINARY = "SPEEDTEST_BINARY";
    static final String ENV_PORT = "SPEEDTEST_PORT";
    static final String ENV_TIMEOUT = "SPEEDTEST_TIMEOUT";
    static final String ENV_CACHE_FOR = "SPEEDTEST_CACHE_FOR";

    static final String DEFAULT_SERVER = "";
    static final String DEFAULT_BINARY = "speedtest";
    static final int DEFAULT_PORT = 9798;
    static final int DEFAULT_TIMEOUT_SECONDS = 90;
    static final int DEFAULT_CACHE_SECONDS = 0;
    static final int MAX_PORT = 65535;

    static final String SERVER_ID_PATTERN = "[1-9][0-9]*";

    static final String SERVER_INVALID_MESSAGE = ENV_SERVER + " must be a positive numeric server ID";
    static final String BINARY_BLANK_MESSAGE = ENV_BINARY + " must not be blank";
    static final String INTEGER_RANGE_MESSAGE = " must be an integer between ";

    static Config fromEnvironment(Map<String, String> env) {
        String server = env.getOrDefault(ENV_SERVER, DEFAULT_SERVER);
        if (!server.isEmpty() && !server.matches(SERVER_ID_PATTERN)) {
            throw new IllegalArgumentException(SERVER_INVALID_MESSAGE);
        }
        String binary = env.getOrDefault(ENV_BINARY, DEFAULT_BINARY);
        if (binary.isBlank()) {
            throw new IllegalArgumentException(BINARY_BLANK_MESSAGE);
        }
        return new Config(
                integer(env, ENV_PORT, DEFAULT_PORT, 1, MAX_PORT),
                integer(env, ENV_TIMEOUT, DEFAULT_TIMEOUT_SECONDS, 1, Integer.MAX_VALUE),
                integer(env, ENV_CACHE_FOR, DEFAULT_CACHE_SECONDS, 0, Integer.MAX_VALUE),
                server, binary);
    }

    private static int integer(Map<String, String> env, String name, int fallback, int min, int max) {
        try {
            int value = Integer.parseInt(env.getOrDefault(name, Integer.toString(fallback)));
            if (value >= min && value <= max) {
                return value;
            }
        } catch (NumberFormatException ignored) {
        }
        throw new IllegalArgumentException(name + INTEGER_RANGE_MESSAGE + min + " and " + max);
    }
}
