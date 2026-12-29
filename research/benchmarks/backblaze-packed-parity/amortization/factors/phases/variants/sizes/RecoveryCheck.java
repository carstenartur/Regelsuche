import com.backblaze.erasure.ReedSolomon;
import java.util.Arrays;
import java.util.Random;

/** Verify the introductory example outside JMH, including mixed data/parity losses. */
public class RecoveryCheck {
    public static void main(String[] args) {
        var codec = ReedSolomon.create(17, 3);
        var expected = new byte[20][4096];
        var random = new Random(93217);
        for (int i = 0; i < 17; i++) random.nextBytes(expected[i]);
        codec.encodeParity(expected, 0, 4096);
        int checked = 0;
        for (int a = 0; a < 18; a++) {
            for (int b = a + 1; b < 19; b++) {
                for (int c = b + 1; c < 20; c++) {
                    var data = Arrays.stream(expected).map(byte[]::clone).toArray(byte[][]::new);
                    var present = new boolean[20];
                    Arrays.fill(present, true);
                    for (int missing : new int[]{a, b, c}) {
                        Arrays.fill(data[missing], (byte) 0);
                        present[missing] = false;
                    }
                    codec.decodeMissing(data, present, 0, 4096);
                    if (!Arrays.deepEquals(data, expected)) throw new AssertionError(Arrays.toString(present));
                    checked++;
                }
            }
        }
        if (checked != 1140) throw new AssertionError(checked);
        System.out.println("Recovered " + checked + " triples.");
    }
}
