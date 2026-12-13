package de.regelsuche.build;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.TreeFilter;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Checks Apache's completed prepare result; it never creates versions, commits or tags. */
final class ReleasePreparation {
    private static final ObjectMapper JSON = ReleaseCiQualification.JSON;

    static ObjectNode record(Path root, String sourceRevision, String version, String next,
            Path qualification, Path descriptor) throws Exception {
        require(version.matches("[0-9]+\\.[0-9]+\\.[0-9]+") && next.matches("[0-9]+\\.[0-9]+\\.[0-9]+-SNAPSHOT"), "invalid release versions");
        var receipt = JSON.readTree(qualification.toFile());
        try (var git = Git.open(root.toFile()); var walk = new RevWalk(git.getRepository())) {
            var repository = git.getRepository();
            require(git.status().call().isClean(), "prepared source must be clean");
            var source = walk.parseCommit(repository.resolve(sourceRevision));
            var development = walk.parseCommit(repository.resolve(Constants.HEAD));
            var tag = repository.exactRef("refs/tags/v" + version);
            require(tag != null, "Maven prepare did not create its local tag");
            var release = walk.parseCommit(repository.resolve("refs/tags/v" + version + "^{commit}"));
            verifyChain(root, repository, source, release, development, version, next);
            require("authenticated-main-ci".equals(receipt.path("mode").asText())
                && source.name().equals(receipt.path("sourceRevision").asText())
                && source.getTree().name().equals(receipt.path("sourceTree").asText())
                && receipt.path("runId").asLong() > 0, "qualification belongs to another source");
            descriptor(descriptor, version, next);
            return JSON.createObjectNode().put("schema", "regelsuche.release-preparation/v1")
                .put("sourceRevision", source.name()).put("sourceTree", source.getTree().name())
                .put("releaseRevision", release.name()).put("developmentRevision", development.name())
                .put("tag", "v" + version).put("tagObject", tag.getObjectId().name())
                .put("version", version).put("nextVersion", next)
                .put("qualificationSha256", hash(Files.readAllBytes(qualification)))
                .put("descriptorSha256", hash(Files.readAllBytes(descriptor)));
        }
    }

    static void verifyForPerform(Path root, Path preparation, String requestedVersion) throws Exception {
        var manifest = JSON.readTree(preparation.resolve("preparation.json").toFile());
        require("regelsuche.release-preparation/v1".equals(manifest.path("schema").asText()), "unknown preparation schema");
        String version = manifest.path("version").asText();
        String next = manifest.path("nextVersion").asText();
        require(requestedVersion.equals(version) && ("v" + version).equals(manifest.path("tag").asText()), "wrong prepared release");
        require(hash(Files.readAllBytes(preparation.resolve("qualification.json"))).equals(manifest.path("qualificationSha256").asText()), "qualification bytes changed");
        require(hash(Files.readAllBytes(preparation.resolve("release.properties"))).equals(manifest.path("descriptorSha256").asText()), "Maven prepare state changed");
        descriptor(preparation.resolve("release.properties"), version, next);
        try (var git = Git.open(root.toFile()); var walk = new RevWalk(git.getRepository())) {
            var repository = git.getRepository();
            var source = walk.parseCommit(repository.resolve(manifest.path("sourceRevision").asText()));
            var release = walk.parseCommit(repository.resolve(manifest.path("releaseRevision").asText()));
            var development = walk.parseCommit(repository.resolve(manifest.path("developmentRevision").asText()));
            var main = walk.parseCommit(repository.resolve("refs/remotes/origin/main"));
            require(walk.isMergedInto(development, main), "Merge the preparation PR without squashing or rebasing before publication");
            require(!ReleaseMetadata.version(root).equals(version + "-SNAPSHOT"), "main still has the previous development version");
            require(source.getTree().name().equals(manifest.path("sourceTree").asText()), "prepared source tree changed");
            require(repository.exactRef("refs/tags/v" + version).getObjectId().name().equals(manifest.path("tagObject").asText()), "prepared tag changed");
            require(repository.resolve("refs/tags/v" + version + "^{commit}").equals(release), "tag is not the prepared release commit");
            verifyChain(root, repository, source, release, development, version, next);
            var receipt = JSON.readTree(preparation.resolve("qualification.json").toFile());
            require("authenticated-main-ci".equals(receipt.path("mode").asText())
                && source.name().equals(receipt.path("sourceRevision").asText())
                && source.getTree().name().equals(receipt.path("sourceTree").asText()), "qualification source changed");
        }
    }

    static void verifyChain(Path root, Repository repository, RevCommit source, RevCommit release,
            RevCommit development, String version, String next) throws Exception {
        require(release.getParentCount() == 1 && release.getParent(0).equals(source), "release is not a direct child of qualified source");
        require(development.getParentCount() == 1 && development.getParent(0).equals(release), "next SNAPSHOT must directly follow release before publication");
        // Main may already contain later feature work. Derive the released reactor from S itself.
        Set<String> poms = new TreeSet<>();
        Path projection = Files.createTempDirectory("regelsuche-release-source-");
        try {
            try (var tree = new TreeWalk(repository)) {
                tree.addTree(source.getTree()); tree.setRecursive(true);
                while (tree.next()) {
                    String path = tree.getPathString();
                    if (path.equals("pom.xml") || path.endsWith("/pom.xml")) {
                        require(FileMode.REGULAR_FILE.equals(tree.getFileMode(0)), "POM must not be a symlink");
                        Path file = projection.resolve(path);
                        Files.createDirectories(file.getParent());
                        Files.write(file, repository.open(tree.getObjectId(0), Constants.OBJ_BLOB).getBytes());
                    }
                }
            }
            ReleaseMetadata.verifyPoms(projection, version + "-SNAPSHOT")
                .forEach(p -> poms.add(projection.relativize(p).toString()));
        } finally { remove(projection); }
        verifyTransition(repository, source, release, poms, version + "-SNAPSHOT", version);
        verifyTransition(repository, release, development, poms, version, next);
    }

