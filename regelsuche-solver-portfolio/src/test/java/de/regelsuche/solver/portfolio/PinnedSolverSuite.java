package de.regelsuche.solver.portfolio;

import java.io.PrintWriter;

import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;

/** Require every backend test to execute in the offline Maven reproduction image. */
public final class PinnedSolverSuite {
    private PinnedSolverSuite() {}

    public static void main(String[] args) {
        var request = LauncherDiscoveryRequestBuilder.request()
            .selectors(DiscoverySelectors.selectClass(Z3SmtSolverBackendTest.class)).build();
        var listener = new SummaryGeneratingListener();
        LauncherFactory.create().execute(request, listener);
        var summary = listener.getSummary();
        var output = new PrintWriter(System.out, true);
        summary.printTo(output);
        summary.printFailuresTo(output);
        if (summary.getTestsFoundCount() == 0 || summary.getTotalFailureCount() != 0
                || summary.getTestsSucceededCount() != summary.getTestsFoundCount()) {
            throw new IllegalStateException("Pinned Z3 tests failed, were skipped or did not run");
        }
    }
}
