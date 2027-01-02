package de.regelsuche.math.algorithms.scientific;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;

/** Versioned, bounded checkpoints for trusted local files. CRC detects accidental damage only. */
record ScriptState(double[][] x, TransferLibrary library, Map<String,Object> values, int position, long spent, int iteration, SearchScript.Evidence evidence) {
    private static final int MAGIC = 0x52534301;
    private static final int LIMIT = 32 * 1024 * 1024;

    private static int checksum(byte[] bytes, int length) {
        var crc = new CRC32();
        crc.update(bytes, 0, length);
        return (int) crc.getValue();
    }

    private static String instruction(SearchScript.Instruction i) {
        return i.line() + "|" + i.target() + "|" + i.command() + "|" + String.join(" ", i.inputs())
                + "|" + i.milliseconds() + "|" + i.type() + "|" + i.dataset();
    }

    static byte[] encode(SearchSession.Checkpoint s) throws IOException {
        var buf = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(buf)) {
            out.writeInt(s.evidence == null && s.x.length > 0 ? MAGIC : MAGIC + 1);
            out.writeLong(s.budget);
            out.writeLong(s.spent);
            out.writeInt(s.prefix.size());
            out.writeUTF(s.library.serialize());
            out.writeInt(s.x.length);
            out.writeInt(s.x.length == 0 ? 0 : s.x[0].length);
            for (double[] row : s.x) vector(out, row);
            if (s.x.length > 0) vector(out, (double[]) s.values.get("data"));
            if (s.evidence != null) {
                vector(out, s.evidence.radii);
                out.writeInt(s.evidence.probes.length);
                for (var row : s.evidence.probes) vector(out, row);
                vector(out, s.evidence.uncertainty);
            }
            var graphs = new ScriptGraphs.Writer(out);
            var ids = new IdentityHashMap<TermSearch.Basis,Integer>();
            var expired = expired(s.prefix);
            for (var i : s.prefix) {
                out.writeUTF(instruction(i));
                if (i.target().isEmpty() || expired.contains(i)) continue;
                switch (s.values.get(i.target())) {
                    case ScientificFormula f -> {
                        if (i.command().equals("add")) graphs.addition(f);
                        else graphs.formula(f);
                    }
                    case double[] v -> vector(out, v);
                    case Double d -> out.writeDouble(d);
                    case SearchScript.Series series -> {
                        for (var coefficient : series.coefficients()) out.writeUTF(coefficient.toString());
                    }
                    case FormulaValidation.Report report -> writeReport(out, graphs, report);
                    case ScriptArchive a -> writeArchive(out, graphs, ids, a);
                    default -> throw new IOException("Unknown variable type");
                }
            }
            // The original, straight-line checkpoint format is unchanged at iteration zero.
            if (s.iteration > 0) {
                out.writeInt(s.iteration);
                for (var i : s.executed.subList(s.prefix.size(), s.executed.size())) out.writeUTF(instruction(i));
            }
            out.writeInt(0);
        }
        byte[] bytes = buf.toByteArray();
        if (bytes.length > LIMIT) throw new IOException("Checkpoint too large");
        ByteBuffer.wrap(bytes).putInt(bytes.length - 4, checksum(bytes, bytes.length - 4));
        return bytes;
    }

    private static java.util.Set<SearchScript.Instruction> expired(java.util.List<SearchScript.Instruction> code) {
        var result = new java.util.HashSet<SearchScript.Instruction>();
        int start = 0;
        for (int j = 0; j < code.size(); j++) {
            var command = code.get(j).command();
            if (command.equals("for")) start = j;
            if (command.equals("end")) result.addAll(code.subList(start, j));
        }
        return result;
    }

    private static void vector(DataOutputStream out, double[] values) throws IOException {
        for (double value : values) out.writeDouble(value);
    }

    private static void writeReport(DataOutputStream out, ScriptGraphs.Writer graphs, FormulaValidation.Report report)
            throws IOException {
        out.writeUTF(report.status().name());
        graphs.formula(report.formula().orElse(null));
        out.writeInt(report.nextProbe());
        out.writeInt(report.audit().size());
        for (var a : report.audit()) {
            out.writeInt(a.candidate());
            out.writeInt(a.firstViolation());
            out.writeInt(a.deletions());
        }
    }

    private static FormulaValidation.Report readReport(DataInputStream in, ScriptGraphs.Reader graphs) throws IOException {
        var status = FormulaValidation.Status.valueOf(in.readUTF());
        var f = java.util.Optional.ofNullable(graphs.optional());
        int probe = in.readInt();
        var audit = new ArrayList<FormulaValidation.Audit>();
        for (int j = count(in); j > 0; j--) audit.add(new FormulaValidation.Audit(in.readInt(), in.readInt(), in.readInt()));
        return new FormulaValidation.Report(status, f, probe, audit);
    }

    private static SearchScript.Series series(DataInputStream in, int degree) throws IOException {
        var result = new ArrayList<java.math.BigInteger>();
        for (int j = 0; j <= degree; j++) result.add(new java.math.BigInteger(in.readUTF()));
        return new SearchScript.Series(result);
    }

    private static void writeArchive(DataOutputStream out, ScriptGraphs.Writer graphs,
            IdentityHashMap<TermSearch.Basis,Integer> ids, ScriptArchive archive) throws IOException {
        out.writeInt(archive.leaders().entries().size());
        for (var e : archive.leaders().entries()) {
            out.writeUTF(e.stage());
            graphs.formula(e.formula());
            out.writeDouble(e.knownRmse());
            out.writeDouble(e.validationRmse());
            out.writeDouble(e.stress());
            out.writeDouble(e.runningMinimum());
        }
        out.writeInt(archive.bases().size());
        for (var b : archive.bases()) {
            Integer id = ids.get(b);
            out.writeInt(id == null ? ids.size() : id);
            if (id != null) continue;
            ids.put(b, ids.size());
            out.writeUTF(b.stage());
            graphs.formula(b.original());
            out.writeInt(b.terms().size());
            for (var term : b.terms()) graphs.formula(term);
        }
        var state = archive.compression();
        for (var op : SearchFlow.Operation.values()) if (op.compression()) out.writeBoolean(state.enabled().contains(op));
        graphs.formula(state.source());
        graphs.formula(state.accepted());
    }

    static ScriptState decode(SearchScript script, byte[] bytes) throws IOException {
        int n = bytes.length - 4;
        if (n < 32 || bytes.length > LIMIT || checksum(bytes, n) != ByteBuffer.wrap(bytes).getInt(n))
            throw new IOException("Incomplete or corrupt checkpoint");
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes, 0, n))) {
            int magic = in.readInt();
            if ((magic != MAGIC && magic != MAGIC + 1) || in.readLong() != script.milliseconds()) throw new IOException("Version or budget mismatch");
            long spent = in.readLong();
            int pc = in.readInt();
            if (pc < 0 || pc >= script.instructions().size() || spent < 0) throw new IOException("Invalid position");
            var library = TransferLibrary.parse(in.readUTF());
            int rows = in.readInt();
            int width = in.readInt();
            var x = magic == MAGIC + 1 && rows == 0 && width == 0 ? new double[0][] : matrix(in, rows, width);
            var values = new LinkedHashMap<String,Object>();
            if (rows > 0) values.put("data", vector(in, rows));
            var evidence = magic == MAGIC + 1 && rows > 0 ? evidence(in, rows, width) : null;
            var graphs = new ScriptGraphs.Reader(in, width);
            var bases = new ArrayList<TermSearch.Basis>();
            var prefix = script.instructions().subList(0, pc);
            var expired = expired(prefix);
            for (var i : prefix) {
                if (!in.readUTF().equals(instruction(i))) throw new IOException("Changed executed instruction at line " + i.line());
                if (!i.target().isEmpty() && !expired.contains(i)) values.put(i.target(), switch (i.type()) {
                    case Formula -> i.command().equals("add")
                            ? graphs.addition((ScientificFormula) values.get(i.inputs().getFirst()),
                                    (ScientificFormula) values.get(i.inputs().getLast()))
                            : graphs.formula();
                    case Dataset, Predictions, Residuals -> vector(in, rows);
                    case Real -> in.readDouble();
                    case Archive -> readArchive(in, graphs, bases);
                    case Series -> series(in, Integer.parseInt(i.inputs().getFirst()));
                    case Validation -> readReport(in, graphs);
                });
            }
            int iteration = in.available() == 0 ? 0 : iteration(in, script, pc, values);
            if (in.available() != 0) throw new IOException("Trailing checkpoint bytes");
            return new ScriptState(x, library, values, pc, spent, iteration, evidence);
        } catch (IllegalArgumentException | IndexOutOfBoundsException error) {
            throw new IOException("Invalid checkpoint", error);
        }
    }

    private static double[][] matrix(DataInputStream in, int rows, int width) throws IOException {
        if (rows < 1 || width < 1 || rows > in.available() / 8L / (width + 1L)) throw new IOException("Invalid dimensions");
        var x = new double[rows][];
        for (int j = 0; j < rows; j++) x[j] = vector(in, width);
        return x;
    }

    private static SearchScript.Evidence evidence(DataInputStream in, int rows, int width) throws IOException {
        var radii = vector(in, rows);
        var probes = matrix(in, in.readInt(), width);
        return new SearchScript.Evidence(radii, probes, vector(in, probes.length));
    }

    private static int iteration(DataInputStream in, SearchScript script, int pc, Map<String, Object> values)
            throws IOException {
        int index = in.readInt();
        var code = script.instructions();
        for (int j = pc; j < code.size(); j++) {
            var i = code.get(j);
            if (!instruction(i).equals(in.readUTF())) throw new IOException("Changed executed loop body");
            if (i.command().equals("end")) {
                int start = Integer.parseInt(i.inputs().getFirst());
                if (start > pc || index < 1 || !(values.get(code.get(start).inputs().getFirst()) instanceof ScriptArchive a)
                        || index >= a.leaders().entries().size()) throw new IOException("Invalid iteration");
                return index;
            }
        }
        throw new IOException("Expected end");
    }

    private static double[] vector(DataInputStream in, int n) throws IOException {
        if (n > in.available() / 8) throw new IOException("Incomplete vector");
        var values = new double[n];
        for (int i = 0; i < n; i++) values[i] = in.readDouble();
        return values;
    }

    private static int count(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > in.available() / 4) throw new IOException("Invalid count");
        return n;
    }

    private static ScriptArchive readArchive(DataInputStream in, ScriptGraphs.Reader graphs,
                                            ArrayList<TermSearch.Basis> ids) throws IOException {
        int size = count(in);
        var entries = new ArrayList<FormulaLeaders.Entry>();
        for (int j = 0; j < size; j++) {
            entries.add(new FormulaLeaders.Entry(in.readUTF(), graphs.formula(), in.readDouble(),
                    in.readDouble(), in.readDouble(), in.readDouble()));
        }
        var bases = new ArrayList<TermSearch.Basis>();
        int length = count(in);
        for (int j = 0; j < length; j++) {
            int id = in.readInt();
            if (id == ids.size()) {
                String stage = in.readUTF();
                var f = graphs.formula();
                var terms = new ArrayList<ScientificFormula>();
                for (int k = count(in); k > 0; k--) terms.add(graphs.formula());
                ids.add(new TermSearch.Basis(stage, f, terms));
            }
            bases.add(ids.get(id));
        }
        var ops = EnumSet.noneOf(SearchFlow.Operation.class);
        for (var op : SearchFlow.Operation.values()) if (op.compression() && in.readBoolean()) ops.add(op);
        var state = new RegionCompression.State(ops, graphs.optional(), graphs.optional());
        return new ScriptArchive(new FormulaLeaders(entries), bases, state);
    }
}
