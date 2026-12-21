import java.io.IOException;

public class Individual {
    public static void main(String[] args) throws IOException {
        var in = new java.io.BufferedReader(new java.io.InputStreamReader(System.in, java.nio.charset.StandardCharsets.UTF_8));
        String line;
        while ((line = in.readLine()) != null) {
            var fields = line.split("\t");
            System.out.print(fields[0]+"\t"+fields[3]+"\t");
            Compare.main(new String[]{fields[1], fields[2], fields[3]});
        }
    }

}
