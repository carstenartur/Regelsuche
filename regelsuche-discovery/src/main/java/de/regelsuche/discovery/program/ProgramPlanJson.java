package de.regelsuche.discovery.program;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan;
import java.io.IOException;

/** Closed, bounded seed transport: no class-name type IDs, coercion or unrecognized properties. */
public final class ProgramPlanJson {
    public static final int MAX_INPUT_CHARACTERS = 262_144;
    private static final JsonMapper JSON = JsonMapper.builder(JsonFactory.builder()
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(64)
            .maxNumberLength(1500).maxStringLength(MAX_INPUT_CHARACTERS).build())
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
        .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
        .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
        .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
        .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
        .addMixIn(EffectPreservingReuse.Event.class, EventTypes.class)
        .addMixIn(RationalDenominatorPlan.Step.class, DenominatorStepTypes.class).build();
    private ProgramPlanJson() { }

    public static String encode(ProgramPlan source) {
        if (source == null) throw new IllegalArgumentException("INVALID_PROGRAM_PLAN");
        ProgramPlanTransport.check(source);
        String encoded = canonical(source);
        requireSize(encoded);
        return encoded;
    }
    public static ProgramPlan decode(String payload) {
        requireSize(payload);
        try {
            var source = JSON.readValue(payload, ProgramPlan.class);
            if (source == null) throw new IllegalArgumentException("INVALID_PROGRAM_PLAN");
            ProgramPlanTransport.check(source);
            return source;
        }
        catch (IOException invalid) { throw new IllegalArgumentException("INVALID_PROGRAM_PLAN", invalid); }
    }
    public static String canonical(Object value) {
        try { return JSON.writeValueAsString(value); }
        catch (IOException invalid) { throw new IllegalArgumentException("INVALID_PROGRAM_TRANSPORT", invalid); }
    }
    private static void requireSize(String payload) {
        if (payload == null || payload.length() > MAX_INPUT_CHARACTERS) throw new IllegalArgumentException("PROGRAM_PAYLOAD_LIMIT");
    }
    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes({@JsonSubTypes.Type(value = EffectPreservingReuse.Snapshot.class, name = "snapshot"),
        @JsonSubTypes.Type(value = EffectPreservingReuse.Effect.class, name = "effect"),
        @JsonSubTypes.Type(value = EffectPreservingReuse.Compute.class, name = "compute"),
        @JsonSubTypes.Type(value = EffectPreservingReuse.Copy.class, name = "copy")})
    private interface EventTypes { }
    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes({@JsonSubTypes.Type(value = RationalDenominatorPlan.Invert.class, name = "invert"),
        @JsonSubTypes.Type(value = RationalDenominatorPlan.Square.class, name = "square"),
        @JsonSubTypes.Type(value = RationalDenominatorPlan.Multiply.class, name = "multiply")})
    private interface DenominatorStepTypes { }
}
