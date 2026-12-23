import java.nio.file.Files;
import java.nio.file.Path;

/** Print a conditional proposal without loading or running the supplied source. */
public final class Suggest {
    public static void main(String[] args) throws Exception {
        if (args.length != 5)
            throw new IllegalArgumentException("source.java entry inputs outputs payloadBudgetBytes");
        var match = LoopReader.read(Files.readString(Path.of(args[0])), args[1]);
        if (match.isEmpty()) {
            System.out.println("No supported table reduction");
            return;
        }
        var result = Discovery.propose(match.get(), Integer.parseInt(args[2]),
                Integer.parseInt(args[3]), Long.parseLong(args[4]));
        if (result.isEmpty()) {
            System.out.println("Keep original loop under the given limits");
            return;
        }
        var plan = result.get();
        System.out.println("Source: " + plan.match());
        System.out.println("Candidate: " + plan.merge() + " at " + plan.proof().shifts()
                + " then " + plan.fold() + " over inputs");
        System.out.println("Lookups per position: " + plan.originalReads() + " -> " + plan.candidateReads());
        System.out.println("Array payload in bytes: " + plan.payload());
        System.out.println("Required conditions: " + plan.proof().guards());
    }
}
