package name.jurgenei.example.lineage.knowledgegraph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeneratedLineageProjectionTest {
    @TempDir
    Path root;

    @Test
    void readsGeneratedFlowsReachabilityAndDeclarationsSeparately() throws Exception {
        ProjectionFixtures fixtures = new ProjectionFixtures(root);
        var projection = fixtures.read();
        assertThat(projection.flows()).hasSize(3);
        assertThat(projection.reaches()).hasSize(4);
        assertThat(projection.bindings()).hasSize(3);
        assertThat(projection.nodes()).anySatisfy(node -> {
            assertThat(node.get("kind")).isEqualTo("configuration");
            assertThat(node.get("value")).isEqualTo("classpath:db/changelog.xml");
        });
    }

    @Test
    void rejectsMissingBindingsAndExternalEntities() throws Exception {
        ProjectionFixtures fixtures = new ProjectionFixtures(root);
        Files.writeString(root.resolve("application.properties"), "unrelated=value\n");
        assertThatThrownBy(fixtures::read)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("configuration key missing");

        Files.writeString(fixtures.graph, """
                <!DOCTYPE graphml [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <graphml xmlns="http://graphml.graphdrawing.org/xmlns">&xxe;</graphml>
                """);
        assertThatThrownBy(fixtures::read)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cannot read projection input");
    }
}
