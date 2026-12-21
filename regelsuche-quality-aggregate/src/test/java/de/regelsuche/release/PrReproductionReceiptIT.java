package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PrReproductionReceiptIT {
    @Test
    void independentBuildsMustMatchThisExactSource() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot")).toRealPath();
        var identity = QualityCollectionCheckout.identity(root);
        var receipt = QualityAcceptanceCollection.JSON.readTree(
            root.resolve(MavenPublicReproductionIT.OUTPUT).resolve("verification.json").toFile());
        assertEquals("regelsuche.maven.public-reproduction/v1", receipt.required("schema").asText());
        assertEquals("PASSED", receipt.required("status").asText());
        assertEquals("MAVEN", receipt.required("buildSystem").asText());
        assertEquals(identity.required("revision"), receipt.required("sourceRevision"));
        assertEquals(identity.required("tree"), receipt.required("sourceTree"));
        assertFalse(identity.required("trackedChangesPresent").asBoolean(true));
        PrReportImportIT.suite(root, "quality-aggregate", "release.MavenPublicReproductionIT", 1);
    }
}
