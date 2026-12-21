import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

public class Batch {
    public static void main(String[] args) throws Exception {
        var in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String line;
        while ((line = in.readLine()) != null) {
            var fields = line.split("\t");
            System.out.print(fields[0]+"\t");
            if (System.out.checkError()) throw new IOException("Unable to write case identifier");
            try (var data = new DataInputStream(new FileInputStream(fields[1]))) {
                data.readInt();
                if (data.readInt() > 8) {
                    System.out.println("UNSUPPORTED_WIDTH\t-\tfalse\tInfinity\t0\t0\t0\t-");
                    continue;
                }
            }
            Compare.main(new String[]{fields[1],fields[2],args[0]});
            if (System.out.checkError()) throw new IOException("Unable to write fit");
        }
    }
}
