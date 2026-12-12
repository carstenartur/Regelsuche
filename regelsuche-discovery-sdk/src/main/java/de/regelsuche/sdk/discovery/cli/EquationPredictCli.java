package de.regelsuche.sdk.discovery.cli;

import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Replays an RNP1 predictor on anonymous inputs, without training targets or another search. */
public final class EquationPredictCli {
    static final int REQUEST_MAGIC = 0x514E5031; // QNP1
    static final int RESPONSE_MAGIC = 0x514E5231; // QNR1
    static final int MAX_PROGRAM_BYTES = 1_048_576;
    static final int MAX_ROWS = 1_000_000;

    private EquationPredictCli() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 0) throw new IllegalArgumentException("native replay takes only binary standard input");
        try (var input = new DataInputStream(new BufferedInputStream(System.in));
             var output = new DataOutputStream(new BufferedOutputStream(System.out))) {
            predict(input, output);
        }
    }

    static void predict(DataInputStream input, DataOutputStream output) throws IOException {
        if (input.readInt() != REQUEST_MAGIC) throw new IllegalArgumentException("invalid native replay request");
        int length = input.readInt();
        if (length < 12 || length > MAX_PROGRAM_BYTES) throw new IllegalArgumentException("invalid native program length");
        var decoded = RegelsucheDiscovery.decodeNativeProgram(input.readNBytes(length));
        int rows = input.readInt();
        int columns = input.readInt();
        if (rows < 0 || rows > MAX_ROWS || columns != decoded.columns()) {
            throw new IllegalArgumentException("invalid native replay matrix dimensions");
        }
        output.writeInt(RESPONSE_MAGIC);
        output.writeInt(rows);
        double[] row = new double[columns];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < columns; j++) row[j] = input.readDouble();
            // Raw bits preserve signed zero and the executing JVM's NaN representation.
            output.writeLong(Double.doubleToRawLongBits(decoded.program().applyAsDouble(row)));
        }
        if (input.read() != -1) throw new IllegalArgumentException("trailing native replay data");
    }
}
