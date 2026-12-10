package name.jurgenei.example.lineage.knowledgegraph;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Session;
import org.testcontainers.neo4j.Neo4jContainer;

public final class GeneratedLineageRunner {
    private GeneratedLineageRunner() {
    }

    public static void main(String[] args) {
        if (args.length != 4 || !(args[0].equals("local") || args[0].equals("testcontainer"))) {
            throw new IllegalArgumentException("Expected: local|testcontainer <project-root> <lineage-root> <report-dir>");
        }
        Path projectRoot = Path.of(args[1]);
        Path lineageRoot = Path.of(args[2]);
        Path reportDir = Path.of(args[3]);
        if (args[0].equals("testcontainer")) {
            try (Neo4jContainer neo4j = new Neo4jContainer("neo4j:5.26.29")) {
                neo4j.start();
                try (Driver driver = GraphDatabase.driver(neo4j.getBoltUrl(),
                        AuthTokens.basic("neo4j", neo4j.getAdminPassword()))) {
                    importAndVerify(driver, projectRoot, lineageRoot, reportDir);
                }
            }
        } else {
            String password = System.getenv("NEO4J_PASSWORD");
            if (password == null || password.isBlank()) {
                throw new IllegalArgumentException("NEO4J_PASSWORD must be set");
            }
            String uri = System.getenv().getOrDefault("NEO4J_URI", "bolt://localhost:7687");
            String user = System.getenv().getOrDefault("NEO4J_USER", "neo4j");
            try (Driver driver = GraphDatabase.driver(uri, AuthTokens.basic(user, password))) {
                importAndVerify(driver, projectRoot, lineageRoot, reportDir);
            }
        }
    }

    static void importAndVerify(Driver driver, Path projectRoot, Path lineageRoot, Path reportDir) {
        try {
            Files.deleteIfExists(reportDir.resolve("generated-lineage-verification.json"));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot clear graph verification report: " + reportDir, e);
        }
        GeneratedLineageProjection.load(driver, projectRoot,
                lineageRoot.resolve("9.publish/artifacts/graphml/lineage.graphml"),
                lineageRoot.resolve("5.merge/lineage-reachability.xml"),
                lineageRoot.resolve("6.stitch/lineage/app/xml/customer-intake.xml"));
        verify(driver);
        try {
            Files.createDirectories(reportDir);
            Files.writeString(reportDir.resolve("generated-lineage-verification.json"), """
                    {
                      "status": "pass",
                      "source": "generated lineage and architecture artifacts",
                      "checks": ["table flows", "Java to Oracle reachability", "architecture bindings"]
                    }
                    """, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write graph verification report: " + reportDir, e);
        }
    }

    static void verify(Driver driver) {
        try (Session session = driver.session()) {
            for (List<String> edge : List.of(
                    List.of("dsa.raw_customer", "dsa.valid_customer"),
                    List.of("dsa.customer_reference", "dsa.valid_customer"),
                    List.of("dsa.valid_customer", "dsa.merged_customer"))) {
                require(session, """
                        MATCH (s:ExampleLineageNode {id: $source})-[r:EXAMPLE_LINEAGE_FLOW]->
                              (t:ExampleLineageNode {id: $target})
                        WHERE r.projection = 'example-lineage-plsql' AND r.kind = 'direct-flow'
                        RETURN count(r) AS count
                        """, Map.of("source", edge.get(0), "target", edge.get(1)), "table flow " + edge);
            }
            for (String target : List.of("dsa.raw_customer.customer_id", "dsa.load_customer_lineage",
                    "dsa.valid_customer", "dsa.merged_customer")) {
                require(session, """
                        MATCH (s:ExampleLineageNode {id: 'entry|http|POST /customers'})
                              -[r:EXAMPLE_LINEAGE_REACHES]->(t:ExampleLineageNode {id: $target})
                        WHERE r.projection = 'example-lineage-plsql'
                        RETURN count(r) AS count
                        """, Map.of("target", target), "entry reachability " + target);
            }
            for (String kind : List.of("configuration", "java", "oracle")) {
                require(session, """
                        MATCH (:ExampleLineageNode {kind: 'architecture'})
                              -[r:EXAMPLE_LINEAGE_BINDING]->(:ExampleLineageNode)
                        WHERE r.projection = 'example-lineage-plsql' AND r.kind = $kind
                              AND r.status = 'DECLARED'
                        RETURN count(r) AS count
                        """, Map.of("kind", kind), "architecture binding " + kind);
            }
        }
    }

    private static void require(Session session, String query, Map<String, Object> parameters, String description) {
        if (session.run(query, parameters).single().get("count").asLong() < 1) {
            throw new IllegalStateException("Missing generated graph " + description);
        }
    }
}
