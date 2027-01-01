package com.example.nuclearmod.solver;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ReactorBuilder {
    private static int port = 8123;
    private static final int LONGEST_EDGE = 64;
    private static final int MOST_BLOCKS = 20_000;
    private static final Map<Character, Block> BLOCKS = Map.of('3', Block.fuel(3), '4', Block.fuel(4),
            '5', Block.fuel(5), 'e', Block.fuel(4.5), 'C', Block.CONTROL_ROD, 'W', Block.WATER,
            'G', Block.GRAPHITE, 'R', Block.REFLECTOR, 'S', Block.CASING);
    private static final double SIMPLE_TEMPERATURE = 560;

    private static final double STEP_BUDGET = 0.2;
    private static Playing playing;
    private static int runs;

    private static final class Playing {
        final int id;
        final Running run;
        final LiveCore live;
        final SteamCircuit steam;
        String controls = "";

        Playing(int id, Running run, LiveCore live) {
            this.id = id;
            this.run = run;
            this.live = live;
            steam = live.connectSteam(run.loop());
        }
    }

    private ReactorBuilder() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", ReactorBuilder::handle);
        server.start();
        System.out.println("Reactor builder: http://localhost:" + port + "  (Ctrl+C to stop)");
    }

    private static void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            String host = exchange.getRequestHeaders().getFirst("Host");
            if (!("localhost:" + port).equals(host) && !("127.0.0.1:" + port).equals(host)) {
                send(exchange, 403, "text/plain", "Only from this computer");
            } else if (path.equals("/")) {
                try (InputStream page = ReactorBuilder.class.getResourceAsStream("/reactor-builder.html")) {
                    send(exchange, 200, "text/html", new String(page.readAllBytes(), StandardCharsets.UTF_8));
                }
            } else if (List.of("/solve", "/heat", "/life", "/stop", "/run", "/step").contains(path) && exchange.getRequestMethod().equals("POST")) {
                String request = new String(exchange.getRequestBody().readNBytes(MOST_BLOCKS + 1000), StandardCharsets.UTF_8);
                try {
                    send(exchange, 200, "application/json", switch (path) {
                        case "/heat" -> heat(request);
                        case "/life" -> life(request);
                        case "/stop" -> stop(request);
                        case "/run" -> run(request);
                        case "/step" -> step(request);
                        default -> solve(request);
                    });
                } catch (SolverException | IllegalArgumentException e) {
                    send(exchange, 422, "text/plain", String.valueOf(e.getMessage()));
                }
            } else {
                send(exchange, 404, "text/plain", "Not found");
            }
        }
    }

    static String solve(String request) {
        Layout layout = new Layout(request.trim().split("\\s+"), 6);
        long begin = System.nanoTime();
        CoreModel model = layout.reactor.uniform(SIMPLE_TEMPERATURE, 0);
        Solution solution = DiffusionSolver.solve(model, SolverOptions.NODAL, null);
        double ms = (System.nanoTime() - begin) / 1e6;
        int m = layout.m;
        int rim = layout.rim;
        double[] power = solution.relativePower((i, j, k) -> ((k / m - rim) * layout.ny + j / m - rim) * layout.nx
                + i / m - rim, layout.places());
        StringBuilder out = new StringBuilder(String.format(Locale.ROOT,
                "{\"k\":%.6f,\"ms\":%.1f,\"enclosed\":%b,\"cells\":%d,\"residual\":%.1e,\"nodal\":%b,",
                solution.k(), ms, layout.enclosed, model.cellCount(), solution.residual(), solution.isNodal()));
        list(out, "power", power, "%.4f");
        list(out.append(','), "idle", layout.idle(), "%.0f");
        return out.append('}').toString();
    }

    private static void list(StringBuilder out, String name, double[] values, String format) {
        out.append('"').append(name).append("\":[");
        for (int b = 0; b < values.length; b++) {
            out.append(b == 0 ? "" : ",").append(String.format(Locale.ROOT, format, values[b]));
        }
        out.append(']');
    }

    private static final class Layout {
        final int nx;
        final int ny;
        final int nz;
        final int m;
        final int rim;
        final String codes;
        final Reactor reactor;
        final boolean enclosed;

        Layout(String[] parts, int length) {
            if (parts.length != length) {
                throw new IllegalArgumentException("Bad request");
            }
            nx = number(parts[0], LONGEST_EDGE);
            ny = number(parts[1], LONGEST_EDGE);
            nz = number(parts[2], LONGEST_EDGE);
            m = number(parts[3], 6);
            codes = parts[5];
            if (places() > MOST_BLOCKS) {
                throw new IllegalArgumentException("At most " + MOST_BLOCKS + " blocks on this page");
            }
            if (codes.length() != places()) {
                throw new IllegalArgumentException("Expected " + places() + " blocks");
            }
            Block[][][] blocks = new Block[nz][ny][nx];
            for (int p = 0; p < places(); p++) {
                char c = codes.charAt(p);
                if (c != '.' && !BLOCKS.containsKey(c)) {
                    throw new IllegalArgumentException("Unknown block " + c);
                }
                blocks[p / nx / ny][p / nx % ny][p % nx] = BLOCKS.get(c);
            }
            enclosed = Reactor.isEnclosed(blocks);
            rim = parts[4].equals("1") ? 1 : 0;
            reactor = new Reactor(blocks, m, rim == 1 ? Block.WATER : null);
        }

        int places() {
            return nx * ny * nz;
        }

        double[] idle() {
            return java.util.stream.IntStream.range(0, reactor.core().blocks())
                    .filter(b -> reactor.place(b) >= 0 && codes.charAt(reactor.place(b)) == 'R'
                            && reactor.block(b).kind() == Block.Kind.WATER)
                    .mapToDouble(reactor::place).toArray();
        }
    }

    private static final class Running {
        final Layout layout;
        final Reactor reactor;
        final OperatingCore core;
        final OperatingCore.Settings settings;
        final CoreLife life;
        final WaterTable water = WaterTable.pwr();
        final int fuelBlocks;
        final int tier;

        Running(String[] parts, int length) {
            layout = new Layout(parts, length);
            reactor = layout.reactor;
            core = reactor.core();
            life = reactor.life();
            fuelBlocks = reactor.fuelBlocks();
            tier = number(parts[6], 3);
            settings = new OperatingCore.Settings(range(parts[7], 0, 5) * 1e6 * fuelBlocks,
                    range(parts[9], 20, 340) + 273.15, range(parts[8], 0.1, 1000), range(parts[10], 0, 5000),
                    parts[11].equals("1"));
        }

        SteamLoop loop() {
            return tier == 1 ? SteamLoop.TIER_1 : tier == 2 ? SteamLoop.TIER_2 : SteamLoop.TIER_3;
        }
    }

    private static double range(String text, double min, double max) {
        if (text.equals("?")) {
            throw new IllegalArgumentException("Fill in every number.");
        }
        double value = Double.parseDouble(text);
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(String.format(Locale.ROOT, "Must be %.4g to %.4g: %s", min, max, text));
        }
        return value;
    }

    static String heat(String request) {
        String[] parts = request.trim().split("\\s+");
        Running run = new Running(parts, 13);
        long begin = System.nanoTime();
        OperatingCore.State s = parts[12].equals("1") ? run.life.settle(run.settings) : run.life.startClean(run.settings);
        double ms = (System.nanoTime() - begin) / 1e6;
        int places = run.layout.places();
        double[] power = new double[places];
        double[] waterC = new double[places];
        double[] steam = new double[places];
        double[] fuelC = new double[places];
        double average = run.settings.watts() / run.fuelBlocks;
        int outside = 0;
        int dry = 0;
        double[] column = new double[s.watts().length];
        boolean[] top = new boolean[column.length];
        java.util.Arrays.fill(top, true);
        for (int b = 0; b < column.length; b++) {
            int below = run.reactor.below(b);
            column[b] = s.watts()[b] + (below < 0 ? 0 : column[below]);
            if (!run.reactor.flows(b)) {
                top[b] = false;
            } else if (below >= 0) {
                top[below] = false;
            }
            outside += s.fuel()[b] != null && s.outOfRange()[b] ? 1 : 0;
            dry += s.water()[b].dry() ? 1 : 0;
            int p = run.reactor.place(b);
            if (p >= 0) {
                power[p] = average == 0 ? 0 : s.watts()[b] / average;
                waterC[p] = s.water()[b].temperature() - 273.15;
                steam[p] = 100 * s.water()[b].quality();
                fuelC[p] = s.fuel()[b] == null ? 0 : s.fuel()[b].centre() - 273.15;
            }
        }
        double steamFlow = 0;
        double hottestOutlet = 0;
        for (int b = 0; b < column.length; b++) {
            if (top[b]) {
                WaterTable.State leaving = run.water.at(
                        run.water.enthalpy(run.settings.inlet()) + column[b] / run.settings.flow());
                steamFlow += leaving.quality() * run.settings.flow();
                hottestOutlet = Math.max(hottestOutlet, leaving.temperature() - 273.15);
            }
        }
        double watts = run.settings.watts();
        StringBuilder out = new StringBuilder(String.format(Locale.ROOT, "{\"k\":%.6f,\"nodal\":%b,\"enclosed\":%b,\"ms\":%.1f,\"cells\":%d,"
                + "\"steamMade\":%.3f,\"waterMb\":%.1f,\"returned\":%.2f,\"su\":%.0f,\"tier\":%d,\"hotEnough\":%b,"
                + "\"boron\":%.1f,\"mw\":%.3f,\"coreSteam\":%.3f,\"outlet\":%.1f,\"outside\":%d,\"dry\":%d,\"rounds\":%d,",
                s.solution().k(), s.solution().isNodal(), run.layout.enclosed, ms, column.length * run.layout.m * run.layout.m * run.layout.m,
                SteamLoop.litresPerSecond(watts), run.loop().freshMillibucketsPerTick(watts), run.loop().returned(), run.loop().stressUnits(watts), run.tier,
                SteamLoop.hotEnough(run.settings.inlet()), s.boron(),
                run.settings.watts() / 1e6, steamFlow, hottestOutlet, outside, dry, s.steps()));
        list(out, "power", power, "%.4f");
        list(out.append(','), "water", waterC, "%.1f");
        list(out.append(','), "steam", steam, "%.2f");
        list(out.append(','), "fuel", fuelC, "%.0f");
        list(out.append(','), "idle", run.layout.idle(), "%.0f");
        return out.append('}').toString();
    }

    static String life(String request) {
        String[] parts = request.trim().split("\\s+");
        Running run = new Running(parts, 13);
        double days = range(parts[12], 1, 200);
        OperatingCore.Settings find = new OperatingCore.Settings(run.settings.watts(), run.settings.inlet(),
                run.settings.flow(), 500, true);
        StringBuilder out = new StringBuilder("[");
        for (int n = 0; n <= 30; n++) {
            OperatingCore.State s = n == 0 ? run.life.settle(find) : run.life.burnDays(find, days);
            double peak = java.util.Arrays.stream(s.watts()).max().orElse(0) / run.settings.watts() * run.fuelBlocks;
            int outside = 0;
            for (int b = 0; b < s.fuel().length; b++) {
                outside += s.fuel()[b] != null && s.outOfRange()[b] ? 1 : 0;
            }
            out.append(n == 0 ? "" : ",").append(String.format(Locale.ROOT, "[%.0f,%.2f,%.0f,%.5f,%.2f,%d]", n * days,
                    run.life.averageBurnup(), s.boron(), s.solution().k(), peak, outside));
            if (s.solution().k() < 0.9999 || run.settings.watts() == 0) {
                break;
            }
        }
        return out.append(']').toString();
    }

    static String stop(String request) {
        String[] parts = request.trim().split("\\s+");
        Running run = new Running(parts, 12);
        double boron = run.life.settle(run.settings).boron();
        OperatingCore.Settings off = new OperatingCore.Settings(0, run.settings.inlet(), run.settings.flow(), boron, false);
        StringBuilder out = new StringBuilder("[");
        for (int h = 0; h <= 72; h++) {
            OperatingCore.State s = h == 0 ? run.life.hold(off) : run.life.passHours(off, 1);
            if (h % 3 == 0) {
                out.append(h == 0 ? "" : ",").append(String.format(Locale.ROOT, "[%d,%.5f]", h, s.solution().k()));
            }
        }
        return out.append(']').toString();
    }

    static String run(String request) {
        String[] parts = request.trim().split("\\s+");
        Running run = new Running(parts, 14);
        double depth = range(parts[13], 0, 1);
        if (run.settings.watts() == 0) {
            throw new IllegalArgumentException("Start with some power.");
        }
        run.core.setRods(run.reactor.rods(depth));
        OperatingCore.State s = parts[12].equals("1") ? run.life.settle(run.settings) : run.life.startClean(run.settings);
        playing = new Playing(++runs, run, new LiveCore(run.core, run.settings, s, run.life.xenon(), run.reactor::rods,
                run.reactor.rodLength(), depth));
        return status(0);
    }

    static String step(String request) {
        String[] parts = request.trim().split("\\s+");
        if (parts.length != 8) {
            throw new IllegalArgumentException("Bad request");
        }
        if (playing == null || playing.id != Integer.parseInt(parts[0])) {
            throw new IllegalArgumentException("Another page has started a reactor. Press Start again.");
        }
        LiveCore live = playing.live;
        live.aimRods(range(parts[2], 0, 1));
        live.aimBoron(range(parts[3], 0, 5000));
        String controls = String.join(" ", List.of(parts).subList(4, 8));
        if (!controls.equals(playing.controls)) {
            playing.controls = controls;
            playing.steam.setPumps(range(parts[4], 0, 1.2));
            playing.steam.setTurbine(range(parts[5], 0, 1.2));
            playing.steam.setFeedPump(parts[6].equals("1"));
            playing.steam.setReturned(range(parts[7], 0, 1));
            live.lookClosely();
        }
        return status(live.advance(range(parts[1], 0, 600), STEP_BUDGET));
    }

    private static String status(double passed) {
        Running run = playing.run;
        LiveCore live = playing.live;
        int places = run.layout.places();
        double[] power = new double[places];
        double[] waterC = new double[places];
        double[] steam = new double[places];
        double[] fuelC = new double[places];
        double[] watts = live.watts();
        double[] centres = live.fuelCentres();
        WaterTable.State[] water = live.water();
        int dry = 0;
        boolean boiling = false;
        for (int b = 0; b < watts.length; b++) {
            dry += water[b].dry() ? 1 : 0;
            boiling |= water[b].quality() > 0;
            int p = run.reactor.place(b);
            if (p >= 0) {
                power[p] = watts[b] / live.power() * run.fuelBlocks;
                waterC[p] = water[b].temperature() - 273.15;
                steam[p] = 100 * water[b].quality();
                fuelC[p] = centres[b] == 0 ? 0 : centres[b] - 273.15;
            }
        }
        double heat = Math.max(0, live.heatToWater());
        SteamCircuit loop = playing.steam;
        StringBuilder out = new StringBuilder(String.format(Locale.ROOT, "{\"id\":%d,\"enclosed\":%b,\"passed\":%.4f,\"time\":%.2f,"
                + "\"k\":%.6f,\"mw\":%.6g,\"heat\":%.6g,\"boron\":%.1f,\"rods\":%.4f,\"outlet\":%.1f,\"inlet\":%.1f,\"steamMade\":%.4g,"
                + "\"waterMb\":%.1f,\"returned\":%.2f,\"su\":%.0f,\"tier\":%d,\"boiling\":%b,\"dry\":%d,\"outside\":%d,"
                + "\"pressure\":%.2f,\"relief\":%.4g,\"level\":%.4f,\"flow\":%.4f,\"melted\":%b,", playing.id, run.layout.enclosed, passed, live.time(), live.k(), live.power() / 1e6, heat / 1e6, live.boron(),
                live.rodDepth(), live.hottestOutlet() - 273.15, live.inlet() - 273.15,
                loop.turbineSteam(), loop.freshWater() * 1000 / 20, loop.returned(), loop.stressUnits(run.loop()), run.tier,
                boiling, dry, live.outOfRange(), loop.pressure(), loop.reliefSteam(), loop.level(), loop.flow(),
                live.melted()));
        list(out, "power", power, "%.4f");
        list(out.append(','), "water", waterC, "%.1f");
        list(out.append(','), "steam", steam, "%.2f");
        list(out.append(','), "fuel", fuelC, "%.0f");
        list(out.append(','), "idle", run.layout.idle(), "%.0f");
        return out.append('}').toString();
    }

    private static int number(String text, int max) {
        int value = Integer.parseInt(text);
        if (value < 1 || value > max) {
            throw new IllegalArgumentException("Must be 1 to " + max + ": " + value);
        }
        return value;
    }

    private static void send(HttpExchange exchange, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
