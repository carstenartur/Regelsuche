import java.nio.file.Files;
import java.nio.file.Path;

public class Pair {
    public static void main(String[] args) throws Exception {
        int position = 0;
        for (String file : args) for (String line : Files.readAllLines(Path.of(file))) {
            var fields = line.split("\t");
            for (int j = 0; j < 2; j++) {
                String arm = ((position + j) % 2 == 0) ? "early" : "extended";
                System.out.print(arm + "\t" + fields[0] + "\t");
                Compare.main(new String[]{fields[1],fields[2],arm});
                if (System.out.checkError()) throw new java.io.IOException("Output failed");
            }
            position++;
        }
    }
}
