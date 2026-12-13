import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Fixed evidence producers only. This launcher neither discovers nor reruns a test suite. */
final class EvidenceReplay {
    private static final Map<String, List<String>> PRODUCERS = Map.of(
        "app", List.of(
            "de.regelsuche.docs.HiddenRulePilotCampaignTest#emitsStableTwentyCaseEvidenceWithAggregateRatesAndFailureTaxonomy",
            "de.regelsuche.docs.HiddenRulePilotCampaignTest#productionRuntimeContainsNoHiddenManifestIdentifiersOrTemplates",
            "de.regelsuche.docs.HiddenRuleComparisonTest#comparesBothSchedulersOnTheCompleteOpaqueCorpus"),
        "regelsuche-experiments", List.of(
            "de.regelsuche.benchmark.PreparationAblationTest#runsAllFourProfilesOnTheFrozenPublicPanelAndRetainsEveryAttempt",
            "de.regelsuche.benchmark.PreparationGuardPanelTest#allFamiliesKeepFalseAndUnprovedPremisesSeparateFromAuthorizedApplications",
            "de.regelsuche.benchmark.PreparationStageAttributionTest#attributesBoundedWorkAndApplicationsAfterFreezingBothPublicPanels"),
        "regelsuche-release", List.of(
            "de.regelsuche.release.TrackFQualificationComparisonTest#reproducesQualificationOfTheRuleFromAllCompletedLineages"));

    public static void main(String[] args) throws Throwable {
        if (args.length != 2 || !PRODUCERS.containsKey(args[1]))
            throw new IllegalArgumentException("expected source-root and a registered evidence module");
        Path root = Path.of(args[0]).toRealPath();
        if (!Path.of("").toRealPath().equals(root.resolve(args[1])))
            throw new IllegalArgumentException("evidence producer must run in its producing Maven module");
        System.setProperty("regelsuche.repositoryRoot", root.toString());
        System.setProperty("regelsuche.maven.reactor", "true");
        System.setProperty("regelsuche.hiddenRulePilot.outputDirectory", root.resolve("app/target/reports/hidden-rule-pilot").toString());
        for (String producer : PRODUCERS.get(args[1])) {
            String[] parts = producer.split("#", 2);
            Class<?> type = Class.forName(parts[0]);
            var constructor = type.getDeclaredConstructor();
            var method = type.getDeclaredMethod(parts[1]);
            constructor.setAccessible(true);
            method.setAccessible(true);
            try {
                method.invoke(constructor.newInstance());
            } catch (InvocationTargetException failure) {
                throw failure.getCause();
            }
            System.out.println("mavenEvidenceProducer=" + producer);
        }
    }
}
