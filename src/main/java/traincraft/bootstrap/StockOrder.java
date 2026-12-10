package traincraft.bootstrap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The order the creative tab lists rolling stock in: each locomotive followed by the stock built to
 * run with it -- its tender, its B units, its coaches -- and what belongs to no locomotive after
 * all of them, by kind.
 *
 * <p>Nothing records which coach goes with which locomotive, so it is read off the registry names:
 * {@code passenger_class390_coach} and {@code passenger_class390_panto} go with
 * {@code loco_electric_class390_front} because, kind and end words aside, the names agree.
 */
public final class StockOrder {

    /** Kinds of stock in the order a set of them is listed, by registry-name prefix. */
    private static final String[] KINDS = {
        "loco_steam_", "loco_diesel_", "loco_electric_", "tender_", "passenger_", "freight_", "tank_", "work_",
    };

    /** Words that name a car's place in its set rather than the set. */
    private static final Set<String> END_WORDS = Set.of(
            "front", "rear", "mid", "middle", "tail", "engine", "motor", "loco", "coach", "panto", "passenger",
            "b", "a", "dts", "ts", "mbls", "tso", "dvt", "dbso");

    private StockOrder() {}

    /** The names, reordered: sets first, each led by its locomotive, then the rest by kind. */
    public static List<String> order(List<String> names) {
        List<String> locos = new ArrayList<>();
        List<String> others = new ArrayList<>();
        for (String name : names) {
            (name.startsWith("loco_") ? locos : others).add(name);
        }
        Comparator<String> byKind = Comparator.comparingInt(StockOrder::kind);
        locos.sort(byKind); // stable: registry order within a kind

        // Each locomotive leads a set unless it is the B unit or other end of one listed before it.
        Map<String, List<String>> sets = new LinkedHashMap<>();
        for (String loco : locos) {
            String leader = null;
            for (String candidate : sets.keySet()) {
                if (sameSet(core(loco), core(candidate))) {
                    leader = candidate;
                    break;
                }
            }
            if (leader == null) {
                sets.put(loco, new ArrayList<>());
            } else {
                sets.get(leader).add(loco);
            }
        }

        List<String> rest = new ArrayList<>();
        for (String car : others) {
            String best = null;
            int bestLength = -1;
            for (String leader : sets.keySet()) {
                int length = belongsTo(car, leader);
                for (String member : sets.get(leader)) {
                    if (member.startsWith("loco_")) {
                        length = Math.max(length, belongsTo(car, member));
                    }
                }
                if (length > bestLength) {
                    best = leader;
                    bestLength = length;
                }
            }
            if (best == null || bestLength < 0) {
                rest.add(car);
            } else {
                sets.get(best).add(car);
            }
        }

        List<String> ordered = new ArrayList<>(names.size());
        sets.forEach((leader, members) -> {
            ordered.add(leader);
            members.sort(byKind);
            ordered.addAll(members);
        });
        rest.sort(byKind);
        ordered.addAll(rest);
        return ordered;
    }

    private static int kind(String name) {
        for (int i = 0; i < KINDS.length; i++) {
            if (name.startsWith(KINDS[i])) return i;
        }
        return KINDS.length;
    }

    /** The name without its kind prefix. */
    static String core(String name) {
        for (String kind : KINDS) {
            if (name.startsWith(kind)) {
                name = name.substring(kind.length());
                break;
            }
        }
        if (name.startsWith("b_unit_")) {
            name = name.substring("b_unit_".length()); // tank_b_unit_emdf7 is the EMD F7's B unit
        }
        return name;
    }

    /** The core without the words that only say which end or car of a set it is. */
    static String family(String core) {
        String[] words = core.split("_");
        int end = words.length;
        while (end > 1 && END_WORDS.contains(words[end - 1])) end--;
        String family = String.join("_", java.util.Arrays.copyOf(words, end));
        for (String place : new String[] {"front", "rear"}) {
            if (family.endsWith(place) && family.length() > place.length()) {
                family = family.substring(0, family.length() - place.length());
            }
        }
        return family;
    }

    private static String flat(String s) {
        return s.replace("_", "");
    }

    /** Two locomotives of one set: the A and B units, or the two ends of a Garratt. */
    private static boolean sameSet(String a, String b) {
        String fa = unitless(flat(family(a)));
        String fb = unitless(flat(family(b)));
        return fa.equals(fb);
    }

    /** EMD E8A and E8B are one set: a unit letter after a number is not part of the name. */
    private static String unitless(String flat) {
        int n = flat.length();
        if (n > 2 && (flat.charAt(n - 1) == 'a' || flat.charAt(n - 1) == 'b') && Character.isDigit(flat.charAt(n - 2))) {
            return flat.substring(0, n - 1);
        }
        return flat;
    }

    /**
     * How well {@code car} matches {@code loco}: the length of the name they share, or -1 when the
     * car is not built for it. A car whose name starts with the locomotive's matches, provided the
     * name goes on with a new word ({@code gs4_observatory}) or a car's place in its set
     * ({@code class390coach}); so does a tender or coach named for a whole class of locomotive
     * ({@code tender_d51} for both D51s).
     */
    static int belongsTo(String car, String loco) {
        String carCore = core(car);
        String locoFamily = family(core(loco));
        String carFlat = flat(carCore);
        String locoFlat = flat(locoFamily);
        if (carFlat.equals(locoFlat)) return locoFlat.length();
        if (carFlat.startsWith(locoFlat)) {
            String remainder = carFlat.substring(locoFlat.length());
            if (carCore.startsWith(locoFamily + "_") || END_WORDS.contains(remainder)) {
                return locoFlat.length();
            }
        }
        if (locoFlat.startsWith(carFlat) && locoFamily.startsWith(carCore + "_")) {
            return carFlat.length();
        }
        return -1;
    }
}
