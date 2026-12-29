package benchmark;

public class Check {
    public static void main(String[] args) {
        PatternCost test = new PatternCost();
        for (int n : new int[]{1, 10, 100}) {
            test.calls = n;
            int expected = (n + 1) / 2;
            if (test.compileEachTime() != expected || test.compileOncePerBatch() != expected) {
                throw new AssertionError(n);
            }
            System.out.printf("Verified %d hits for %d calls%n", expected, n);
        }
    }
}
