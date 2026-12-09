package io.github.cheddarbiscuit.speedtest;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

class SpeedtestTest {
    static final String RESULT = """
            {"%s":"%s","%s":{"%s":1234},"%s":{"%s":0.5,"%s":12.3},
             "%s":{"%s":12500000},"%s":{"%s":2500000}}
            """.formatted(Speedtest.FIELD_TYPE, Speedtest.TYPE_RESULT,
            Speedtest.FIELD_SERVER, Speedtest.FIELD_ID,
            Speedtest.FIELD_PING, Speedtest.FIELD_JITTER, Speedtest.FIELD_LATENCY,
            Speedtest.FIELD_DOWNLOAD, Speedtest.FIELD_BANDWIDTH,
            Speedtest.FIELD_UPLOAD, Speedtest.FIELD_BANDWIDTH);

    @TempDir
    Path directory;

    @Test
    void parsesOoklaResultAndConvertsBytesToBits() {
        assertEquals(new Metrics(1234, 0.5, 12.3, 100000000, 20000000, true), Speedtest.parse(RESULT));
    }

    @Test
    void rejectsErrorsMissingFieldsAndInvalidMeasurements() {
        for (String invalid : List.of("not json", "null", "[]", "{}", "{\"" + Speedtest.FIELD_TYPE + "\":\"log\"}",
                "{\"" + Speedtest.FIELD_ERROR + "\":\"socket failure\"}",
                RESULT.replace("\"" + Speedtest.FIELD_BANDWIDTH + "\":12500000", ""),
                RESULT.replace("12.3", "-1"), RESULT.replace("12.3", "\"NaN\""),
                RESULT.replace("12.3", "1e309"), RESULT.replace("12500000", "1e308"))) {
            assertThrows(IllegalArgumentException.class, () -> Speedtest.parse(invalid));
        }
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void invokesOfficialCliWithSeparateArgumentsAndOptionalServer() throws Exception {
        Path arguments = directory.resolve("arguments");
        Speedtest cli = cli("""
                if [ "$1" = "%s" ]; then
                  echo "%s"
                  exit 0
                fi
                printf '%%s\\n' "$@" > '%s'
                cat <<'RESULT'
                %s
                RESULT
                """.formatted(Speedtest.VERSION_FLAG, Speedtest.VERSION_BANNER, arguments, RESULT), "42", 2);
        cli.checkBinary();
        assertTrue(cli.run().up());
        var expected = new java.util.ArrayList<>(Speedtest.RUN_ARGS);
        expected.add(Speedtest.SERVER_ID_ARG + "42");
        assertEquals(expected, Files.readAllLines(arguments));

        assertTrue(cli("cat <<'RESULT'\n" + RESULT + "\nRESULT\n", "", 2).run().up());
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void handlesNonzeroExitMissingBinaryAndWrongImplementation() throws Exception {
        assertThrows(IOException.class, () -> cli("exit 1\n", "", 2).run());
        assertThrows(IOException.class, () -> cli("echo unofficial\n", "", 2).checkBinary());
        assertThrows(IOException.class,
                () -> new Speedtest(new Config(Config.DEFAULT_PORT, 1, 0, Config.DEFAULT_SERVER, directory.resolve("missing").toString())).run());
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void killsTimedOutProcess() throws Exception {
        Path pid = directory.resolve("pid");
        Speedtest cli = cli("echo $$ > '" + pid + "'\nexec sleep 30\n", "", 1);
        assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> assertThrows(IOException.class, cli::run));
        ProcessHandle process = ProcessHandle.of(Long.parseLong(Files.readString(pid).trim())).orElse(null);
        if (process != null) {
            process.onExit().get(2, java.util.concurrent.TimeUnit.SECONDS);
            assertFalse(process.isAlive());
        }
    }

    private Speedtest cli(String body, String server, int timeout) throws IOException {
        Path binary = directory.resolve("speedtest");
        Files.writeString(binary, "#!/bin/sh\n" + body);
        Files.setPosixFilePermissions(binary, PosixFilePermissions.fromString("rwx------"));
        return new Speedtest(new Config(Config.DEFAULT_PORT, timeout, 0, server, binary.toString()));
    }
}
