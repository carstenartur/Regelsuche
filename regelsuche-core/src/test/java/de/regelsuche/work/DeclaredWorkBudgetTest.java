package de.regelsuche.work;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeclaredWorkBudgetTest {
    private static DeclaredWorkBudget budget(long maximum) {
        return new DeclaredWorkBudget("independent-two-stage-example/v1", List.of("prepare", "proof", "export"), maximum);
    }

    @Test void sevenUnitsPermitThreePlusFourAndSixStopBeforeTheFourUnitOperation() {
        var exact = budget(7).open();
        exact.charge("prepare", 3);
        exact.before("proof").accept(4);
        assertEquals(7, exact.finish().totalUnits().orElseThrow());

        var shortRun = budget(6).open();
        shortRun.charge("prepare", 3);
        boolean[] performed = {false};
        var refusal = assertThrows(DeclaredWorkBudget.Exhausted.class, () -> {
            shortRun.before("proof").accept(4);
            performed[0] = true;
        });
        assertFalse(performed[0]);
        assertEquals(new DeclaredWorkBudget.DeniedCharge("proof", 4, 3), refusal.deniedCharge());
        assertThrows(DeclaredWorkBudget.Exhausted.class, () -> shortRun.charge("export", 0));
        var receipt = shortRun.finish();
        assertEquals(DeclaredWorkBudget.Status.BUDGET_EXHAUSTED, receipt.status());
        assertEquals(3, receipt.totalUnits().orElseThrow());
        assertEquals(DeclaredWorkBudget.Coverage.NOT_REACHED, receipt.measurements().getLast().coverage());
    }

    @Test void zeroAllowanceStopsBeforeAnyPositiveWork() {
        var ledger = budget(0).open();
        assertThrows(DeclaredWorkBudget.Exhausted.class, () -> ledger.charge("prepare", 1));
        var receipt = ledger.finish();
        assertEquals(0, receipt.observedUnits());
        assertEquals(0, receipt.deniedCharge().remainingUnits());
        assertEquals(DeclaredWorkBudget.Coverage.MEASURED, receipt.measurements().getFirst().coverage());
        assertEquals(DeclaredWorkBudget.Coverage.NOT_REACHED, receipt.measurements().get(1).coverage());
    }

    @Test void equalRefusalValuesDoNotConfuseIndependentBudgetOwners() {
        var first = budget(0).open();
        var second = budget(0).open();
        var own = assertThrows(DeclaredWorkBudget.Exhausted.class, () -> first.charge("prepare", 1));
        var foreign = assertThrows(DeclaredWorkBudget.Exhausted.class, () -> second.charge("prepare", 1));
        assertEquals(own.deniedCharge(), foreign.deniedCharge());
        assertTrue(first.owns(own));
        assertFalse(first.owns(foreign));
        assertTrue(second.owns(foreign));
    }

    @Test void missingMeasuredZeroAndUnreachedSurviveARecordRoundTrip() throws Exception {
        var ledger = budget(7).open();
        ledger.charge("prepare", 0);
        ledger.notMeasured("proof", "independent checker did not expose work");
        var receipt = ledger.finish();
        assertEquals(DeclaredWorkBudget.Status.MEASUREMENT_UNAVAILABLE, receipt.status());
        assertTrue(receipt.totalUnits().isEmpty());
        assertEquals(0, receipt.observedUnits());
        assertEquals(List.of(DeclaredWorkBudget.Coverage.MEASURED, DeclaredWorkBudget.Coverage.NOT_MEASURED,
            DeclaredWorkBudget.Coverage.NOT_REACHED), receipt.measurements().stream().map(DeclaredWorkBudget.Measurement::coverage).toList());
        var json = JsonMapper.builder().build();
        assertEquals(receipt, json.readValue(json.writeValueAsBytes(receipt), DeclaredWorkBudget.Receipt.class));
        assertThrows(IllegalArgumentException.class, () -> new DeclaredWorkBudget.Receipt(receipt.schema(), receipt.budget(),
            receipt.measurements(), DeclaredWorkBudget.Status.COMPLETED, null));
    }

    @Test void modelInventoryAndAllowanceAreBoundWithoutReusingHistoricalScalarFormulas() {
        var first = budget(7);
        assertNotEquals(first.contentHash(), budget(8).contentHash());
        assertNotEquals(first.contentHash(), new DeclaredWorkBudget("independent-two-stage-example/v2", first.phases(), 7).contentHash());
        assertNotEquals(first.contentHash(), new DeclaredWorkBudget(first.modelRevision(), List.of("proof", "prepare", "export"), 7).contentHash());
        assertThrows(IllegalArgumentException.class, () -> new DeclaredWorkBudget("unknown/v2", first.modelRevision(), first.phases(), 7));
        var ledger = first.open();
        ledger.charge("prepare", 3);
        var receipt = ledger.finish();
        assertThrows(IllegalArgumentException.class, () -> new DeclaredWorkBudget.Receipt("unknown/v2", first,
            receipt.measurements(), receipt.status(), null));
        assertThrows(IllegalArgumentException.class, () -> new DeclaredWorkBudget.Receipt(receipt.schema(), first,
            receipt.measurements().reversed(), receipt.status(), null));
        assertEquals(receipt.contentHash(), new DeclaredWorkBudget.Receipt(receipt.schema(), first,
            receipt.measurements(), receipt.status(), null).contentHash());
        assertThrows(IllegalArgumentException.class, () -> new DeclaredWorkBudget.Measurement("proof",
            DeclaredWorkBudget.Coverage.NOT_MEASURED, null, "\uD800"));
    }

    @Test void largeChargesCannotOverflowOrInventConsumedRemainders() {
        var ledger = budget(Long.MAX_VALUE).open();
        ledger.charge("prepare", Long.MAX_VALUE - 2);
        assertThrows(DeclaredWorkBudget.Exhausted.class, () -> ledger.charge("proof", 3));
        var receipt = ledger.finish();
        assertEquals(Long.MAX_VALUE - 2, receipt.observedUnits());
        assertEquals(2, receipt.deniedCharge().remainingUnits());
        assertThrows(IllegalArgumentException.class, () -> new DeclaredWorkBudget.Receipt(receipt.schema(), receipt.budget(),
            receipt.measurements(), receipt.status(), new DeclaredWorkBudget.DeniedCharge("proof", 3, 1)));
    }

    @Test void unavailableOrPublishedMeasurementsCannotBeOverwritten() {
        var ledger = budget(7).open();
        assertThrows(IllegalArgumentException.class, () -> ledger.charge("undeclared", 1));
        ledger.charge("prepare", 1);
        assertThrows(IllegalStateException.class, () -> ledger.notMeasured("prepare", "erase"));
        ledger.notMeasured("proof", "not instrumented");
        assertThrows(IllegalArgumentException.class, () -> ledger.charge("proof", 1));
        ledger.finish();
        assertThrows(IllegalStateException.class, () -> ledger.charge("export", 1));
        assertThrows(IllegalStateException.class, ledger::finish);
    }
}
