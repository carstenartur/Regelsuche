package de.regelsuche.release;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PublicLifecycleComparisonContainerIT {
    @Test void historical(@TempDir Path input) throws Throwable {
        FrozenPolynomialStudyContainer.run(FrozenPolynomialStudyContainer.Study.HISTORICAL, input);
    }

    @Test void knowledge(@TempDir Path input) throws Throwable {
        FrozenPolynomialStudyContainer.run(FrozenPolynomialStudyContainer.Study.KNOWLEDGE, input);
    }
}
