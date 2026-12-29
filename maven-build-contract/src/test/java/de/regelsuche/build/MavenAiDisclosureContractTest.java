package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Link;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.junit.jupiter.api.Test;

/** Protect the central disclosure, not the attribution of individual artifacts. */
class MavenAiDisclosureContractTest {
    private static final String POLICY = "docs/ai-use.md";
    private static final String AI_EN = "Generative AI contributed substantially";
    private static final String REVIEW_DE = "Eine unabhängige fachliche Begutachtung steht aus";

    @Test
    void currentEntryPointsRetainDisclosureAndPolicyLinks() throws IOException {
        Path root = repositoryRoot();
        verifyFile(root, "README.md", POLICY, List.of(
            AI_EN, "review of the mathematical manuscripts is pending",
            "automated checks are not a substitute", REVIEW_DE));
        verifyFile(root, "docs/start-here.md", "ai-use.md", List.of(
            AI_EN, "expert review of its mathematical manuscripts is pending"));
        verifyFile(root, "docs/getting-started.md", "ai-use.md", List.of(
            "Generative KI war an diesem Projekt erheblich beteiligt",
            "fachliche Begutachtung steht aus"));
        verifyFile(root, "docs/README.md", "ai-use.md", List.of());
        verifyFile(root, "docs/documentation-conventions.md", "ai-use.md", List.of());
        verifyFile(root, "docs/forschungsnotizen/README.md", "../ai-use.md", List.of(
            "mit erheblicher KI-Unterstützung entstanden", REVIEW_DE));
    }

    @Test
    void centralPolicyDistinguishesAttributionExecutionAndReview() throws IOException {
        verifyFile(repositoryRoot(), POLICY,
            "https://github.com/carstenartur/Regelsuche/pull/1747", List.of(
                "Generative AI tools contributed substantially",
                "Independent expert review of the mathematical manuscripts is pending",
                "Where no record exists, the provenance is undocumented",
                "AI-assisted development", "AI-assisted derivation or writing",
                "Autonomous Regelsuche execution", "Automated verification",
                "Independent review", "not an expert review",
                "Historical releases and archived DOIs keep their original text"));
    }

    @Test
    void silverboxEntryLinksDatedProvenanceWithoutChangingHistoricalClaims() throws IOException {
        Path root = repositoryRoot();
        String directory = "docs/research/silverbox/";
        String addendum = "ai-provenance-addendum-20261220.md";
        verify(Files.readString(root.resolve(directory + "README.md")),
            directory + "README.md", addendum, List.of("KI-Herkunft:"));
        verifyFile(root, directory + addendum, "../../ai-use.md", List.of(
            "Artifact-specific provenance is undocumented",
            "This is a statement about execution, not about development or manuscript authorship",
            "Automated verification is not independent human review",
            "not peer reviewed", "does not change any published DOI metadata"));
        String markdown = Files.readString(root.resolve(directory + addendum));
        for (String report : List.of("technical-report-v1.md", "technical-report-v2.md",
                "technical-report-v2.1.md")) {
            verify(markdown, addendum, report, List.of());
            assertTrue(Files.isRegularFile(root.resolve(directory + report)),
                () -> "Missing historical report " + report);
        }
    }

