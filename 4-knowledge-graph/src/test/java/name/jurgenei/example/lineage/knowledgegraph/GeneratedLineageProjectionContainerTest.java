package name.jurgenei.example.lineage.knowledgegraph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.GraphDatabase;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.neo4j.Neo4jContainer;

@Testcontainers(disabledWithoutDocker = true)
class GeneratedLineageProjectionContainerTest {
    @Container
    static final Neo4jContainer NEO4J = new Neo4jContainer("neo4j:5.26.29");

    @TempDir
    Path root;

    @Test
    void reloadsGeneratedEdgesWithoutDeletingUnrelatedNodes() throws Exception {
        ProjectionFixtures fixtures = new ProjectionFixtures(root);
        try (var driver = GraphDatabase.driver(NEO4J.getBoltUrl(),
                AuthTokens.basic("neo4j", NEO4J.getAdminPassword()));
                var session = driver.session()) {
            session.run("CREATE (:Unrelated {name: 'keep'})").consume();
            GeneratedLineageProjection.load(driver, root, fixtures.graph, fixtures.reachability, fixtures.app);
            session.run("""
                    MATCH (n:ExampleLineageNode {id: 'dsa.raw_customer', projection: 'example-lineage-plsql'})
                    CREATE (n)-[:EXTERNAL_LINK]->(:Unrelated {name: 'attached'})
                    CREATE (:ExampleLineageNode {id: 'dsa.raw_customer', projection: 'another-projection'})
                    """).consume();
            GeneratedLineageProjection.load(driver, root, fixtures.graph, fixtures.reachability, fixtures.app);
            assertThat(count(session, "MATCH ()-[r:EXAMPLE_LINEAGE_FLOW]->() RETURN count(r) AS n")).isEqualTo(3);
            assertThat(count(session, "MATCH ()-[r:EXAMPLE_LINEAGE_BINDING]->() RETURN count(r) AS n")).isEqualTo(3);
            assertThat(count(session, "MATCH (:Unrelated {name: 'keep'}) RETURN count(*) AS n")).isEqualTo(1);
            assertThat(count(session, "MATCH ()-[:EXTERNAL_LINK]->(:Unrelated {name: 'attached'}) RETURN count(*) AS n")).isEqualTo(1);
            assertThat(count(session, "MATCH (:ExampleLineageNode {projection: 'another-projection'}) RETURN count(*) AS n")).isEqualTo(1);
            GeneratedLineageRunner.verify(driver);

            String original = Files.readString(fixtures.graph);
            Files.writeString(fixtures.graph, "<invalid>");
            assertThatThrownBy(() -> GeneratedLineageProjection.load(
                    driver, root, fixtures.graph, fixtures.reachability, fixtures.app))
                    .isInstanceOf(IllegalArgumentException.class);
            GeneratedLineageRunner.verify(driver);

            String graph = original.replace(
                    "target=\"dsa.valid_customer\"", "target=\"dsa.raw_customer\"");
            Files.writeString(fixtures.graph, graph);
            GeneratedLineageProjection.load(driver, root, fixtures.graph, fixtures.reachability, fixtures.app);
            assertThat(session.run("""
                    MATCH (:ExampleLineageNode {id: $source})-[r:EXAMPLE_LINEAGE_FLOW]->
                          (:ExampleLineageNode {id: $target})
                    RETURN count(r) AS n
                    """, Map.of("source", "dsa.raw_customer", "target", "dsa.valid_customer"))
                    .single().get("n").asLong()).isZero();
            assertThatThrownBy(() -> GeneratedLineageRunner.verify(driver))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("table flow");
            assertThat(count(session, "MATCH (:Unrelated {name: 'keep'}) RETURN count(*) AS n")).isEqualTo(1);
        }
    }

    private static long count(org.neo4j.driver.Session session, String query) {
        return session.run(query).single().get("n").asLong();
    }
}
