package example;

import org.junit.jupiter.api.Test;

/** Executes the packaged ServiceLoader, normal discovery, checked values and CLI as one standalone integration gate. */
class JavaComputationDiscoveryTest {
    @Test void packagedDiscoveryDependencySuppliesTheRealOptimizerAndProvider() throws Exception {
        JavaComputationDiscovery.main(new String[0]);
    }
}
