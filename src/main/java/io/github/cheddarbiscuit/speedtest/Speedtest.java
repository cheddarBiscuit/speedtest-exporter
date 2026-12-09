package io.github.cheddarbiscuit.speedtest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

final class Speedtest {
    static final int MAX_OUTPUT_BYTES = 1024 * 1024;

    static final String VERSION_FLAG = "--version";
    static final String VERSION_BANNER = "Speedtest by Ookla";
    static final List<String> RUN_ARGS = List.of("--format=json", "--progress=no",
            "--accept-license", "--accept-gdpr");
    static final String SERVER_ID_ARG = "--server-id=";
    static final String TEMP_PREFIX = "speedtest-";
    static final String TEMP_SUFFIX = ".json";

    static final String INSTALL_MESSAGE =
            "Install the official Ookla Speedtest CLI: https://www.speedtest.net/apps/cli";
    static final String TIMEOUT_MESSAGE = "Speedtest CLI timed out";
    static final String EXIT_STATUS_MESSAGE = "Speedtest CLI exited with status ";
    static final String OUTPUT_TOO_LARGE_MESSAGE = "Speedtest CLI output exceeds size limit";
    static final String NOT_SUCCESSFUL_MESSAGE = "Not a successful speedtest result";
    static final String INVALID_RESULT_MESSAGE = "Invalid Speedtest CLI result";
    static final String BANDWIDTH_RANGE_MESSAGE = "Bandwidth out of range";
    static final String EXPECTED_NUMERIC_MESSAGE = "Expected numeric ";
    static final String INVALID_FIELD_MESSAGE = "Invalid ";

    static final String FIELD_ERROR = "error";
    static final String FIELD_TYPE = "type";
    static final String TYPE_RESULT = "result";
    static final String FIELD_SERVER = "server";
    static final String FIELD_PING = "ping";
    static final String FIELD_DOWNLOAD = "download";
    static final String FIELD_UPLOAD = "upload";
    static final String FIELD_ID = "id";
    static final String FIELD_JITTER = "jitter";
    static final String FIELD_LATENCY = "latency";
    static final String FIELD_BANDWIDTH = "bandwidth";

    private final Config config;

    Speedtest(Config config) {
        this.config = config;
    }

    void checkBinary() throws IOException, InterruptedException {
        if (!execute(List.of(config.binary(), VERSION_FLAG)).contains(VERSION_BANNER)) {
            throw new IOException(INSTALL_MESSAGE);
        }
    }

    Metrics run() throws IOException, InterruptedException {
        var command = new ArrayList<String>();
        command.add(config.binary());
        command.addAll(RUN_ARGS);
        if (!config.server().isEmpty()) {
            command.add(SERVER_ID_ARG + config.server());
        }
        return parse(execute(command));
    }

    private String execute(List<String> command) throws IOException, InterruptedException {
        // A file avoids filling a pipe while waiting for the CLI to exit.
        Path output = Files.createTempFile(TEMP_PREFIX, TEMP_SUFFIX);
        Process process = null;
        try {
            process = new ProcessBuilder(command)
                    .redirectOutput(output.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!process.waitFor(config.timeoutSeconds(), TimeUnit.SECONDS)) {
                throw new IOException(TIMEOUT_MESSAGE);
            }
            if (process.exitValue() != 0) {
                throw new IOException(EXIT_STATUS_MESSAGE + process.exitValue());
            }
            try (var input = Files.newInputStream(output)) {
                byte[] bytes = input.readNBytes(MAX_OUTPUT_BYTES + 1);
                if (bytes.length > MAX_OUTPUT_BYTES) {
                    throw new IOException(OUTPUT_TOO_LARGE_MESSAGE);
                }
                return new String(bytes, StandardCharsets.UTF_8);
            }
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
            Files.deleteIfExists(output);
        }
    }

    static Metrics parse(String json) {
        try {
            JsonObject result = JsonParser.parseString(json).getAsJsonObject();
            if (result.has(FIELD_ERROR) || !TYPE_RESULT.equals(result.get(FIELD_TYPE).getAsString())) {
                throw new IllegalArgumentException(NOT_SUCCESSFUL_MESSAGE);
            }
            return new Metrics(number(result.getAsJsonObject(FIELD_SERVER), FIELD_ID),
                    number(result.getAsJsonObject(FIELD_PING), FIELD_JITTER),
                    number(result.getAsJsonObject(FIELD_PING), FIELD_LATENCY),
                    bitsPerSecond(result.getAsJsonObject(FIELD_DOWNLOAD)),
                    bitsPerSecond(result.getAsJsonObject(FIELD_UPLOAD)), true);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(INVALID_RESULT_MESSAGE, e);
        }
    }

    private static double bitsPerSecond(JsonObject transfer) {
        double bits = number(transfer, FIELD_BANDWIDTH) * 8;
        if (!Double.isFinite(bits)) {
            throw new IllegalArgumentException(BANDWIDTH_RANGE_MESSAGE);
        }
        return bits;
    }

    private static double number(JsonObject object, String field) {
        var value = object.getAsJsonPrimitive(field);
        if (!value.isNumber()) {
            throw new IllegalArgumentException(EXPECTED_NUMERIC_MESSAGE + field);
        }
        double number = value.getAsDouble();
        if (!Double.isFinite(number) || number < 0) {
            throw new IllegalArgumentException(INVALID_FIELD_MESSAGE + field);
        }
        return number;
    }
}
