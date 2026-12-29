import com.backblaze.erasure.*;
import de.regelsuche.math.algorithms.iteration.PackedParityPlan;
import de.regelsuche.math.algorithms.iteration.TableXorPacking;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public final class CheckDiscovery {
    private static final String METHOD = "codeSomeShards";
    private static int cases;
    private static int recoveries;

    private static void check(boolean ok, String detail) {
        if (!ok) throw new AssertionError(detail);
    }

    public static void main(String[] args) throws IOException {
        int found = 0;
        var orders = new HashSet<Object>();
        for (CodingLoop loop : CodingLoop.ALL_CODING_LOOPS) {
            String name = loop.getClass().getSimpleName();
            String source = Files.readString(Path.of(args[0], name + ".java"));
            var result = LoopReader.read(source, METHOD);
            // Names appear only in the test oracle and file selector.
            check(result.isPresent() == name.contains("Table"), name + " " + result);
            if (result.isEmpty()) {
                System.out.println(name + " skipped");
                continue;
            }
            var m = result.orElseThrow();
            orders.add(m.source().order());
            found++;
            var c = Discovery.propose(m, 17, 3, 17408).orElseThrow();
            System.out.printf("%s %s transposed=%s offsets=%s merge=%s fold=%s probes=%d lookups=%d->%d%n",
                    name, m.source().order(), m.transposed(), c.proof().shifts(), c.merge(), c.fold(), c.probes(),
                    c.originalReads(), c.candidateReads());
            check(c.proof().shifts().equals(List.of(0,8,16)), "unexpected positions");
            check(Discovery.propose(m,17,3,17407).isEmpty(), "payload budget");
            check(Discovery.propose(m,17,1,99999).isEmpty(), "no benefit");
            check(Discovery.propose(m,17,5,99999).isEmpty(), "overflow");
            var invalid = new TableXorPacking.Plan(m.source(), List.of(0,7,16), c.proof().guards());
            check(!TableXorPacking.verify(m.source(), invalid), "overlap");
            for (int k : new int[]{2,3,4}) {
                int n = k == 3 ? 17 : 10;
                var candidate = Discovery.propose(m,n,k,65536).orElseThrow();
                compare(loop, candidate, n, k);
            }
            mutations(source, m);
        }
        check(found == 6 && orders.size() == 6 && CodingLoop.ALL_CODING_LOOPS.length == 12, "coverage");
        System.out.printf("recognized=%d skipped=%d windowComparisons=%d recoveryChecks=%d%n",
                found, CodingLoop.ALL_CODING_LOOPS.length - found, cases, recoveries);
    }

    private static void mutations(String source, LoopReader.Match match) throws IOException {
        String rename = source.replace("iInput","column").replace("iOutput","row")
                .replace("iByte","position").replace("inputs","sourceBytes")
                .replace(METHOD,"compute").replace("0xFF","255");
        check(LoopReader.read(rename,"compute").orElseThrow().equals(match), "renamed variables");
        for (String mutant : List.of(source.replace("^=", "|="), source.replace("0xFF","0x7F"),
                source.replace("iByte++","iByte--"),source.replace("< inputCount", "<= inputCount"),
                source.replace("offset + byteCount", "byteCount"),
                source.replace("matrixRows[iOutput]", "matrixRows[0]"),
                source.replace("inputs[iInput]", "inputs[0]"))) {
            check(!mutant.equals(source) && LoopReader.read(mutant,METHOD).isEmpty(), "mutation accepted");
        }
    }

    private static byte[][] randomRows(Random r, int n, int size) {
        byte[][] a = new byte[n][size];
        for (var b : a) r.nextBytes(b);
        return a;
    }

    private static byte[][] copy(byte[][] a) {
        return Arrays.stream(a).map(byte[]::clone).toArray(byte[][]::new);
    }

    private static void compare(CodingLoop loop, Discovery.Candidate candidate, int n, int k) {
        var random = new Random(1785L + n + k);
        byte[][] matrix = randomRows(random,k,n);
        var data = randomRows(random,n,4112);
        for (var row : data) for (int x = 0; x < 256; x++) row[x] = (byte) x;
        byte[][] products = Galois.MULTIPLICATION_TABLE;
        int[][] words = candidate.build(products,matrix,n);
        var sdkPlan = PackedParityPlan.prepare(products,matrix,n,k).orElseThrow();
        for (int length : new int[]{0,1,7,255,256,511,512,513,4096}) {
            for (int start : new int[]{0,5}) {
                var expected = randomRows(random,k,4112);
                var actual = copy(expected);
                var sdk = copy(expected);
                loop.codeSomeShards(matrix,data,n,expected,k,start,length);
                candidate.run(words,data,actual,start,length);
                check(sdkPlan.encode(data,sdk,start,length), "SDK declined valid window");
                check(Arrays.deepEquals(expected,actual) && Arrays.deepEquals(expected,sdk), "window");
                cases++;
            }
        }
        // Commutative field multiplication would conceal swapped lookup indices.
        var asymmetric = randomRows(random,256,256);
        var trial = candidate.build(asymmetric,matrix,n);
        for (int i = 0; i < n; i++) for (int x = 0; x < 256; x++) for (int o = 0; o < k; o++) {
            int coeff = matrix[o][i] & 255;
            byte expected = candidate.match().transposed() ? asymmetric[x][coeff] : asymmetric[coeff][x];
            check(expected == (byte)(trial[i][x] >>> (8*o)), "orientation");
        }
        check(candidate.match().transposed() == (loop instanceof InputByteOutputTableCodingLoop),
                "source orientation");
        var shards = randomRows(random,n+k,1024);
        var reference = copy(shards);
        var codec = new ReedSolomon(n,k,loop);
        codec.encodeParity(reference,0,1024);
        var derived = new ReedSolomon(n,k,new CodingLoopBase() {
            @Override public void codeSomeShards(byte[][] rows, byte[][] inputs, int inputCount,
                    byte[][] outputs, int outputCount, int offset, int byteCount) {
                check(inputCount == n && outputCount == k, "geometry");
                candidate.run(candidate.build(products,rows,n),inputs,outputs,offset,byteCount);
            }
        });
        derived.encodeParity(shards,0,1024);
        check(Arrays.deepEquals(reference,shards), "codec parity");
        var present = new boolean[n+k];
        Arrays.fill(present,true);
        for (int j = 0; j < k; j++) {
            int missing = j == 0 ? n : j-1;
            present[missing] = false;
            Arrays.fill(shards[missing],(byte)0);
        }
        codec.decodeMissing(shards,present,0,1024);
        check(Arrays.deepEquals(reference,shards), "upstream recovery");
        recoveries++;
    }
}
