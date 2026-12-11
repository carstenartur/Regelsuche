package de.regelsuche.quality.knowledge;

import java.io.PrintStream;
import java.nio.file.Path;

/** Java entry point shared by Maven replay and the transitional Gradle adapter. */
public final class AiKnowledgeArtifactsMain {
    private AiKnowledgeArtifactsMain() {}

    public static void main(String[] args) {
        int result = run(args, System.out, System.err);
        if (result != 0) System.exit(result);
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        Path root = Path.of("build/ai-knowledge");
        Path contract = Path.of("config/ai-knowledge-capability-coverage.json");
        for (int index = 0; index < args.length; index++) {
            String option = args[index];
            if ("--help".equals(option) || "-h".equals(option)) {
                usage(out);
                return 0;
            }
            if (!"--root".equals(option) && !"--coverage-contract".equals(option)
                    || index + 1 == args.length || args[index + 1].startsWith("--")) {
                usage(err);
                return 2;
            }
            Path value = Path.of(args[++index]);
            if ("--root".equals(option)) root = value;
            else contract = value;
        }
        var result = AiKnowledgeArtifacts.verify(root, contract);
        result.warnings().forEach(message -> out.println("WARNING: " + message));
        result.errors().forEach(message -> err.println("ERROR: " + message));
        if (!result.passed()) return 1;
        out.println("AI knowledge artifacts passed required-file, evidence and "
            + "schema-v3 and semantic capability-coverage checks.");
        return 0;
    }

    private static void usage(PrintStream out) {
        out.println("usage: AiKnowledgeArtifactsMain [--root <artifacts>] [--coverage-contract <contract.json>]");
    }
}
