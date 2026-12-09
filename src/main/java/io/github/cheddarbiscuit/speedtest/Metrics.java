package io.github.cheddarbiscuit.speedtest;

record Metrics(double server, double jitter, double ping, double download, double upload, boolean up) {
    static final Metrics FAILED = new Metrics(0, 0, 0, 0, 0, false);

    static final String SERVER_NAME = "speedtest_server_id";
    static final String SERVER_HELP = "Speedtest server ID used to test";
    static final String JITTER_NAME = "speedtest_jitter_latency_milliseconds";
    static final String JITTER_HELP = "Speedtest current Jitter in ms";
    static final String PING_NAME = "speedtest_ping_latency_milliseconds";
    static final String PING_HELP = "Speedtest current Ping in ms";
    static final String DOWNLOAD_NAME = "speedtest_download_bits_per_second";
    static final String DOWNLOAD_HELP = "Speedtest current Download Speed in bit/s";
    static final String UPLOAD_NAME = "speedtest_upload_bits_per_second";
    static final String UPLOAD_HELP = "Speedtest current Upload speed in bits/s";
    static final String UP_NAME = "speedtest_up";
    static final String UP_HELP = "Speedtest status whether the scrape worked";

    static final String HELP_PREFIX = "# HELP ";
    static final String TYPE_PREFIX = "# TYPE ";
    static final String GAUGE_TYPE = " gauge";
    static final String SPACE = " ";
    static final String NEWLINE = "\n";

    String prometheus() {
        return gauge(SERVER_NAME, SERVER_HELP, server)
                + gauge(JITTER_NAME, JITTER_HELP, jitter)
                + gauge(PING_NAME, PING_HELP, ping)
                + gauge(DOWNLOAD_NAME, DOWNLOAD_HELP, download)
                + gauge(UPLOAD_NAME, UPLOAD_HELP, upload)
                + gauge(UP_NAME, UP_HELP, up ? 1 : 0);
    }

    private static String gauge(String name, String help, double value) {
        return HELP_PREFIX + name + SPACE + help + NEWLINE
                + TYPE_PREFIX + name + GAUGE_TYPE + NEWLINE
                + name + SPACE + value + NEWLINE;
    }
}
