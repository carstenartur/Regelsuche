package example;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class FamilyCertificatesTest {
    @Test void externalSdkExecutesAndVerifiesAllFourFamilies() {
        assertEquals(List.of("recursive tree: max branching=8; all-depth potential<=1/2",
            "infinite lattice comparison: certified margin>10=true",
            "million-spin MPS: norm2=2; energy=0; ground weight>=1; all-length witness=true",
            "source-derived tensor plan: direct=120; selected=78"),FamilyCertificates.run());
    }
}
