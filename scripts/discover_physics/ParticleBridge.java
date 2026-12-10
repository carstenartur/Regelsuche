import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.math.algorithms.scientific.ParticleDynamics;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** JSON transport only: fitting, acquisition scoring and propagation use the shared Java core. */
public final class ParticleBridge {
    private ParticleBridge() {}

    public static void main(String[] args) throws Exception {
        var mapper = new ObjectMapper();
        var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String line;
        while ((line = input.readLine()) != null) {
            var request = mapper.readTree(line);
            Object result = switch (request.path("mode").asText()) {
                case "fit" -> {
                    var trajectories = new ArrayList<ParticleDynamics.Trajectory>();
                    for (var node : request.required("trajectories"))
                        trajectories.add(mapper.treeToValue(node, ParticleDynamics.Trajectory.class));
                    var defaults = ParticleDynamics.Options.defaults();
                    var options = new ParticleDynamics.Options(defaults.radialPowers(), defaults.softenings(),
                            request.path("windowIntervals").asInt(defaults.windowIntervals()), defaults.maximumCandidates(),
                            defaults.relativeTolerance(), true, true, request.path("weakPosition").asBoolean(false));
                    var attempted = RegelsucheDiscovery.discoverParticleDynamics(trajectories, options);
                    if (attempted.isEmpty()) yield Map.of("status", "abstained", "options", options);
                    var full = attempted.orElseThrow();
                    var restricted = new ParticleDynamics.Options(defaults.radialPowers(), defaults.softenings(),
                            options.windowIntervals(), defaults.maximumCandidates(), defaults.relativeTolerance(), false, false, options.weakPosition());
                    var alternatives = new ArrayList<ParticleDynamics.Law>();
                    alternatives.add(full.law());
                    RegelsucheDiscovery.discoverParticleDynamics(trajectories, restricted)
                            .filter(fit -> fit.validationError() <= 2 * full.validationError() + 1e-12)
                            .ifPresent(fit -> alternatives.add(fit.law()));
                    yield Map.of("status", "fitted", "fit", full, "hypotheses", alternatives, "options", options);
                }
                case "predict" -> {
                    var law = mapper.treeToValue(request.required("law"), ParticleDynamics.Law.class);
                    var initial = mapper.treeToValue(request.required("state"), ParticleDynamics.State.class);
                    yield law.simulate(initial, request.required("duration").asDouble(), request.required("maximumStep").asDouble());
                }
                case "select" -> {
                    var laws = readLaws(request.required("laws"), mapper);
                    var states = new ArrayList<ParticleDynamics.State>();
                    for (var node : request.required("states")) states.add(mapper.treeToValue(node, ParticleDynamics.State.class));
                    yield Map.of("choice", laws.size() < 2 ? -1 : RegelsucheDiscovery.selectParticleExperiment(laws, states).orElse(-1));
                }
                default -> throw new IllegalArgumentException("unknown particle bridge operation");
            };
            System.out.println(mapper.writeValueAsString(result));
        }
    }

    private static List<ParticleDynamics.Law> readLaws(JsonNode nodes, ObjectMapper mapper) throws Exception {
        var laws = new ArrayList<ParticleDynamics.Law>();
        for (var node : nodes) laws.add(mapper.treeToValue(node, ParticleDynamics.Law.class));
        return laws;
    }
}
