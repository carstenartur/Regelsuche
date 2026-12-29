import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/** Trusted local launcher. Paths to sealed data must never become Maven properties. */
public final class FlagshipFreezeLauncher {
    private FlagshipFreezeLauncher() {}

    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length != 7 || !(args[0].equals("--validate") || args[0].equals("--assemble"))
                || !args[1].matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("Expected a mode, commit and five paths");
        }
        Path root = Path.of("").toRealPath();
        Path validation = input(args[2]);
        Path finalTest = input(args[3]);
        if (validation.startsWith(root) || finalTest.startsWith(root)) {
            throw new IllegalArgumentException("Private bundles must remain outside the checkout");
        }
        Path review = input(args[4]);
        Path decision = input(args[5]);
        Path output = Path.of(args[6]).toAbsolutePath().normalize();
        if (args[6].isBlank() || Files.isSymbolicLink(output)) {
            throw new IllegalArgumentException("Expected a public output directory");
        }
        if (!Files.notExists(output, LinkOption.NOFOLLOW_LINKS)) {
            try (var entries = Files.list(output)) {
                if (entries.findAny().isPresent()) {
                    throw new IllegalArgumentException("Public output must be empty");
                }
            }
        }
        if (args[0].equals("--validate")) return;

        Path target = root.resolve("app/target");
        String dependencies = Files.readString(target.resolve("runtime-classpath.txt")).strip();
        if (dependencies.isBlank()) throw new IOException("Missing Maven runtime classpath");
        String classpath = target.resolve("classes") + File.pathSeparator + dependencies;
        String executable = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        int status = new ProcessBuilder(executable, "-cp", classpath,
            "de.regelsuche.evolution.FlagshipRewriteProgramFreezeAssembler", args[1],
            validation.toString(), finalTest.toString(), review.toString(), decision.toString(),
            output.toString()).inheritIO().start().waitFor();
        if (status != 0) System.exit(status);
    }

    private static Path input(String raw) throws IOException {
        Path path = Path.of(raw).toRealPath();
        if (raw.isBlank() || !Files.isRegularFile(path)) throw new IOException("Expected a regular input file");
        return path;
    }
}
