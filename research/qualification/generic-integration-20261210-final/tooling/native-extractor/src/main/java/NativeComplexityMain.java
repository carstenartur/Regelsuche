import java.nio.file.Path;
import org.aiknowledge.core.AiKnowledgeRunner;
import org.aiknowledge.core.ExtractionOptions;

/** Invokes the released native extraction facade without modifying its analysis. */
public final class NativeComplexityMain {
    private NativeComplexityMain() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("expected <repository> <output>");
        new AiKnowledgeRunner().analyze(ExtractionOptions.defaults(Path.of(args[0]), Path.of(args[1])));
    }
}
