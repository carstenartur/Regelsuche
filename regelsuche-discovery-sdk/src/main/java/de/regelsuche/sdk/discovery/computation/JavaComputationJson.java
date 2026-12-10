package de.regelsuche.sdk.discovery.computation;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;

/** Closed seed schema; AST strings use the existing bounded canonical replay codec. */
public final class JavaComputationJson {
    public static final String SCHEMA = "regelsuche.java-computation/v1";
    private record Wire(String schema, JavaComputationInput input) { }
    private static final JsonMapper JSON = JsonMapper.builder(JsonFactory.builder()
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(32).maxNumberLength(32)
            .maxNameLength(128).maxStringLength(JavaComputationInput.MAX_CHARACTERS).build())
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
        .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
        .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
        .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS, DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES,
            DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES, DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS).build();
    private JavaComputationJson() { }
    public static String encode(JavaComputationInput source) {
        if (source == null) throw new IllegalArgumentException("COMPUTATION_INPUT_REQUIRED");
        String result = canonical(new Wire(SCHEMA, source)); size(result); return result;
    }
    public static JavaComputationInput decode(String payload) {
        size(payload);
        try {
            var wire = JSON.readValue(payload, Wire.class);
            if (wire == null || !SCHEMA.equals(wire.schema()) || wire.input() == null)
                throw new IllegalArgumentException("COMPUTATION_SCHEMA_DIFFERS");
            return wire.input();
        } catch (IOException invalid) { throw new IllegalArgumentException("INVALID_COMPUTATION_SEED", invalid); }
    }
    public static String canonical(Object value) {
        try { return JSON.writeValueAsString(value); }
        catch (IOException invalid) { throw new IllegalArgumentException("INVALID_COMPUTATION_TRANSPORT", invalid); }
    }
    private static void size(String value) {
        if (value == null || value.length() > JavaComputationInput.MAX_CHARACTERS)
            throw new IllegalArgumentException("COMPUTATION_PAYLOAD_BOUND");
    }
}