    @Test
    void silverboxPdfAuditBindsRetainedArtifactsWithoutClaimingReview() throws IOException,
            NoSuchAlgorithmException {
        Path root = repositoryRoot();
        String directory = "docs/research/silverbox/";
        String path = directory + "ai-provenance-addendum-20261220.md";
        String markdown = Files.readString(root.resolve(path));
        String heading = "## Follow-up audit: retained PDF content (26 December 2026)";
        String followup = followupSection(markdown, heading);
        String audit = "https://github.com/carstenartur/Regelsuche/issues/1746#issuecomment-8095643131";
        List<String> claims = List.of(
            "No explicit generative-AI development or writing disclosure was found",
            "Artifact-specific AI provenance remains undocumented",
            "Absence of such a statement does not establish AI-free development or authorship",
            "Automated verification is not independent human review",
            "does not revise any historical PDF, result, release, DOI or Zenodo record",
            "does not establish public HTTP delivery or claim independent review");
        verify(followup, path, audit, claims);
        verify(followup, path,
            "https://github.com/carstenartur/Regelsuche/actions/runs/51524829408/artifacts/17754052275",
            List.of());
        record Pdf(String filename, String sha256) { }
        List<Pdf> pdfs = List.of(
            new Pdf("technical-report-v1.pdf", "ba9d1452833bca0c9628037ab46b8af968c8f4b89ca4c336ea20470d49acf296"),
            new Pdf("technical-report-v2-draft.pdf", "7b856ce8362a2a16a0e165c5c00c2e66c7b5a90476a4d7c4381eb48df4ba3c3e"),
            new Pdf("technical-report-v2.pdf", "ef3e60b5e23905010bb336ba1e85b58143dfd0dd8f823d81e7dd1921e88b2146"),
            new Pdf("technical-report-v2.1.pdf", "7a0647352847452c6648abda2961d811f08a45e09a0e609b46420cb0c30e64ce"),
            new Pdf("reproduction-addendum-20261214.pdf", "8380de6fbbffb53331100c22927e28490e2806db0792302348f483289328af43"));
        String prefix = "https://github.com/carstenartur/Regelsuche/blob/"
            + "98e9647e79019532073290a47e04a91c96c6c86a/" + directory;
        for (Pdf pdf : pdfs) {
            String link = prefix + pdf.filename();
            verifyReportRow(followup, path, link, pdf.sha256());
            byte[] bytes = Files.readAllBytes(root.resolve(directory + pdf.filename()));
            verifyPdfDigest(bytes, pdf.filename(), pdf.sha256());
            byte[] altered = bytes.clone();
            altered[altered.length - 1] ^= 1;
            assertThrows(AssertionError.class, () -> verifyPdfDigest(altered, pdf.filename(), pdf.sha256()));
        }
        Pdf first = pdfs.getFirst();
        String swapped = followup.replace(first.sha256(), pdfs.get(1).sha256());
        assertThrows(AssertionError.class, () -> verifyReportRow(swapped, path,
            prefix + first.filename(), first.sha256()));
        assertThrows(AssertionError.class, () -> verify(
            followup.replace("Artifact-specific AI provenance remains undocumented", "Provenance"),
            path, audit, claims));
    }

    private static void verifyPdfDigest(byte[] bytes, String filename, String sha256)
            throws NoSuchAlgorithmException {
        String actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        assertTrue(actual.equals(sha256), () -> "Historical PDF bytes differ: " + filename);
    }

