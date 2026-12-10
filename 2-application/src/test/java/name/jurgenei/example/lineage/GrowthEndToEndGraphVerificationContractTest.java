package name.jurgenei.example.lineage;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GrowthEndToEndGraphVerificationContractTest {

    @Test
    void shouldDeclareExpectedLineageEdgesForGraphVerification() throws Exception {
        Path root = ProjectRootPaths.root();
        String runner = Files.readString(root.resolve(Path.of("4-knowledge-graph", "src", "main", "java", "name", "jurgenei", "example", "lineage", "knowledgegraph", "GeneratedLineageRunner.java")), StandardCharsets.UTF_8);
        assertThat(runner).contains("9.publish/artifacts/graphml/lineage.graphml");
        assertThat(runner).contains("5.merge/lineage-reachability.xml");
        assertThat(runner).contains("dsa.raw_customer", "dsa.customer_reference",
                "dsa.valid_customer", "dsa.merged_customer");
        assertThat(runner).contains("\"status\": \"pass\"");
    }

    @Test
    void shouldRequirePassStatusInGraphVerification() throws Exception {
        Path root = ProjectRootPaths.root();
        String rootBuild = Files.readString(root.resolve("build.gradle"), StandardCharsets.UTF_8);
        String graphBuild = Files.readString(root.resolve(Path.of("4-knowledge-graph", "build.gradle")), StandardCharsets.UTF_8);
        assertThat(graphBuild).contains("knowledgeGraphReport.text.contains('\"status\": \"pass\"')");
        assertThat(rootBuild).contains("dependsOn(':knowledgeGraph:endToEndTest')");
    }
}
