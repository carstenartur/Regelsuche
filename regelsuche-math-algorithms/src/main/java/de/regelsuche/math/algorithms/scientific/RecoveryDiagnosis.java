package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Post-evaluation only. Classifies evidence, not a causal proof of search failure. */
public final class RecoveryDiagnosis {
    private RecoveryDiagnosis() {}
    public enum Category {
        SYMBOLIC_IDENTITY, CONDITIONAL_IDENTITY, OFFSET_OR_SCALE, COUNTEREXAMPLE,
        NUMERIC_ONLY, SPARSE_SUPPORT, NOISY_RESIDUAL, TRAIN_ONLY, MISSING_AXIS, MISSING_OPERATOR, CONSTANT_MODEL, RESIDUAL
    }
    public record Evidence(Category category,int distinctRows,int constantAxes) {}
    private static java.util.Set<String> tokens(String text,String pattern) {
        var result=new HashSet<String>();
        var matcher=java.util.regex.Pattern.compile(pattern).matcher(text);
        while(matcher.find())result.add(matcher.group());
        return result;
    }
    private static Category structural(String reference,String model) {
        var axes=tokens(model,"x_[0-9]+");
        if(axes.isEmpty())return Category.CONSTANT_MODEL;
        if(!axes.containsAll(tokens(reference,"x_[0-9]+")))return Category.MISSING_AXIS;
        String functions="[a-zA-Z]+(?=\\()";
        if(!tokens(model,functions).containsAll(tokens(reference,functions)))return Category.MISSING_OPERATOR;
        return Category.RESIDUAL;
    }
    public static Evidence classify(double[][] x,boolean noisy,boolean numeric,boolean fitted,String audit,String reference,String model) {
        var unique=new HashSet<List<Double>>();
        for(var row:x)unique.add(Arrays.stream(row).boxed().toList());
        int constant=0;
        for(int j=0;j<x[0].length;j++) {
            int k=j;
            if(Arrays.stream(x).allMatch(row->row[k]==x[0][k]))constant++;
        }
        Category category=switch(audit) {
            case "real-identical" -> Category.SYMBOLIC_IDENTITY;
            case "conditional-identical" -> Category.CONDITIONAL_IDENTITY;
            case "real-offset","conditional-offset","real-scale","conditional-scale" -> Category.OFFSET_OR_SCALE;
            case "counterexample" -> Category.COUNTEREXAMPLE;
            case "-" -> numeric?Category.NUMERIC_ONLY:
                unique.size()<=x[0].length+2 || constant>0?Category.SPARSE_SUPPORT:
                fitted?Category.TRAIN_ONLY:noisy?Category.NOISY_RESIDUAL:structural(reference,model);
            default -> throw new IllegalArgumentException(audit);
        };
        return new Evidence(category,unique.size(),constant);
    }
}
