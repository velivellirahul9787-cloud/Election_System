package com.example.election;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ElectionSystem {

    // Region lines: Region/ABCD...
    private static final Pattern REGION_LINE = Pattern.compile("^([^/]+)/([A-Y]+)$");
    // Vote lines: "voterId PREFS" (prefs are contiguous letters A–Y, length 1..3)
    private static final Pattern VOTE_LINE = Pattern.compile("^(\\S+)\\s+([A-Y]+)$");

    // ---------- Data ----------
    static class Ballot {
        final String region, voterId;
        final List<String> prefs;
        Ballot(String region, String voterId, List<String> prefs) {
            this.region = region; this.voterId = voterId; this.prefs = prefs;
        }
    }
    static class Parsed {
        final LinkedHashMap<String, Set<String>> regions;  // keep input order
        final List<Ballot> ballots;
        Parsed(LinkedHashMap<String, Set<String>> regions, List<Ballot> ballots) {
            this.regions = regions; this.ballots = ballots;
        }
    }

    // ---------- Parse ----------
    static Parsed parse(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        int i = 0, n = lines.size();

        LinkedHashMap<String, Set<String>> regions = new LinkedHashMap<>();
        List<Ballot> ballots = new ArrayList<>();

        // Region / contestants header
        while (i < n) {
            String s = lines.get(i).trim();
            if (s.equals("//") || s.equals("&&")) break;
            if (!s.isEmpty()) {
                Matcher m = REGION_LINE.matcher(s);
                if (!m.matches()) throw new IllegalArgumentException("Invalid region line at " + (i+1) + ": " + s);
                String region = m.group(1).trim();
                String contestants = m.group(2).trim();
                if (regions.containsKey(region)) throw new IllegalArgumentException("Duplicate region: " + region);
                Set<String> set = new HashSet<>();
                for (char c : contestants.toCharArray()) set.add(String.valueOf(c));
                regions.put(region, set);
            }
            i++;
        }

        // Vote blocks
        while (i < n) {
            String token = lines.get(i).trim();
            if (token.equals("&&")) break;
            if (!token.equals("//")) { i++; continue; } // skip blanks if any
            i++; // after //
            if (i >= n) throw new IllegalArgumentException("Unexpected EOF after //");
            String regionName = lines.get(i).trim();
            if (!regions.containsKey(regionName))
                throw new IllegalArgumentException("Unknown region in voting block at line " + (i+1) + ": " + regionName);
            i++;
            while (i < n) {
                String s = lines.get(i).trim();
                if (s.equals("//") || s.equals("&&")) break;
                if (!s.isEmpty()) {
                    Matcher m = VOTE_LINE.matcher(s);
                    if (!m.matches()) throw new IllegalArgumentException("Invalid vote line at " + (i+1) + ": " + s);
                    String voter = m.group(1);
                    String prefsStr = m.group(2);
                    List<String> prefs = new ArrayList<>();
                    for (char c : prefsStr.toCharArray()) prefs.add(String.valueOf(c));
                    ballots.add(new Ballot(regionName, voter, prefs));
                }
                i++;
            }
        }
        return new Parsed(regions, ballots);
    }

    // ---------- Validate ----------
    static class Validation {
        final List<Ballot> valid;
        final Map<String, Integer> invalidByRegion;
        Validation(List<Ballot> valid, Map<String, Integer> invalidByRegion) {
            this.valid = valid; this.invalidByRegion = invalidByRegion;
        }
    }

    static Validation validate(Parsed parsed) {
        Map<String, Integer> invalid = new LinkedHashMap<>();
        for (String r : parsed.regions.keySet()) invalid.put(r, 0);

        // voterId -> regions they voted in
        Map<String, Set<String>> voterRegions = new HashMap<>();
        for (Ballot b : parsed.ballots)
            voterRegions.computeIfAbsent(b.voterId, k -> new HashSet<>()).add(b.region);

        List<Ballot> ok = new ArrayList<>();
        for (Ballot b : parsed.ballots) {
            boolean bad = false;

            // Rule 1: same voter across regions
            if (voterRegions.getOrDefault(b.voterId, Set.of()).size() > 1) bad = true;

            // Rule 2: number of prefs must be 1..3
            if (b.prefs.size() < 1 || b.prefs.size() > 3) bad = true;

            // Rule 3: every pref must be contesting in this region
            Set<String> allowed = parsed.regions.get(b.region);
            for (String p : b.prefs) if (!allowed.contains(p)) { bad = true; break; }

            if (bad) invalid.put(b.region, invalid.get(b.region) + 1);
            else ok.add(b);
        }
        return new Validation(ok, invalid);
    }

    // ---------- Score ----------
    static class Scores {
        final Map<String,Integer> overall = new HashMap<>();
        final Map<String,Map<String,Integer>> byRegion = new LinkedHashMap<>();
    }

    static Scores score(List<Ballot> ballots) {
        Scores s = new Scores();
        int[] w = {3,2,1};
        for (Ballot b : ballots) {
            Map<String,Integer> reg = s.byRegion.computeIfAbsent(b.region, k -> new HashMap<>());
            for (int i=0; i<b.prefs.size() && i<3; i++) {
                String c = b.prefs.get(i);
                int pts = w[i];
                s.overall.put(c, s.overall.getOrDefault(c,0)+pts);
                reg.put(c, reg.getOrDefault(c,0)+pts);
            }
        }
        return s;
    }

    // ---------- Winners ----------
    static Map.Entry<String,Integer> chiefOfficer(Map<String,Integer> overall) {
        if (overall.isEmpty()) return Map.entry("None", 0);
        int max = overall.values().stream().max(Integer::compareTo).orElse(0);
        List<String> cands = new ArrayList<>();
        for (var e : overall.entrySet()) if (e.getValue()==max) cands.add(e.getKey());
        Collections.sort(cands); // lexicographic tie-break
        return Map.entry(cands.get(0), max);
    }

    static Map<String, Map.Entry<String,Integer>> regionalHeads(
            LinkedHashMap<String, Set<String>> regions,
            Map<String,Map<String,Integer>> byRegion,
            String chief
    ) {
        Map<String, Map.Entry<String,Integer>> out = new LinkedHashMap<>();
        for (String region : regions.keySet()) {
            Map<String,Integer> pts = byRegion.getOrDefault(region, Map.of());
            // exclude chief
            int best = Integer.MIN_VALUE;
            List<String> winners = new ArrayList<>();
            for (String c : regions.get(region)) {
                if (c.equals(chief)) continue;
                int p = pts.getOrDefault(c, 0);
                if (p > best) { best = p; winners.clear(); winners.add(c); }
                else if (p == best) winners.add(c);
            }
            if (winners.isEmpty()) out.put(region, Map.entry("None", 0));
            else { Collections.sort(winners); out.put(region, Map.entry(winners.get(0), Math.max(best,0))); }
        }
        return out;
    }

    // ---------- Print (format like your screenshots) ----------
    static void printReport(
            LinkedHashMap<String, Set<String>> regions,
            Map.Entry<String,Integer> chief,
            Map<String,Integer> invalidByRegion,
            Map<String, Map.Entry<String,Integer>> heads
    ) {
        System.out.println("Chief Officer: " + chief.getKey() + " — " + chief.getValue() + " points\n");
        for (String region : regions.keySet()) {
            int invalid = invalidByRegion.getOrDefault(region, 0);
            var head = heads.getOrDefault(region, Map.entry("None", 0));
            System.out.println("Region: " + region);
            System.out.println("Invalid Votes: " + invalid);
            System.out.println("Regional Head: " + head.getKey() + " — " + head.getValue() + " points\n");
        }
        System.out.println("Election Results Processed Successfully");
    }

    // ---------- Main ----------
    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Usage:");
            System.out.println("  java -jar target/election-system-java-1.0.0.jar <path/to/voting.dat>");
            System.out.println("or (if running from classes):");
            System.out.println("  java com.example.election.ElectionSystem <path/to/voting.dat>");
            return;
        }
        try {
            Path path = Paths.get(args[0]);
            Parsed parsed = parse(path);
            Validation v = validate(parsed);
            Scores s = score(v.valid);
            var chief = chiefOfficer(s.overall);
            var heads = regionalHeads(parsed.regions, s.byRegion, chief.getKey());
            printReport(parsed.regions, chief, v.invalidByRegion, heads);
        } catch (Exception e) {
            System.err.println("ERROR: " + e.getMessage());
            System.exit(1);
        }
    }
}