    @Test
    void paperCatalogueLinksVersionBoundProvenanceAddendum() throws IOException {
        Path root = repositoryRoot();
        String addendum = "research/paper-ai-provenance-20261220.md";
        verify(Files.readString(root.resolve("docs/README.md")), "docs/README.md",
            addendum, List.of("Datierter KI-Herkunftsnachtrag"));
        String path = "docs/" + addendum;
        verifyFile(root, path, "../ai-use.md", List.of(
            "Artifact-specific provenance is undocumented",
            "Automated verification is not independent human review",
            "Automated assistance was used to prepare parts of the software, tests and manuscript",
            "This addendum does not revise the historical manuscripts or their archives"));
        String markdown = Files.readString(root.resolve(path));
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/5379c1da308affc20d358e0359ad9b7117258eec/paper/manuscript.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/e9288da967555d47bb7c80bc1d4eb5b33578d6f3/paper/software-paper.md",
            List.of());
    }

    @Test
    void erbenchCatalogueLinksVersionBoundProvenanceAddendum() throws IOException {
        Path root = repositoryRoot();
        String addendum = "research/erbench-ai-provenance-20261220.md";
        verify(Files.readString(root.resolve("docs/README.md")), "docs/README.md",
            addendum, List.of("Datierter KI-Herkunftsnachtrag zu ERBench"));
        String path = "docs/" + addendum;
        verifyFile(root, path, "../ai-use.md", List.of(
            "Artifact-specific provenance is undocumented",
            "Automated verification is not independent human review",
            "This addendum does not revise the historical reports or their archives"));
        String markdown = Files.readString(root.resolve(path));
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/bb005c8d061faf69517d5833b7296f6aede75303/docs/research/adaptive-erbench/README.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/bb005c8d061faf69517d5833b7296f6aede75303/docs/research/adaptive-erbench/scorer-correction.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/d6187057d41058ffcc3994156e245424524ca775/docs/research/hybridsr/erbench-prequalification/PUBLICATION.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/50409b989743f96c45f5f7bc5b2cb770e3283345/docs/research/erbench/native-author-followup-20261212/RESULTS.md",
            List.of());
    }

    @Test
    void recentSearchReportsLinkVersionBoundProvenanceAddendum() throws IOException {
        Path root = repositoryRoot();
        String addendum = "research/erbench-search-ai-provenance-20261221.md";
        verify(Files.readString(root.resolve("docs/README.md")), "docs/README.md",
            addendum, List.of("Datierter KI-Herkunftsnachtrag zu den neuen Suchverfahren"));
        String path = "docs/" + addendum;
        verifyFile(root, path, "../ai-use.md", List.of(
            "Artifact-specific provenance is undocumented",
            "The specific contributions to the derivations and text",
            "Automated verification is not independent human review",
            "No independent human expert review of these reports",
            "No frozen data, archived result, original report or DOI metadata is modified"));
        String markdown = Files.readString(root.resolve(path));
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/da9829c3b60a1baeb3f6f628436491e7b69d8cb2/docs/research/structure-reconstruction-20261220/README.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/da9829c3b60a1baeb3f6f628436491e7b69d8cb2/docs/research/joint-grammar-20261221/README.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/da9829c3b60a1baeb3f6f628436491e7b69d8cb2/docs/research/phase-blocks-20261221/README.md",
            List.of());
    }


    @Test
    void adaptivePortfolioFollowupRetainsVersionBoundAttributionLimits() throws IOException {
        Path root = repositoryRoot();
        String path = "docs/research/erbench-search-ai-provenance-20261221.md";
        verifyFile(root, path, "../ai-use.md", List.of(
            "Artifact-specific AI provenance is undocumented",
            "no individual attribution or share of human or AI contributions is inferred",
            "not independent human expert review",
            "The private inputs were not accessed in this audit",
            "The original report and its numerical results remain unchanged"));
        String markdown = Files.readString(root.resolve(path));
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/blob/8c76f4b6c27f653bf48da94f5fc51743cc8b25e1/docs/research/adaptive-portfolio-20261221/README.md",
            List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/pull/1777", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/commit/8c76f4b6c27f653bf48da94f5fc51743cc8b25e1", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/actions/runs/50820245000", List.of());
        assertTrue(markdown.contains("dd4b83e81949e63df3c64d301445838dc9e3faa6"));
    }


    @Test
    void denominatorAndFmFollowupRetainsVersionBoundAttributionLimits() throws IOException {
        Path root = repositoryRoot();
        String path = "docs/research/erbench-search-ai-provenance-20261221.md";
        String markdown = Files.readString(root.resolve(path));
        String heading = "## Follow-up audit: extrapolation, denominator search and FM";
        String followup = followupSection(markdown, heading);
        List<String> claims = List.of(
            "Artifact-specific AI provenance is undocumented",
            "no individual tool attribution or contribution percentage is inferred",
            "Automated verification is not independent human review",
            "The original reports and numerical results remain unchanged",
            "The private inputs were not accessed in this audit");
        verify(followup, path,
            "https://github.com/carstenartur/Regelsuche/commit/928d830931df1ec1309a4fc1d12ca9677ca51b13", claims);
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Regelsuche/blob/9ebb59fb1be5a80514c731d7f965f63010920367/docs/research/stability-20261221/README.md",
            "b1f1473a9c690fc993a721358142ba4e3567a498");
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Regelsuche/blob/9ebb59fb1be5a80514c731d7f965f63010920367/docs/research/shared-ratios-20261221/README.md",
            "076789bb670e183a15976a5d878e6286ae3ce293");
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Regelsuche/blob/29e0d6dc28fbd6dfd433d1773bbcb279e8bfb944/docs/research/profiled-ratios-20261221/README.md",
            "a7ab99b9e11ab9863aa3a61639de9f2d679e7b30");
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Regelsuche/blob/29e0d6dc28fbd6dfd433d1773bbcb279e8bfb944/docs/research/linked-denominators-20261221/README.md",
            "dacc9090f09ddb733cde072287691f755d2f97f1");
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Regelsuche/blob/8b9e2407030f39c85355ecf77ee52ee612349dbe/docs/research/frequency-modulation-20261221/README.md",
            "5f32c147055a0c8c2aa69f7784a02a3fe0dc7dd7");
        verify(followup, path,
            "https://github.com/carstenartur/Regelsuche/pull/1778", List.of());
        verify(followup, path,
            "https://github.com/carstenartur/Regelsuche/pull/1779", List.of());
        verify(followup, path,
            "https://github.com/carstenartur/Regelsuche/pull/1780", List.of());
        verify(followup, path,
            "https://github.com/carstenartur/Regelsuche/actions/runs/50882187864", List.of());
        verify(followup, path,
            "https://github.com/carstenartur/Regelsuche/actions/runs/50880575771", List.of());
        verify(followup, path,
            "https://github.com/carstenartur/Regelsuche/actions/runs/50884666402", List.of());
        String missingAttribution = markdown.replace(followup,
            followup.replace("Artifact-specific AI provenance", "Provenance"));
        assertThrows(AssertionError.class, () -> verify(
            followupSection(missingAttribution, heading),
            path, "https://github.com/carstenartur/Regelsuche/commit/928d830931df1ec1309a4fc1d12ca9677ca51b13", claims));
        String swapped = followup.replace("b1f1473a9c690fc993a721358142ba4e3567a498", "swap-placeholder")
            .replace("076789bb670e183a15976a5d878e6286ae3ce293", "b1f1473a9c690fc993a721358142ba4e3567a498")
            .replace("swap-placeholder", "076789bb670e183a15976a5d878e6286ae3ce293");
        assertThrows(AssertionError.class, () -> verifyReportRow(swapped, path,
            "https://github.com/carstenartur/Regelsuche/blob/9ebb59fb1be5a80514c731d7f965f63010920367/docs/research/stability-20261221/README.md",
            "b1f1473a9c690fc993a721358142ba4e3567a498"));
    }

    @Test
    void recursiveAndAffineFollowupRetainsVersionBoundAttributionLimits() throws IOException {
        Path root = repositoryRoot();
        String path = "docs/research/erbench-search-ai-provenance-20261221.md";
        String markdown = Files.readString(root.resolve(path));
        String heading = "## Follow-up audit: recursive inverse composition and affine joins";
        String followup = followupSection(markdown, heading);
        List<String> claims = List.of(
            "Artifact-specific AI provenance is undocumented",
            "no individual tool attribution or contribution percentage is inferred",
            "Automated verification is not independent human review",
            "The original reports and numerical results remain unchanged",
            "The private inputs were not accessed in this audit",
            "not a blind test",
            "historical gains predate the isolated affine pass");
        String revision = "https://github.com/carstenartur/Regelsuche/commit/717a8f4dadf3f0a6d8a1d85e860ddfe3aec88e4d";
        verify(followup, path, revision, claims);
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Regelsuche/blob/9c5155c12cbe702419df50febe64a421140066d1/docs/research/inverse-composition-20261221/README.md",
            "142acf52ec8a72b51c3fa2e872daa68af8b26487");
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Regelsuche/blob/9c5155c12cbe702419df50febe64a421140066d1/docs/research/signal-allocation-20261221/README.md",
            "2473a1ee93484c2aa321175e284e57833e67a931");
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Regelsuche/blob/717a8f4dadf3f0a6d8a1d85e860ddfe3aec88e4d/docs/research/reversible-join-20261221/README.md",
            "145e2d5875a783207324ac859bae2b2cd912565b");
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Regelsuche/blob/717a8f4dadf3f0a6d8a1d85e860ddfe3aec88e4d/docs/research/affine-join-20261221/README.md",
            "ffbb44c0322355b94d6ba63e87a4623bc22a7e6f");
        verify(followup, path, "https://github.com/carstenartur/Regelsuche/pull/1782", List.of());
        verify(followup, path, "https://github.com/carstenartur/Regelsuche/pull/1783", List.of());
        verify(followup, path, "https://github.com/carstenartur/Regelsuche/actions/runs/50954265131", List.of());
        verify(followup, path, "https://github.com/carstenartur/Regelsuche/actions/runs/50954271855", List.of());
        assertThrows(AssertionError.class, () -> verify(
            followup.replace("Artifact-specific AI provenance", "Provenance"),
            path, revision, claims));
    }

    private static String followupSection(String markdown, String heading) {
        int start = markdown.indexOf(heading);
        assertTrue(start >= 0, () -> "Missing dated follow-up audit: " + heading);
        int end = markdown.indexOf("\n## ", start + heading.length());
        return markdown.substring(start, end < 0 ? markdown.length() : end);
    }

    private static void verifyReportRow(String markdown, String file, String link, String blob) {
        verify(markdown, file, link, List.of());
        assertTrue(markdown.lines().anyMatch(line -> line.contains("](" + link + ") | `" + blob + "` |")),
            () -> file + " missing bound report/blob pair: " + link + " / " + blob);
    }

    @Test
    void crossProjectProvenanceLinksSixMergedSourcesWithoutClaimingReview() throws IOException {
        Path root = repositoryRoot();
        String addendum = "research/cross-project-ai-provenance-20261221.md";
        verify(Files.readString(root.resolve(POLICY)), POLICY, addendum,
            List.of("dated cross-project AI provenance inventory"));
        String path = "docs/" + addendum;
        verifyFile(root, path, "../ai-use.md", List.of(
            "merged GitHub Copilot contributions",
            "not a complete attribution inventory",
            "Artifact-specific provenance is undocumented",
            "Automated verification is not independent human review",
            "Project-specific README and policy corrections",
            "remain open", "No other repository was modified"));
        String markdown = Files.readString(root.resolve(path));
        verify(markdown, path,
            "https://github.com/carstenartur/sandbox/pull/1637", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/sandbox/commit/6254d02c62c7c7aa8ae16f2c5491df49dd7cbb9a", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/sandbox/pull/1634", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/sandbox/commit/922503f9aa3b5709860313e833406e7705d891fd", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Fresnel/pull/69", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Fresnel/commit/3a5489270833ef615c3b948335ce86e3807218bf", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Fresnel/pull/66", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/Fresnel/commit/190a96f0c09604b463295e7c06103cbbae5b608c", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/audio-analyzer/pull/250", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/audio-analyzer/commit/200973fa074ea22d3745a42085acfa3a9078f311", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/audio-analyzer/pull/238", List.of());
        verify(markdown, path,
            "https://github.com/carstenartur/audio-analyzer/commit/e620007ca6aed84ccdf2209b8d569bea5f573f06", List.of());
    }

    @Test
    void crossProjectReleaseAncestryPreservesSourceBindings() throws IOException {
        Path root = repositoryRoot();
        String path = "docs/research/cross-project-ai-provenance-20261221.md";
        String markdown = Files.readString(root.resolve(path));
        String followup = followupSection(markdown, "## Follow-up 2026-12-23 — release ancestry");
        verify(followup, path, "../../CITATION.cff", List.of(
            "zero commits behind", "exact merge base",
            "not the presence of every original line",
            "Artifact-specific provenance is undocumented",
            "independent human review", "not applied to the related projects",
            "authorized owner's decision"));
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/sandbox/releases/tag/v1.3.12",
            "55729e775c58bf67d32bfdcd73fcfb1f24ac7277");
        assertTrue(followup.lines().anyMatch(line ->
            line.contains("https://github.com/carstenartur/sandbox/releases/tag/v1.3.0")
                && line.contains("https://github.com/carstenartur/sandbox/pull/191")
                && line.contains("https://github.com/carstenartur/sandbox/releases/tag/v1.3.12")
                && line.contains("55729e775c58bf67d32bfdcd73fcfb1f24ac7277")
                && line.contains("https://github.com/carstenartur/sandbox/compare/0ed41f282bf46610d64af71becf1fb9a4e84c733...55729e775c58bf67d32bfdcd73fcfb1f24ac7277")),
            "Sandbox release ancestry sources must remain in the same row");
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/Fresnel/releases/tag/0.1.9",
            "3bc557ee7d0553512fef397cb20c3801f0f0315c");
        assertTrue(followup.lines().anyMatch(line ->
            line.contains("https://github.com/carstenartur/Fresnel/releases/tag/0.1.5")
                && line.contains("https://github.com/carstenartur/Fresnel/pull/61")
                && line.contains("https://github.com/carstenartur/Fresnel/releases/tag/0.1.9")
                && line.contains("3bc557ee7d0553512fef397cb20c3801f0f0315c")
                && line.contains("https://github.com/carstenartur/Fresnel/compare/e0c03ebe8cb8a91dfaced3d1124bbb4a7cf66ad7...3bc557ee7d0553512fef397cb20c3801f0f0315c")),
            "Fresnel release ancestry sources must remain in the same row");
        verifyReportRow(followup, path,
            "https://github.com/carstenartur/audio-analyzer/releases/tag/v0.1.0",
            "579861b810bd3f79122cf7ec6acac78d07bd5e10");
        assertTrue(followup.lines().anyMatch(line ->
            line.contains("https://github.com/carstenartur/audio-analyzer/releases/tag/v0.0.4")
                && line.contains("https://github.com/carstenartur/audio-analyzer/pull/223")
                && line.contains("https://github.com/carstenartur/audio-analyzer/releases/tag/v0.1.0")
                && line.contains("579861b810bd3f79122cf7ec6acac78d07bd5e10")
                && line.contains("https://github.com/carstenartur/audio-analyzer/compare/c1ffe5de7110b90fca66ee2ba48bd0514621d76f...579861b810bd3f79122cf7ec6acac78d07bd5e10")),
            "Audio Analyzer release ancestry sources must remain in the same row");
        assertThrows(AssertionError.class, () -> verifyReportRow(
            followup.replace("55729e775c58bf67d32bfdcd73fcfb1f24ac7277", "unbound"),
            path, "https://github.com/carstenartur/sandbox/releases/tag/v1.3.12", "55729e775c58bf67d32bfdcd73fcfb1f24ac7277"));
    }

    @Test
    void releaseNoteAuditPreservesTagBindingsAndExternalDecision() throws IOException {
        Path root = repositoryRoot();
        String addendum = "research/release-ai-provenance-20261222.md";
        String path = "docs/" + addendum;
        verify(Files.readString(root.resolve(POLICY)), POLICY, addendum,
            List.of("dated release-note AI provenance audit"));
        verify(Files.readString(root.resolve("docs/TODO-extern.md")), "docs/TODO-extern.md",
            addendum, List.of("Repository-Inhaber entscheidet"));
        verifyFile(root, path, "../ai-use.md", List.of(
            "Artifact-specific provenance is undocumented",
            "Automated verification is not independent human review",
            "This is a proposal, not a modification of a published release",
            "No historical tag, release description, asset, DOI or Zenodo record was changed"));
        String markdown = Files.readString(root.resolve(path));
        verify(markdown, path, "https://github.com/carstenartur/Regelsuche/pull/1", List.of());
        verify(markdown, path, "https://github.com/carstenartur/Regelsuche/commit/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.1.0",
            "266e5564c96fc13e6c478c9aaeab10c11d136e8d");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...266e5564c96fc13e6c478c9aaeab10c11d136e8d", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.1.1",
            "8b2fedba12894217a995a7c6b267df0e1e2e90e8");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...8b2fedba12894217a995a7c6b267df0e1e2e90e8", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.1.2",
            "46ec6a433f2cf80e5afb078db60bd062bb8dea50");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...46ec6a433f2cf80e5afb078db60bd062bb8dea50", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.1.3",
            "b6d75a885b2d48dc5c215810f7a67921c44188ce");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...b6d75a885b2d48dc5c215810f7a67921c44188ce", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.1.4",
            "7c5c360dbc679bb5a84f6aa4f45059f85966d0aa");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...7c5c360dbc679bb5a84f6aa4f45059f85966d0aa", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.2.0",
            "aebf9221f7ad7d9aa9a52d1ea81120111eb01990");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...aebf9221f7ad7d9aa9a52d1ea81120111eb01990", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.3.0",
            "b9a19fc8fe69962ae1880d46ac158108dea8711d");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...b9a19fc8fe69962ae1880d46ac158108dea8711d", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.4.0",
            "a5f17cfe7ce9a6bed71c4a56f80254f509eebc46");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...a5f17cfe7ce9a6bed71c4a56f80254f509eebc46", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.0",
            "f4d12bc698f2fa92e37ac018957cc125e74289f8");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...f4d12bc698f2fa92e37ac018957cc125e74289f8", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.1",
            "9bc8f6b2c4a6cd13347ff18458f3a0ea549ec7f1");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...9bc8f6b2c4a6cd13347ff18458f3a0ea549ec7f1", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.2",
            "ca38d64cca3e415e7c7823e39cadbf762b908ef6");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...ca38d64cca3e415e7c7823e39cadbf762b908ef6", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.3",
            "3ffbfb2d1ed63b73926e7c06471116714068cf1b");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...3ffbfb2d1ed63b73926e7c06471116714068cf1b", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.4",
            "40b391317f441f7b60292b67210e35767d81479c");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...40b391317f441f7b60292b67210e35767d81479c", List.of());
        verifyReportRow(markdown, path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.5",
            "817dbfd6dac52b7efb2db48ab205a69b4472de54");
        verify(markdown, path,
            "https://github.com/carstenartur/Regelsuche/compare/1e0371817046c3b8fbc60d2cd66052e0e5c2d06d...817dbfd6dac52b7efb2db48ab205a69b4472de54", List.of());
        assertThrows(AssertionError.class, () -> verifyReportRow(
            markdown.replace("b9a19fc8fe69962ae1880d46ac158108dea8711d", "a5f17cfe7ce9a6bed71c4a56f80254f509eebc46"), path,
            "https://github.com/carstenartur/Regelsuche/releases/tag/v0.3.0",
            "b9a19fc8fe69962ae1880d46ac158108dea8711d"));
    }

    @Test
    void recentBenchmarkAddendaRetainSearchEvidenceLimits() throws IOException {
        Path root = repositoryRoot();
        String path = "docs/research/search-stages-20261227/README.md";
        String heading = "## Nachtrag zur Herkunft und Evidenzgrenze · 28. Dezember 2026";
        String markdown = Files.readString(root.resolve(path));
        String addendum = followupSection(markdown, heading);
        List<String> claims = List.of(
            "ist in den geprüften öffentlichen Unterlagen nicht dokumentiert",
            "Dieser Nachtrag selbst wurde mit generativer KI erstellt",
            "keine unabhängige menschliche Begutachtung",
            "keine vollständige Wiederholung der Messung",
            "mehr verspätete Rückgaben",
            "Der ursprüngliche Bericht und sämtliche CSV-Messwerte bleiben unverändert");
        verify(Files.readString(root.resolve(POLICY)), POLICY,
            "research/search-stages-20261227/README.md#nachtrag-zur-herkunft-und-evidenzgrenze--28-dezember-2026", List.of());
        verify(addendum, path, "../../ai-use.md", claims);
        verify(addendum, path, "https://github.com/carstenartur/Regelsuche/pull/1811", List.of());
        verify(addendum, path, "er-summary.csv", List.of());
        assertThrows(AssertionError.class, () -> verify(
            addendum.replace("keine unabhängige menschliche Begutachtung", ""),
            path, "../../ai-use.md", claims));
    }

    @Test
    void searchWindowAddendumRetainsEvidenceLimits() throws IOException {
        Path root = repositoryRoot();
        String path = "docs/research/search-windows-20261227/README.md";
        String heading = "## Nachtrag zur Herkunft und Evidenzgrenze · 28. Dezember 2026";
        String addendum = followupSection(Files.readString(root.resolve(path)), heading);
        List<String> claims = List.of(
            "ist in den geprüften öffentlichen Unterlagen nicht dokumentiert",
            "Dieser Nachtrag selbst wurde mit generativer KI erstellt",
            "keine unabhängige menschliche Begutachtung",
            "weder die Gleichheit des tatsächlichen Rechenverbrauchs noch einen vollständigen Replay",
            "Die vertraulichen Versuchsdaten und Einzelvorhersagen wurden nicht eingesehen",
            "Die numerischen Verluste des ursprünglichen Berichts bleiben ausdrücklich bestehen",
            "Der ursprüngliche Bericht und sämtliche CSV-Messwerte bleiben unverändert");
        verify(Files.readString(root.resolve(POLICY)), POLICY,
            "research/search-windows-20261227/README.md#nachtrag-zur-herkunft-und-evidenzgrenze--28-dezember-2026", List.of());
        verify(addendum, path, "../../ai-use.md", claims);
        verify(addendum, path, "https://github.com/carstenartur/Regelsuche/pull/1813", List.of());
        verify(addendum, path, "https://github.com/carstenartur/Regelsuche/actions/runs/52318216004", List.of());
        verify(addendum, path,
            "https://github.com/carstenartur/Regelsuche/blob/cea908b853b36757c88caaa66f410faaa1405e77/docs/research/search-windows-20261227/README.md", List.of());
        verify(addendum, path,
            "https://github.com/carstenartur/Regelsuche/blob/cea908b853b36757c88caaa66f410faaa1405e77/docs/research/search-windows-20261227/comparison.csv", List.of());
        assertThrows(AssertionError.class, () -> verify(
            addendum.replace("keine unabhängige menschliche Begutachtung", ""),
            path, "../../ai-use.md", claims));
        assertThrows(AssertionError.class, () -> verify(
            addendum.replace("ist in den geprüften öffentlichen Unterlagen nicht dokumentiert", ""),
            path, "../../ai-use.md", claims));
    }

    @Test
    void recentBenchmarkAddendaRetainTaylorEvidenceLimits() throws IOException {
        Path root = repositoryRoot();
        String path = "research/benchmarks/hipparchus423/AI-PROVENANCE-2026-12-28.md";
        List<String> claims = List.of(
            "AI assistance for development, analysis and test preparation",
            "no particular tool or contribution percentage is inferred",
            "not an independent human review",
            "does not independently reproduce the exploratory timing measurements",
            "not equal total elapsed CPU seconds",
            "The original report and measurements are unchanged");
        verify(Files.readString(root.resolve(POLICY)), POLICY,
            "../research/benchmarks/hipparchus423/AI-PROVENANCE-2026-12-28.md", List.of());
        verifyFile(root, path, "../../../docs/ai-use.md", claims);
        String markdown = Files.readString(root.resolve(path));
        String mainRun = "https://github.com/carstenartur/Regelsuche/actions/runs/52213192551";
        verify(markdown, path, "https://github.com/carstenartur/Regelsuche/pull/1814", List.of());
        verify(markdown, path, mainRun, List.of());
        verify(markdown, path, "https://github.com/carstenartur/Regelsuche/actions/runs/52213192551/job/161462646331", List.of());
        verify(markdown, path, "https://github.com/carstenartur/Regelsuche/actions/runs/52213192551/job/161462646332", List.of());
        assertThrows(AssertionError.class, () -> verify(
            markdown.replace(mainRun + ")", "https://example.invalid/)"),
            path, mainRun, List.of()));
    }

    @Test
    void rejectsDeletedDisclosureAndMissingOrWrongLink() {
        String text = AI_EN + ". [Policy](docs/ai-use.md)";
        verify(text, "fixture", POLICY, List.of(AI_EN));
        assertThrows(AssertionError.class, () ->
            verify("[Policy](docs/ai-use.md)", "fixture", POLICY, List.of(AI_EN)));
        assertThrows(AssertionError.class, () ->
            verify(AI_EN, "fixture", POLICY, List.of(AI_EN)));
        assertThrows(AssertionError.class, () ->
            verify(text.replace("docs/ai-use.md", "docs/README.md"),
                "fixture", POLICY, List.of(AI_EN)));
    }

    @Test
    void codeFencesAndUnlinkedTextDoNotSatisfyTheContract() {
        String link = "[Policy](docs/ai-use.md)";
        String fence = "\u0060\u0060\u0060\n";
        assertThrows(AssertionError.class, () ->
            verify(AI_EN + "\n\n" + fence + link + "\n" + fence,
                "fixture", POLICY, List.of(AI_EN)));
        assertThrows(AssertionError.class, () ->
            verify(link + "\n\n" + fence + AI_EN + "\n" + fence,
                "fixture", POLICY, List.of(AI_EN)));
        assertThrows(AssertionError.class, () ->
            verify(AI_EN + " docs/ai-use.md", "fixture", POLICY, List.of(AI_EN)));
    }

    private static void verifyFile(Path root, String file, String link,
            List<String> requiredText) throws IOException {
        verify(Files.readString(root.resolve(file)), file, link, requiredText);
        if (!link.startsWith("https://")) {
            Path target = root.resolve(file).getParent().resolve(link).normalize();
            assertTrue(target.equals(root.resolve(POLICY)),
                () -> file + " does not link to the central policy");
            assertTrue(Files.isRegularFile(target), () -> "Missing " + target);
        }
    }

    private static void verify(String markdown, String file, String link,
            List<String> requiredText) {
        StringBuilder prose = new StringBuilder();
        List<String> destinations = new ArrayList<>();
        Parser.builder().build().parse(markdown).accept(new AbstractVisitor() {
            @Override
            public void visit(Text text) {
                prose.append(text.getLiteral()).append(' ');
            }

            @Override
            public void visit(Link node) {
                destinations.add(node.getDestination());
                visitChildren(node);
            }
        });
        String normalized = prose.toString().replaceAll("\\s+", " ");
        for (String required : requiredText) {
            assertTrue(normalized.contains(required),
                () -> file + " missing disclosure: " + required);
        }
        assertTrue(destinations.contains(link),
            () -> file + " missing policy or provenance link: " + link);
    }
}
