package name.jurgenei.example.lineage.knowledgegraph;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class ProjectionFixtures {
    final Path root;
    final Path graph;
    final Path reachability;
    final Path app;

    ProjectionFixtures(Path root) throws IOException {
        this.root = root;
        graph = root.resolve("graph.graphml");
        reachability = root.resolve("reachability.xml");
        app = root.resolve("app.xml");
        Files.writeString(root.resolve("application.properties"), "spring.liquibase.change-log=classpath:db/changelog.xml\n");
        Files.writeString(graph, """
                <graphml xmlns="http://graphml.graphdrawing.org/xmlns">
                  <graph edgedefault="directed">
                    <node id="entry|http|POST /customers"/>
                    <node id="dsa.raw_customer"/>
                    <node id="dsa.raw_customer.customer_id"/>
                    <node id="dsa.customer_reference"/>
                    <node id="dsa.valid_customer"/>
                    <node id="dsa.merged_customer"/>
                    <node id="dsa.load_customer_lineage"/>
                    <node id="example.Controller"/>
                    <edge id="flow1" source="dsa.raw_customer" target="dsa.valid_customer">
                      <data key="kind">direct-flow</data><data key="evidence">source.sql#L1</data>
                    </edge>
                    <edge id="flow2" source="dsa.customer_reference" target="dsa.valid_customer">
                      <data key="kind">direct-flow</data>
                    </edge>
                    <edge id="flow3" source="dsa.valid_customer" target="dsa.merged_customer">
                      <data key="kind">direct-flow</data>
                    </edge>
                  </graph>
                </graphml>
                """);
        Files.writeString(reachability, """
                <lineage-reachability>
                  <entry key="urn:entry" name="entry|http|POST /customers">
                    <reaches key="urn:routine" name="dsa.load_customer_lineage" kind="routine"/>
                    <reaches key="urn:raw-id" name="dsa.raw_customer.customer_id" kind="column"/>
                    <reaches key="urn:valid" name="dsa.valid_customer" kind="table"/>
                    <reaches key="urn:merged" name="dsa.merged_customer" kind="table"/>
                  </entry>
                </lineage-reachability>
                """);
        Files.writeString(app, """
                <applicationcomponent id="component-id" name="customer-intake">
                  <properties>
                    <property key="configuration.file">application.properties</property>
                    <property key="configuration.key">spring.liquibase.change-log</property>
                    <property key="java.entrypoint">example.Controller</property>
                    <property key="oracle.procedure">dsa.load_customer_lineage</property>
                  </properties>
                </applicationcomponent>
                """);
    }

    GeneratedLineageProjection.Projection read() {
        return GeneratedLineageProjection.read(root, graph, reachability, app);
    }
}
