package com.example.nuclearmod.solver;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class ReactorBuilder {

    private static final int DEFAULT_PORT = 8123;
    private static final Material[] PALETTE = LatticeLibrary.acp100().builderPalette();

    private ReactorBuilder() {
    }

    public static void main(String[] args) throws IOException {
        int port = args.length == 0 ? DEFAULT_PORT : Integer.parseInt(args[0]);
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", exchange -> handle(exchange, port));
        server.start();
        System.out.println("Reactor builder: http://localhost:" + port
                + "  (Ctrl+C to stop)");
    }

    private static void handle(HttpExchange exchange, int port) throws IOException {
        try {
            String host = exchange.getRequestHeaders().getFirst("Host");
            if (!("localhost:" + port).equals(host) && !("127.0.0.1:" + port).equals(host)) {
                send(exchange, 403, "text/plain", "Only from this computer");
                return;
            }

            String path = exchange.getRequestURI().getPath();
            if ("/".equals(path) || "/reactor-builder.html".equals(path)) {
                String html;
                try (InputStream in = ReactorBuilder.class
                        .getResourceAsStream("/reactor-builder.html")) {
                    if (in == null) {
                        send(exchange, 500, "text/plain",
                                "reactor-builder.html is missing from the jar");
                        return;
                    }
                    html = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
                send(exchange, 200, "text/html", html);
                return;
            }

            if ("/solve".equals(path) && "POST".equals(exchange.getRequestMethod())) {
                String body = new String(exchange.getRequestBody().readNBytes(1_000_000),
                        StandardCharsets.UTF_8);
                try {
                    String json = solve(body);
                    send(exchange, 200, "application/json", json);
                } catch (RuntimeException e) {
                    String message = e.getMessage() == null ? e.toString() : e.getMessage();
                    send(exchange, 400, "text/plain", message);
                }
                return;
            }

            send(exchange, 404, "text/plain", "Not found");
        } finally {
            exchange.close();
        }
    }

    public static String solve(String request) {
        String trimmed = request == null ? "" : request.trim();
        String[] parts = trimmed.split("\\s+");
        if (parts.length != 6) {
            throw new IllegalArgumentException("Bad request");
        }
        int nx = number(parts[0], 13);
        int ny = number(parts[1], 13);
        int nz = number(parts[2], 8);
        int accuracy = number(parts[3], 6);
        boolean rim = "1".equals(parts[4]);
        String blocks = parts[5];
        int expected = nx * ny * nz;
        if (blocks.length() != expected) {
            throw new IllegalArgumentException("Expected " + expected + " blocks, got "
                    + blocks.length());
        }

        int rimSize = rim ? 1 : 0;
        int[][][] grid = new int[nz + 2 * rimSize][ny + 2 * rimSize][nx + 2 * rimSize];
        for (int k = 0; k < grid.length; k++) {
            for (int j = 0; j < grid[0].length; j++) {
                for (int i = 0; i < grid[0][0].length; i++) {
                    grid[k][j][i] = 3;
                }
            }
        }
        int index = 0;
        for (int k = 0; k < nz; k++) {
            for (int j = 0; j < ny; j++) {
                for (int i = 0; i < nx; i++, index++) {
                    char c = blocks.charAt(index);
                    if (c == '.') {
                        grid[k + rimSize][j + rimSize][i + rimSize] = -1;
                    } else if (c >= '0' && c <= '4') {
                        grid[k + rimSize][j + rimSize][i + rimSize] = c - '0';
                    } else {
                        throw new IllegalArgumentException("Unknown block: " + c);
                    }
                }
            }
        }

        long start = System.nanoTime();
        CoreModel model = CoreModel.fromBlocks(grid, 20.0, accuracy, PALETTE);
        Solution solution = DiffusionSolver.solve(model);
        double milliseconds = (System.nanoTime() - start) / 1_000_000.0;

        Solution.RegionMap regions = (i, j, k) -> {
            int bx = i / accuracy - rimSize;
            int by = j / accuracy - rimSize;
            int bz = k / accuracy - rimSize;
            return (bz * ny + by) * nx + bx;
        };
        double[] power = solution.relativePower(regions, nx * ny * nz);

        StringBuilder json = new StringBuilder(String.format(Locale.ROOT,
                "{\"k\":%.6f,\"ms\":%.1f,\"cells\":%d,\"residual\":%.1e,\"power\":[",
                solution.k(), milliseconds, model.cellCount(), solution.residual()));
        for (int i = 0; i < power.length; i++) {
            if (i != 0) {
                json.append(',');
            }
            json.append(String.format(Locale.ROOT, "%.4f", power[i]));
        }
        json.append("]}");
        return json.toString();
    }

    private static int number(String text, int max) {
        int value = Integer.parseInt(text);
        if (value < 1 || value > max) {
            throw new IllegalArgumentException("Expected 1 to " + max + ", got " + value);
        }
        return value;
    }

    private static void send(HttpExchange exchange, int status, String contentType,
                             String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
