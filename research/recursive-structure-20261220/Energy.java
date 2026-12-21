package de.regelsuche.math.algorithms.scientific;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class Energy {
    public static void main(String[] args) throws Exception {
        var in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String line;
        while ((line = in.readLine()) != null) {
            var fields = line.split("\t");
            var train = Methods.Data.read(fields[1]);
            if (train.x()[0].length > 8) continue;
            var fit = ValidationDesign.split(train.x())[0];
            double max = Arrays.stream(fit).mapToDouble(i -> Math.abs(train.y()[i])).max().orElseThrow();
            System.out.println(fields[0]+"\t"+max+"\t"+(max < Math.sqrt(Double.MIN_NORMAL)));
        }
    }
}
