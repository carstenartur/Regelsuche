package de.regelsuche.retention;

import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class RetainedOperationTest {
    @Test void producedValueRemainsObservableWhenItsOwnDebitFails() {
        class Sink implements RetainedOperation.Sink {
            RetainedOperation scope;
            boolean failCharge;
            long observedCharacters;
            final ArithmeticException original = new ArithmeticException("produced value charge failure");
            @Override public void executionWork(long units) {
                if (failCharge && units == 1) { failCharge = false; throw original; }
            }
            @Override public void validationWork(long units) { }
            @Override public void checkpoint() {
                observedCharacters = Math.max(observedCharacters, RetainedGraph.measure(scope).retained().characters());
            }
            @Override public void retainedReferences(RetainedGraph.Visitor visitor) { }
        }
        var sink = new Sink();
        try (var scope = RetainedOperation.open(sink)) {
            sink.scope = scope;
            var outer = RetainedOperation.retain("outer");
            try (outer) {
                var produced = new char[64];
                sink.failCharge = true;
                assertSame(sink.original, assertThrows(ArithmeticException.class,
                    () -> RetainedOperation.produced(produced)));
                assertEquals(69, sink.observedCharacters,
                    "the actual produced buffer and existing outer value overlap on failure");
                assertEquals(5, RetainedGraph.measure(scope).retained().characters());
                assertSame(produced, RetainedOperation.produced(produced),
                    "a subsequent handoff uses the restored enclosing observation");
            }
        }
        assertEquals(0, RetainedGraph.measure(sink.scope).retained().characters());
    }

    @Test void failedFrameAcquisitionStillObservesTheActualValuesAndRestoresItsOwner() {
        class Sink implements RetainedOperation.Sink {
            RetainedOperation scope;
            boolean failCharge;
            long observedCharacters;
            final ArithmeticException original = new ArithmeticException("acquisition charge failure");
            @Override public void executionWork(long units) {
                if (failCharge && units == 2) { failCharge = false; throw original; }
            }
            @Override public void validationWork(long units) { }
            @Override public void checkpoint() {
                observedCharacters = Math.max(observedCharacters, RetainedGraph.measure(scope).retained().characters());
            }
            @Override public void retainedReferences(RetainedGraph.Visitor visitor) { }
        }
        var sink = new Sink();
        try (var scope = RetainedOperation.open(sink)) {
            sink.scope = scope;
            var outer = RetainedOperation.retain("outer");
            try (outer) {
                var numerator = new java.math.BigDecimal("123.45");
                var denominator = new java.math.BigDecimal("67.89");
                sink.failCharge = true;
                assertSame(sink.original, assertThrows(ArithmeticException.class,
                    () -> RetainedOperation.retain(numerator, denominator)));
                assertTrue(sink.observedCharacters >= 16,
                    "outer text and both actual allocated decimal operands overlap before cleanup");
                assertEquals(5, RetainedGraph.measure(scope).retained().characters(),
                    "the failed inner frame releases its values and restores the live outer frame");
            }
        }
        assertEquals(0, RetainedGraph.measure(sink.scope).retained().characters());
    }

    @Test void explicitArrayVarargsRetainsTheLiveMutableBuffer() {
        // NativeMoveProof hands a String[] through Object... to observe two
        // slots populated after the frame opens, without copying or wrapping it.
        var values = new String[2];
        try (var scope = RetainedOperation.open(new FailingCharge(Integer.MAX_VALUE))) {
            try (var frame = RetainedOperation.retain((Object[]) values)) {
                var references = new java.util.ArrayList<Object>();
                frame.retainedReferences(new RetainedGraph.Visitor() {
                    @Override public void reference(Object value) { references.add(value); }
                    @Override public void requireExact(Object value, Class<?> auditedType) {
                        throw new AssertionError("frame does not request exact-type traversal");
                    }
                });
                assertEquals(3, references.size());
                assertSame(values, references.get(2),
                    "Object... must retain the original array without an extra wrapper");
                assertEquals(0, RetainedGraph.measure(scope).retained().characters());
                values[0] = "source";
                values[1] = "target";
                assertEquals(12, RetainedGraph.measure(scope).retained().characters(),
                    "the retained frame must observe both late-filled values");
            }
            assertEquals(0, RetainedGraph.measure(scope).retained().characters(),
                "closing the frame must release the mutable buffer");
        }
    }

    private static final class FailingCharge implements RetainedOperation.Sink {
        final int throwAt;
        int calls;
        FailingCharge(int throwAt){this.throwAt=throwAt;}
        @Override public void executionWork(long units){if(++calls==throwAt)throw new ArithmeticException("test charge overflow");}
        @Override public void validationWork(long units){}
        @Override public void checkpoint(){}
        @Override public void retainedReferences(RetainedGraph.Visitor visitor){}
    }
    private static final class GraphSink implements RetainedOperation.Sink {
        private final de.regelsuche.ast.Expr graph=new de.regelsuche.ast.VariableExpr("retained");
        private long work;
        @Override public void executionWork(long units){work+=units;}
        @Override public void validationWork(long units){}
        @Override public void checkpoint(){}
        @Override public void retainedReferences(RetainedGraph.Visitor visitor){visitor.reference(graph);}
    }
    @Test void closedHandlesReleaseTheGraphsOfTheirFormerOwners() {
        var sink=new GraphSink();
        var scope=RetainedOperation.open(sink);
        var outer=RetainedOperation.retain(new de.regelsuche.ast.VariableExpr("outer"));
        var inner=RetainedOperation.retain(new de.regelsuche.ast.VariableExpr("inner"));
        assertEquals(3,RetainedGraph.measure(inner).retained().nodes());
        inner.close();outer.close();scope.close();
        assertEquals(16,sink.work);
        assertEquals(0,RetainedGraph.measure(inner).retained().nodes(),"closed frame must release prior frame and scope");
        assertEquals(0,RetainedGraph.measure(scope).retained().nodes(),"closed scope must release its sink");
    }
    private static void isolated(Runnable check) throws InterruptedException {
        var failure=new AtomicReference<Throwable>();
        var thread=new Thread(()->{try{check.run();}catch(Throwable thrown){failure.set(thrown);}});
        thread.start();thread.join();
        if(failure.get()!=null)throw new AssertionError("isolated native scope",failure.get());
    }
    @Test void failedOpeningChargeCannotLeakAnUnreturnedThreadLocalScope() throws InterruptedException {
        isolated(()->{
            var sink=new FailingCharge(1);
            assertThrows(ArithmeticException.class,()->RetainedOperation.open(sink));
            RetainedOperation.work(1);
            assertEquals(1,sink.calls,"failed acquisition must restore the previous observation");
        });
    }
    @Test void failedFrameChargeCannotLeaveAnUnreturnedFrameInItsOwner() throws InterruptedException {
        isolated(()->{
            var sink=new FailingCharge(2);
            var scope=RetainedOperation.open(sink);
            assertThrows(ArithmeticException.class,()->RetainedOperation.retain("temporary"));
            assertDoesNotThrow(scope::close,"owner must remain closable after failed frame acquisition");
            int finished=sink.calls;RetainedOperation.work(1);assertEquals(finished,sink.calls);
        });
    }

    @Test void ownerIsTheCurrentThreadsLexicalChain() throws InterruptedException {
        try (var outer = RetainedOperation.open(new GraphSink());
             var frame = RetainedOperation.retain("outer")) {
            isolated(() -> {
                var other = RetainedOperation.open(new GraphSink());
                try (other) {
                    assertThrows(IllegalStateException.class, frame::close);
                    assertThrows(IllegalStateException.class, outer::close);
                }
            });
            assertThrows(IllegalStateException.class, outer::close);
            var nested = RetainedOperation.open(new GraphSink());
            try (nested) {
                // A frame belongs to its operation even when another operation is current.
                assertDoesNotThrow(frame::close);
                assertThrows(IllegalStateException.class, outer::close);
            }
        }
        assertFalse(RetainedOperation.isObserved());
    }
}
