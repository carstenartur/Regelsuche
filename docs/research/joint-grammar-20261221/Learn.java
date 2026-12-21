import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

/** Separate training process. No evaluation case is consulted to build the prior. */
public class Learn {
    static EquationCandidateContext context(String path) throws Exception {
        var data=Compare.read(path);
        return new EquationCandidateContext(data.x(),data.y(),List.of(),EquationCandidateBudget.standard());
    }
    public static void main(String[] args) throws Exception {
        var base=new JointBlockCandidates();
        try (var files=Files.list(Path.of("learn"))) {
            for (var file:files.filter(p->p.toString().endsWith(".train")).sorted().toList()) {
                var key=file.getFileName().toString().replace(".train","");
                var rule=base.learn(context(file.toString()),context("learn/"+key+".external"));
                rule.ifPresent(r->System.out.println(key+"\t"+r.u()+"\t"+r.v()+"\t"+r.s()+"\t"+r.t()));
            }
        }
    }
    static JointBlockCandidates.Transform op(String name) { return JointBlockCandidates.Transform.valueOf(name); }
    static JointBlockCandidates load() throws java.io.IOException {
        var rules=new LinkedHashMap<String,JointBlockCandidates.Rule>();
        for (var line:Files.readAllLines(Path.of("rules.tsv"),StandardCharsets.UTF_8)) {
            var r=line.split("\t");
            rules.put(r[0],new JointBlockCandidates.Rule(op(r[1]),op(r[2]),op(r[3]),op(r[4])));
        }
        return new JointBlockCandidates(rules);
    }
}
