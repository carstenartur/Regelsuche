package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Offline checks for the reading editions and the files served with them. */
class MavenResearchNotesContractTest {
    private static final String PAGES = "https://carstenartur.github.io/Regelsuche/";
    private static final Pattern ATTRIBUTE = Pattern.compile("(?i)\\s(?:href|src)\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern ID = Pattern.compile("(?i)\\s(?:id|name)\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern INLINE_LINK = Pattern.compile("\\]\\(\\s*<?([^\\s)>]+)");
    private static final Pattern HEADING = Pattern.compile("(?m)^#{1,6} +(.+)$");
    private static final Pattern FENCE = Pattern.compile("(?ms)^ {0,3}(`{3,}|~{3,})[^\\n]*\\n.*?^ {0,3}\\1 *$");
    private static final Pattern HASH = Pattern.compile("([0-9a-f]{64}) [ *](.+)");
    private static final Pattern VERSION = Pattern.compile("Golomb_Keller_v(\\d+)_.*");
    private static final Pattern EXTERNAL = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*:.*");
    private final Map<Path, Set<String>> anchors = new HashMap<>();

    @Test
    void publicResearchFilesAreCompleteAndReachable() throws IOException, NoSuchAlgorithmException {
        Path docs = repositoryRoot().resolve("docs");
        Path notes = docs.resolve("forschungsnotizen");
        List<Path> files;
        try (var walk = Files.walk(notes)) {
            files = walk.filter(Files::isRegularFile).sorted().toList();
        }
        var entries = manifest(notes.resolve("SHA256SUMS"));
        var links = new HashMap<Path, Set<Path>>();
        var downloads = new HashSet<Path>();
        for (Path file : files) {
            String name = file.getFileName().toString();
            if (name.endsWith(".html") || name.endsWith(".md")) links.put(file, targets(file, docs));
            if (name.endsWith(".pdf") || name.endsWith(".zip")) downloads.add(file);
            if (name.equals("SHA256SUMS") && !file.getParent().equals(notes)) manifest(file);
        }
        requireAll(entries, downloads, "Missing from SHA256SUMS");
        var current = editions(notes.resolve("golomb-keller"), files, entries);
        for (Path catalog : List.of(notes.resolve("index.html"), notes.resolve("README.md"))) {
            assertTrue(links.containsKey(catalog), catalog.toString());
            requireAll(links.get(catalog), current, "Missing current release link in " + catalog);
            requireAll(reachable(catalog, links), downloads, "Unreachable from " + catalog);
        }
        String site = System.getProperty("regelsuche.stagedPages");
        if (site != null) verifyCopy(files, docs, Path.of(site));
    }

    private static void verifyCopy(List<Path> files, Path docs, Path site) throws IOException {
        for (Path file : files) {
            Path copy = site.resolve(docs.relativize(file));
            assertTrue(Files.isRegularFile(copy), "Missing Pages file " + copy);
            assertEquals(-1L, Files.mismatch(file, copy), "Stale Pages file " + copy);
        }
    }

    private static void requireAll(Set<Path> actual, Set<Path> required, String context) {
        var missing = new HashSet<>(required);
        missing.removeAll(actual);
        assertTrue(missing.isEmpty(), () -> context + " " + missing);
    }

    private static Set<Path> reachable(Path catalog, Map<Path, Set<Path>> links) {
        var seen = new HashSet<Path>();
        var pending = new ArrayDeque<Path>();
        pending.add(catalog);
        while (!pending.isEmpty()) {
            Path page = pending.remove();
            if (seen.add(page)) pending.addAll(links.getOrDefault(page, Set.of()));
        }
        return seen;
    }

    // v6 predates the per-edition manifest. Later editions must be complete
    // even if just one file for the next version has been added.
    private static Set<Path> editions(Path dir, List<Path> files, Set<Path> entries)
            throws IOException, NoSuchAlgorithmException {
        var versions = new java.util.TreeSet<>(Set.of(7));
        for (Path path : files) {
            var match = VERSION.matcher(path.getFileName().toString());
            if (path.getParent().equals(dir) && match.matches()) versions.add(Integer.valueOf(match.group(1)));
        }
        Set<Path> current = Set.of();
        for (int version : versions.tailSet(7)) {
            String prefix = "Golomb_Keller_v" + version + "_";
            Path pdf = dir.resolve(prefix + "Review_Draft.pdf");
            Path zip = dir.resolve(prefix + "Source_Verification.zip");
            Path sums = dir.resolve(prefix + "SHA256SUMS.txt");
            current = Set.of(pdf, zip, sums);
            requireAll(entries, current, "Incomplete edition v" + version);
            assertEquals(Set.of(pdf, zip), manifest(sums), sums.toString());
        }
        return current;
    }

    private static Set<Path> manifest(Path path) throws IOException, NoSuchAlgorithmException {
        var digest = MessageDigest.getInstance("SHA-256");
        var entries = new HashSet<Path>();
        for (String line : Files.readAllLines(path)) {
            var match = HASH.matcher(line);
            assertTrue(match.matches(), () -> "Invalid entry in " + path + " " + line);
            Path file = path.getParent().resolve(match.group(2)).normalize();
            assertTrue(file.startsWith(path.getParent()) && Files.isRegularFile(file), file.toString());
            assertTrue(entries.add(file), "Duplicate checksum for " + file);
            assertEquals(match.group(1), HexFormat.of().formatHex(digest.digest(Files.readAllBytes(file))),
                    file.toString());
        }
        return entries;
    }

    private Set<Path> targets(Path page, Path docs) throws IOException {
        boolean markdown = page.toString().endsWith(".md");
        String text = Files.readString(page).replaceAll("(?s)<!--.*?-->", "");
        var matcher = markdown ? INLINE_LINK.matcher(FENCE.matcher(text).replaceAll("")) : ATTRIBUTE.matcher(text);
        var links = new HashSet<Path>();
        while (matcher.find()) {
            String url = matcher.group(1);
            if (url.startsWith(PAGES)) url = "/Regelsuche/" + url.substring(PAGES.length());
            if (EXTERNAL.matcher(url).matches() || url.startsWith("//")) continue;
            String[] parts = url.split("#", 2);
            String relative = parts[0].split("\\?", 2)[0];
            Path target = resolve(page, docs, relative);
            assertTrue(Files.exists(target), () -> page + " links to missing " + target);
            if (parts.length == 2 && !parts[1].isEmpty()) checkAnchor(page, target, parts[1]);
            links.add(target);
        }
        return links;
    }

    private static Path resolve(Path page, Path docs, String relative) {
        if (relative.isEmpty()) return page;
        Path target = (relative.startsWith("/Regelsuche/")
                ? docs.resolve(relative.substring("/Regelsuche/".length()))
                : page.getParent().resolve(relative)).normalize();
        assertTrue(target.startsWith(docs.getParent()), "Link outside checkout " + target);
        return Files.isDirectory(target) && target.startsWith(docs) ? target.resolve("index.html") : target;
    }

    private void checkAnchor(Path page, Path target, String anchor) throws IOException {
        if (!target.toString().endsWith(".html") && !target.toString().endsWith(".md")) return;
        if (!anchors.containsKey(target)) {
            String text = Files.readString(target).replaceAll("(?s)<!--.*?-->", "");
            var ids = new HashSet<String>();
            ID.matcher(text).results().forEach(m -> ids.add(m.group(1)));
            HEADING.matcher(text).results().forEach(m -> ids.add(m.group(1).toLowerCase(Locale.ROOT)
                    .replaceAll("[^\\p{L}\\p{N}_ -]", "").replace(' ', '-')));
            anchors.put(target, ids);
        }
        assertTrue(anchors.get(target).contains(anchor), () -> page + " links to missing " + target + "#" + anchor);
    }

    @Test
    void anUnlinkedCycleCannotHideAnOrphanedDownload() {
        Path home = Path.of("index.html"), note = Path.of("note.html"), pdf = Path.of("draft.pdf");
        var links = Map.of(home, Set.of(home), note, Set.of(note, pdf));
        assertFalse(reachable(home, links).contains(pdf));
        assertTrue(reachable(note, links).contains(pdf));
    }

    @Test
    void staleOrMissingPagesCopyIsRejected(@TempDir Path temp) throws IOException {
        Path source = Files.writeString(temp.resolve("file"), "published");
        Path site = Files.createDirectory(temp.resolve("site"));
        assertThrows(AssertionError.class, () -> verifyCopy(List.of(source), temp, site));
        Files.writeString(site.resolve("file"), "older");
        assertThrows(AssertionError.class, () -> verifyCopy(List.of(source), temp, site));
    }
}
