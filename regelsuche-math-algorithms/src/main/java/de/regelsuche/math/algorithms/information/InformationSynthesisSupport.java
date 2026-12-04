package de.regelsuche.math.algorithms.information;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.information.FiniteInformation.Source;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Request;

/** Retained source/proof accounting and exact request binding, without search or ranking logic. */
final class InformationSynthesisSupport {
    private InformationSynthesisSupport() {}

    static long proofCells(Source source, int count) {
        return (long) count * (source.probabilities().size() + FiniteInformation.jointCells(source) + 8L);
    }

    static boolean sameRequest(Request expected, Request supplied, CertificateWork work) {
        work.check(expected.epsilon());
        work.check(supplied.epsilon());
        if (expected == supplied) return true;
        var a = expected.source();
        var b = supplied.source();
        work.cells(a.cells() + b.cells());
        if (expected.observations() != supplied.observations()
                || expected.logarithmTerms() != supplied.logarithmTerms()
                || !expected.epsilon().equals(supplied.epsilon())
                || a.probabilities().size() != b.probabilities().size()
                || a.channel().getFirst().size() != b.channel().getFirst().size()) return false;
        for (int x = 0; x < a.probabilities().size(); x++) {
            if (!work.check(a.probabilities().get(x)).equals(work.check(b.probabilities().get(x)))) return false;
            for (int y = 0; y < a.channel().get(x).size(); y++) {
                if (!work.check(a.channel().get(x).get(y)).equals(work.check(b.channel().get(x).get(y)))) return false;
            }
        }
        return true;
    }
}
