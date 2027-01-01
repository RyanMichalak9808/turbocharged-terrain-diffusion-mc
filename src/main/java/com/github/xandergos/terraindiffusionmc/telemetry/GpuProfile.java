package com.github.xandergos.terraindiffusionmc.telemetry;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Finds out at startup, in the CUDA build, which NVIDIA card the game runs on and which set of libraries
 * and models fits it. Asks {@code nvidia-smi} in a separate process, like {@link GpuMonitor}, so nothing
 * native is loaded before the choice is made.
 *
 * <p>Detection only for now: every card still runs {@link Kind#STANDARD}. Any doubt (no answer, unknown
 * card, old driver, several cards of which one is older) gives STANDARD, the setup that works on all.</p>
 */
public final class GpuProfile {
    public enum Kind {
        /** ONNX Runtime 1.18.0 with cuDNN 8 and the FP32 models: GTX cards and everything uncertain. */
        STANDARD,
        /** Newer CUDA 13 libraries and the mixed FP16 models: RTX 20 and later, Tesla T4 and later. */
        RTX
    }

    /** What was chosen and why, in words for the log. */
    public record Result(Kind kind, String reason) {
    }

    private static final Logger LOG = LoggerFactory.getLogger("TTD-GpuProfile");
    /** First driver branch that runs CUDA 13. */
    static final int MIN_DRIVER = 580;
    private static final long TIMEOUT_SECONDS = 10;

    private static CompletableFuture<Result> detection;

    private GpuProfile() {
    }

    /** Starts the detection in the background and logs the outcome. Does nothing in the other builds. */
    public static void start() {
        if (!"cuda".equals(TerrainDiffusionConfig.buildVariant())
                || "cpu".equals(TerrainDiffusionConfig.inferenceDevice())) return;
        get();
    }

    /** The profile of this computer. The first call starts the detection; it never fails. */
    public static synchronized CompletableFuture<Result> get() {
        if (detection == null) {
            detection = new CompletableFuture<>();
            CompletableFuture<Result> target = detection;
            Thread t = new Thread(() -> {
                Result r;
                try {
                    r = choose(query());
                } catch (Throwable e) {
                    r = new Result(Kind.STANDARD, "detection failed: " + e);
                }
                LOG.info("Graphics card profile: {} ({}). Detection only, the standard libraries stay in use.", r.kind(), r.reason());
                target.complete(r);
            }, "TTD-gpu-profile");
            t.setDaemon(true);
            t.start();
        }
        return detection;
    }

    /** One line per card: "name, compute capability, driver version, MiB". Empty if nvidia-smi gives no answer. */
    static List<String> query() throws InterruptedException {
        for (String exe : GpuMonitor.LOCATIONS) {
            if (exe.contains("\\") && !new File(exe).isFile()) continue;
            Process p = null;
            try {
                p = new ProcessBuilder(exe, "--query-gpu=name,compute_cap,driver_version,memory.total",
                        "--format=csv,noheader,nounits").redirectErrorStream(true).start();
                // The few lines fit in the pipe, so wait first: a hanging driver must not block the read.
                if (!p.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS) || p.exitValue() != 0) continue;
                List<String> lines = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                        .lines().filter(l -> !l.isBlank()).toList();
                if (!lines.isEmpty()) return lines;
            } catch (java.io.IOException notHere) {
                // try the next location
            } finally {
                if (p != null) p.destroyForcibly();
            }
        }
        return List.of();
    }

    /** RTX only if every card qualifies: CUDA and nvidia-smi may number the cards differently. */
    static Result choose(List<String> cards) {
        if (cards.isEmpty()) return new Result(Kind.STANDARD, "nvidia-smi gave no answer");
        List<String> names = new ArrayList<>();
        for (String line : cards) {
            String[] f = line.split(",");
            if (f.length < 4) return new Result(Kind.STANDARD, "unexpected answer: " + line.trim());
            String name = f[0].trim();
            String about = name + ", compute " + f[1].trim() + ", driver " + f[2].trim() + ", " + f[3].trim() + " MiB";
            double compute;
            int driver;
            try {
                compute = Double.parseDouble(f[1].trim());
                driver = Integer.parseInt(f[2].trim().split("\\.")[0]);
            } catch (NumberFormatException e) {
                return new Result(Kind.STANDARD, "unexpected answer: " + line.trim());
            }
            if (!fastHalfPrecision(name, compute)) return new Result(Kind.STANDARD, about);
            if (driver < MIN_DRIVER) {
                return new Result(Kind.STANDARD, about + ", needs driver " + MIN_DRIVER + " or newer for the RTX profile");
            }
            names.add(about);
        }
        return new Result(Kind.RTX, String.join("; ", names));
    }

    /**
     * Compute 7.5 is Turing. It covers the RTX 20 cards and the T4, but also the GTX 16 and small laptop
     * cards, which are known for wrong results in FP16. Everything from 8.0 (RTX 30) on qualifies.
     */
    private static boolean fastHalfPrecision(String name, double compute) {
        if (compute >= 8.0) return true;
        String n = name.toUpperCase(Locale.ROOT);
        return compute >= 7.5 && (n.contains("RTX") || n.matches("(TESLA |NVIDIA )*T4( .*|G.*)?"));
    }
}
