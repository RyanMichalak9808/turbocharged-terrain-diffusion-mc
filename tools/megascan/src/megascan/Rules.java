package megascan;

import megascan.Shape.Kind;

import java.util.List;

/**
 * What the land must look like for each megastructure. Change the numbers here to try other rules; the maps in the scan
 * folder are kept, so a new check of the same areas takes seconds.
 *
 * <p>Every test is written as {@code pick(natural, shaped)}: the first number is for land that fits as it is, the second for
 * land that the builder may still level, raise or carve. Distances and heights are blocks.</p>
 */
final class Rules {
    /** Sets one bit per wish the place fulfils. {@code dir} is the direction the structure faces, 0 to 7. */
    interface Test {
        int at(Shape s, int i, int dir, boolean shaped);
    }

    record Rule(String name, String place, boolean faces, List<String> wishes, Test test) {
        int all() {
            return (1 << wishes.size()) - 1;
        }
    }

    private static int bits(boolean... ok) {
        int b = 0;
        for (int k = 0; k < ok.length; k++) if (ok[k]) b |= 1 << k;
        return b;
    }

    static final List<Rule> ALL = List.of(
            new Rule("Ironspire", "flat land near mountains", false,
                    List.of("dry land", "350 blocks of level ground", "mountains within 1,000 blocks"),
                    (s, i, d, shaped) -> bits(
                            s.share(Kind.SEA, i, 176) <= (shaped ? 0.03f : 0f),
                            s.range(i, 176) <= (shaped ? 40 : 16),
                            s.max(i, 1000) - s.height(i) >= (shaped ? 110 : 150))),
            new Rule("Atlantis", "floor of a deep, warm ocean", false,
                    List.of("deep water", "warm water", "level sea floor", "far from shore"),
                    (s, i, d, shaped) -> bits(
                            s.max(i, 160) <= (shaped ? -25 : -35),
                            s.share(Kind.WARM_SEA, i, 160) >= (shaped ? 0.6f : 0.9f),
                            s.range(i, 160) <= (shaped ? 30 : 12),
                            s.max(i, shaped ? 250 : 500) < 0)),
            new Rule("Minas Tirith", "foot of a big mountain, facing wide plains", true,
                    List.of("big mountain behind it", "wide plains in front", "ground gentle enough for the city", "dry land"),
                    (s, i, d, shaped) -> bits(
                            s.max(s.away(i, d + 4, 280), 160) - s.height(i) >= (shaped ? 120 : 150),
                            plains(s, i, d, shaped),
                            s.range(i, 64) <= (shaped ? 90 : 50),
                            s.min(i, 128) >= 0)),
            new Rule("Minas Morgul", "narrow valley between steep mountains", true,
                    List.of("steep mountains on both sides", "level valley floor", "valley runs on both ways", "dry land"),
                    (s, i, d, shaped) -> bits(
                            Math.min(s.max(s.away(i, d + 2, 128), 40), s.max(s.away(i, d - 2, 128), 40)) - s.height(i) >= (shaped ? 50 : 80),
                            s.range(i, 32) <= (shaped ? 40 : 16),
                            Math.abs(s.height(s.away(i, d, 200)) - s.height(i)) <= (shaped ? 50 : 30)
                                    && Math.abs(s.height(s.away(i, d + 4, 200)) - s.height(i)) <= (shaped ? 50 : 30),
                            s.min(i, 64) >= 0)),
            new Rule("Rivendell", "forested gorge with cliffs", true,
                    List.of("cliffs on both sides", "forest without snow", "room on the gorge floor", "dry land"),
                    (s, i, d, shaped) -> bits(
                            Math.min(s.max(s.away(i, d + 2, 88), 24), s.max(s.away(i, d - 2, 88), 24)) - s.height(i) >= (shaped ? 28 : 50),
                            s.share(Kind.FOREST, i, 128) >= (shaped ? 0.3f : 0.6f),
                            s.range(i, 24) <= (shaped ? 36 : 14),
                            s.min(i, 64) >= 0)),
            new Rule("White Witch's castle", "frozen lake or snowy plain ringed by icy peaks", false,
                    List.of("snow or ice", "200 blocks of level ground", "peaks around it"),
                    (s, i, d, shaped) -> bits(
                            s.share(Kind.SNOWY, i, 104) >= (shaped ? 0.7f : 0.95f),
                            s.range(i, 104) <= (shaped ? 30 : 12),
                            peaks(s, i, shaped ? 40 : 60) >= (shaped ? 3 : 5))),
            new Rule("Cair Paravel", "cliff on the coast, above a beach", true,
                    List.of("cliff above the sea", "level ground on top", "beach nearby", "not frozen"),
                    (s, i, d, shaped) -> bits(
                            s.share(Kind.OPEN_SEA, s.away(i, d, shaped ? 144 : 104), 32) >= 0.5f && s.min(i, 40) >= (shaped ? 10 : 25),
                            s.range(i, 40) <= (shaped ? 40 : 16),
                            s.share(Kind.BEACH, i, shaped ? 400 : 250) > 0,
                            s.share(Kind.SNOWY, i, 64) <= 0.1f)),
            new Rule("Caspian's castle", "rocky hill above a valley, in forest or plains", false,
                    List.of("hill that stands out", "level ground on top", "low valley beside it", "forest or plains"),
                    (s, i, d, shaped) -> bits(
                            s.height(i) - s.average(i, 200) >= (shaped ? 9 : 18),
                            s.range(i, 40) <= (shaped ? 32 : 16),
                            s.height(i) - s.min(i, 200) >= (shaped ? 15 : 30) && s.share(Kind.SEA, i, 200) <= 0.2f,
                            s.share(Kind.GREEN, i, 200) >= (shaped ? 0.4f : 0.7f))),
            new Rule("Stone Table", "low hilltop in the woods", false,
                    List.of("low hilltop", "level spot on top", "woods around it"),
                    (s, i, d, shaped) -> bits(
                            s.height(i) - s.average(i, 100) >= (shaped ? 1.5f : 4f) && s.height(i) - s.min(i, 100) <= 40,
                            s.range(i, 16) <= (shaped ? 10 : 4),
                            s.share(Kind.FOREST, i, 100) >= (shaped ? 0.3f : 0.6f) && s.min(i, 100) >= 0)),
            new Rule("Dwarven kingdom", "gate in a tall mountain cliff", true,
                    List.of("cliff for the gate", "tall mountain behind it", "level ground before the gate", "dry land"),
                    (s, i, d, shaped) -> bits(
                            s.height(s.away(i, d + 4, 72)) - s.height(i) >= (shaped ? 35 : 60),
                            s.max(s.away(i, d + 4, 300), 160) - s.height(i) >= (shaped ? 110 : 150),
                            s.range(s.away(i, d, 24), 24) <= (shaped ? 30 : 12),
                            s.min(i, 64) >= 0)));

    private static boolean plains(Shape s, int i, int d, boolean shaped) {
        int a = s.away(i, d, 300), b = s.away(i, d, 520);
        int most = shaped ? 55 : 28;
        return s.min(a, 128) >= 0 && s.min(b, 128) >= 0 && s.range(a, 128) <= most && s.range(b, 128) <= most
                && s.height(a) <= s.height(i) + 5;
    }

    private static int peaks(Shape s, int i, int rise) {
        int count = 0;
        for (int d = 0; d < Shape.DIRECTIONS; d++) if (s.max(s.away(i, d, 420), 160) - s.height(i) >= rise) count++;
        return count;
    }

    private Rules() {
    }
}