    private static void verifyTransition(Repository repository, RevCommit before, RevCommit after,
            Set<String> poms, String oldVersion, String version) throws Exception {
        var owned = new TreeSet<>(poms);
        owned.addAll(ReleaseCommitFiles.METADATA);
        try (var tree = new TreeWalk(repository)) {
            tree.addTree(before.getTree()); tree.addTree(after.getTree());
            tree.setRecursive(true); tree.setFilter(TreeFilter.ANY_DIFF);
            while (tree.next()) {
                require(owned.contains(tree.getPathString()), "release preparation changed functional source: " + tree.getPathString());
                require(tree.getFileMode(0).equals(FileMode.REGULAR_FILE) && tree.getFileMode(1).equals(FileMode.REGULAR_FILE), "release cannot add, remove or alias source files");
            }
        }
        Path expected = Files.createTempDirectory("regelsuche-release-projection-");
        Path actual = Files.createTempDirectory("regelsuche-release-projection-");
        try {
            for (String relative : owned) {
                Path target = actual.resolve(relative);
                Files.createDirectories(target.getParent());
                Files.write(target, blob(repository, after, relative));
                Path planned = expected.resolve(relative);
                Files.createDirectories(planned.getParent());
                Files.write(planned, blob(repository, poms.contains(relative) ? after : before, relative));
            }
            for (String relative : poms) {
                Path original = expected.resolve(relative + ".original");
                Files.write(original, blob(repository, before, relative));
                require(canonical(ReleasePom.parse(original).getDocumentElement(), oldVersion, version)
                    .equals(canonical(ReleasePom.parse(actual.resolve(relative)).getDocumentElement(), version, version)),
                    "POM change exceeds version and SCM tag transformation: " + relative);
            }
            require(version.equals(ReleaseMetadata.version(actual)), "prepared POM version differs");
            LocalDate date = null;
            if (!version.endsWith("-SNAPSHOT")) {
                var match = java.util.regex.Pattern.compile("(?m)^date-released: \\\"([^\\\"]+)\\\"$").matcher(Files.readString(actual.resolve("CITATION.cff")));
                require(match.find(), "prepared release has no date");
                date = LocalDate.parse(match.group(1));
            }
            ReleaseMetadataTransition.write(expected, version, date);
            ReleaseMetadata.verify(actual, version);
            for (String relative : ReleaseCommitFiles.METADATA)
                require(java.util.Arrays.equals(Files.readAllBytes(expected.resolve(relative)), Files.readAllBytes(actual.resolve(relative))),
                    "unexpected metadata edit: " + relative);
        } finally { remove(expected); remove(actual); }
    }

    private static String canonical(Element element, String before, String after) {
        if ("tag".equals(element.getLocalName()) && element.getParentNode() instanceof Element parent && "scm".equals(parent.getLocalName())) return "";
        var text = new StringBuilder("<" + element.getNamespaceURI() + ":" + element.getLocalName());
        var attributes = new TreeSet<String>();
        for (int i = 0; i < element.getAttributes().getLength(); i++) {
            var attribute = element.getAttributes().item(i);
            // Apache normalizes the standard Maven schema declaration when it was omitted.
            boolean standardSchema = "http://www.w3.org/2001/XMLSchema-instance".equals(attribute.getNamespaceURI())
                && "schemaLocation".equals(attribute.getLocalName())
                && attribute.getNodeValue().equals("http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd");
            if (!attribute.getNodeName().startsWith("xmlns") && !standardSchema)
                attributes.add(attribute.getNodeName() + "=" + attribute.getNodeValue());
        }
        attributes.forEach(a -> text.append('|').append(a.length()).append(':').append(a));
        text.append('>');
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child) text.append(canonical(child, before, after));
            else if (node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE) {
                String value = node.getTextContent().trim();
                if ("version".equals(element.getLocalName()) && value.equals(before)) value = after;
                if (!value.isEmpty()) text.append(value.length()).append(':').append(value);
            }
        }
        return text.append("</>").toString();
    }

    private static byte[] blob(Repository repository, RevCommit commit, String path) throws IOException {
        try (var tree = TreeWalk.forPath(repository, path, commit.getTree())) {
            require(tree != null && FileMode.REGULAR_FILE.equals(tree.getFileMode(0)), "missing ordinary release input: " + path);
            return repository.open(tree.getObjectId(0), Constants.OBJ_BLOB).getBytes();
        }
    }

    private static void descriptor(Path path, String version, String next) throws IOException {
        var properties = new Properties();
        try (var input = Files.newInputStream(path)) { properties.load(input); }
        require("end-release".equals(properties.getProperty("completedPhase")) && ("v" + version).equals(properties.getProperty("scm.tag")), "Maven prepare did not complete for this tag");
        require(version.equals(properties.getProperty("project.rel.io.github.carstenartur:regelsuche-parent"))
            && next.equals(properties.getProperty("project.dev.io.github.carstenartur:regelsuche-parent")), "Maven descriptor version mismatch");
        require("false".equals(properties.getProperty("pushChanges")), "preparation must not publish changes");
    }

    private static void remove(Path root) throws IOException {
        try (var paths = Files.walk(root)) { for (var path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path); }
    }
    static String hash(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalArgumentException(message); }
}
