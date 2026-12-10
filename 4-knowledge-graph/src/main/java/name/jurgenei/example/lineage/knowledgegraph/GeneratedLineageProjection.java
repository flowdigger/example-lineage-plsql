package name.jurgenei.example.lineage.knowledgegraph;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Session;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

public final class GeneratedLineageProjection {
    private static final String GRAPHML = "http://graphml.graphdrawing.org/xmlns";
    private static final String PROJECTION = "example-lineage-plsql";

    private GeneratedLineageProjection() {
    }

    public static void load(Driver driver, Path projectRoot, Path graphFile, Path reachabilityFile, Path appFile) {
        Projection projection = read(projectRoot, graphFile, reachabilityFile, appFile);
        try (Session session = driver.session()) {
            session.run("""
                    CREATE CONSTRAINT example_lineage_id IF NOT EXISTS
                    FOR (n:ExampleLineageNode) REQUIRE (n.projection, n.id) IS UNIQUE
                    """).consume();
            session.executeWrite(tx -> {
                tx.run("""
                        MATCH ()-[r:EXAMPLE_LINEAGE_FLOW|EXAMPLE_LINEAGE_REACHES|EXAMPLE_LINEAGE_BINDING]->()
                        WHERE r.projection = $projection DELETE r
                        """, Map.of("projection", PROJECTION)).consume();
                tx.run("""
                        UNWIND $nodes AS node
                        MERGE (n:ExampleLineageNode {projection: node.projection, id: node.id})
                        SET n = node
                        """, Map.of("nodes", projection.nodes())).consume();
                writeRelationships(tx, "EXAMPLE_LINEAGE_FLOW", projection.flows());
                writeRelationships(tx, "EXAMPLE_LINEAGE_REACHES", projection.reaches());
                writeRelationships(tx, "EXAMPLE_LINEAGE_BINDING", projection.bindings());
                tx.run("""
                        MATCH (n:ExampleLineageNode)
                        WHERE n.projection = $projection AND NOT n.id IN $ids AND NOT (n)--()
                        DELETE n
                        """, Map.of("projection", PROJECTION, "ids", projection.nodeIds())).consume();
                return null;
            });
        }
    }

    private static void writeRelationships(org.neo4j.driver.TransactionContext tx, String type,
            List<Map<String, Object>> relationships) {
        String query = """
                UNWIND $relationships AS row
                MATCH (source:ExampleLineageNode {projection: row.properties.projection, id: row.source})
                MATCH (target:ExampleLineageNode {projection: row.properties.projection, id: row.target})
                CREATE (source)-[r:%s]->(target)
                SET r = row.properties
                """.formatted(type);
        tx.run(query, Map.of("relationships", relationships)).consume();
    }

    static Projection read(Path projectRoot, Path graphFile, Path reachabilityFile, Path appFile) {
        Document graph = parse(graphFile);
        if (!GRAPHML.equals(graph.getDocumentElement().getNamespaceURI())
                || !"graphml".equals(graph.getDocumentElement().getLocalName())) {
            throw new IllegalArgumentException("Expected GraphML: " + graphFile);
        }
        List<Map<String, Object>> nodes = new ArrayList<>();
        Set<String> nodeIds = new HashSet<>();
        NodeList graphNodes = graph.getElementsByTagNameNS(GRAPHML, "node");
        for (int i = 0; i < graphNodes.getLength(); i++) {
            Element node = (Element) graphNodes.item(i);
            addNode(nodes, nodeIds, required(node, "id"), "lineage", Map.of());
        }
        if (nodes.isEmpty()) {
            throw new IllegalArgumentException("GraphML contains no nodes: " + graphFile);
        }
        List<Map<String, Object>> flows = new ArrayList<>();
        Set<String> edgeIds = new HashSet<>();
        NodeList graphEdges = graph.getElementsByTagNameNS(GRAPHML, "edge");
        for (int i = 0; i < graphEdges.getLength(); i++) {
            Element edge = (Element) graphEdges.item(i);
            String id = required(edge, "id");
            if (!edgeIds.add(id)) {
                throw new IllegalArgumentException("Duplicate GraphML edge: " + id);
            }
            Map<String, Object> properties = new HashMap<>();
            properties.put("id", id);
            properties.put("projection", PROJECTION);
            for (Element data : children(edge, GRAPHML, "data")) {
                String key = required(data, "key");
                if (Set.of("operation", "resolution", "kind", "evidence", "sourceResolution",
                        "targetResolution", "applications").contains(key)) {
                    properties.put(key, data.getTextContent());
                }
            }
            addRelationship(flows, nodeIds, required(edge, "source"), required(edge, "target"), properties);
        }
        if (flows.isEmpty()) {
            throw new IllegalArgumentException("GraphML contains no edges: " + graphFile);
        }

        List<Map<String, Object>> reaches = new ArrayList<>();
        Document reachability = parse(reachabilityFile);
        if (!"lineage-reachability".equals(reachability.getDocumentElement().getTagName())) {
            throw new IllegalArgumentException("Expected lineage reachability: " + reachabilityFile);
        }
        for (Element entry : children(reachability.getDocumentElement(), null, "entry")) {
            String source = required(entry, "name");
            String entryKey = required(entry, "key");
            for (Element reached : children(entry, null, "reaches")) {
                String target = required(reached, "name");
                addRelationship(reaches, nodeIds, source, target, Map.of(
                        "projection", PROJECTION, "entryRef", entryKey,
                        "targetRef", required(reached, "key"), "kind", required(reached, "kind")));
            }
        }

        Document app = parse(appFile);
        Element component = app.getDocumentElement();
        if (!"applicationcomponent".equals(component.getTagName())) {
            throw new IllegalArgumentException("Expected stitched application: " + appFile);
        }
        Map<String, String> metadata = new HashMap<>();
        for (Element property : descendants(component, "property")) {
            String key = required(property, "key");
            if (metadata.put(key, property.getTextContent()) != null) {
                throw new IllegalArgumentException("Duplicate architecture property: " + key);
            }
        }
        String configPath = required(metadata, "configuration.file");
        String configKey = required(metadata, "configuration.key");
        if (!"spring.liquibase.change-log".equals(configKey)) {
            throw new IllegalArgumentException("Unsupported projected configuration key: " + configKey);
        }
        String javaClass = required(metadata, "java.entrypoint");
        String routine = required(metadata, "oracle.procedure");
        Path root = projectRoot.toAbsolutePath().normalize();
        Path config = root.resolve(configPath).normalize();
        if (!config.startsWith(root) || !Files.isRegularFile(config)) {
            throw new IllegalArgumentException("Architecture configuration file missing or outside project: " + config);
        }
        Properties configProperties = new Properties();
        try (InputStream input = Files.newInputStream(config)) {
            configProperties.load(input);
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read configuration: " + config, e);
        }
        String value = configProperties.getProperty(configKey);
        if (value == null) {
            throw new IllegalArgumentException("Architecture configuration key missing: " + configKey);
        }
        String componentId = "archimate:" + required(component, "id");
        String configurationId = "configuration:" + configPath + "#" + configKey;
        addNode(nodes, nodeIds, componentId, "architecture", Map.of("name", required(component, "name")));
        addNode(nodes, nodeIds, configurationId, "configuration",
                Map.of("path", configPath, "key", configKey, "value", value));
        List<Map<String, Object>> bindings = new ArrayList<>();
        addRelationship(bindings, nodeIds, componentId, configurationId,
                Map.of("projection", PROJECTION, "kind", "configuration", "status", "DECLARED"));
        addRelationship(bindings, nodeIds, componentId, javaClass,
                Map.of("projection", PROJECTION, "kind", "java", "status", "DECLARED"));
        addRelationship(bindings, nodeIds, componentId, routine,
                Map.of("projection", PROJECTION, "kind", "oracle", "status", "DECLARED"));
        return new Projection(nodes, flows, reaches, bindings, List.copyOf(nodeIds));
    }

    private static void addNode(List<Map<String, Object>> nodes, Set<String> ids, String id,
            String kind, Map<String, Object> extra) {
        if (!ids.add(id)) {
            throw new IllegalArgumentException("Duplicate projection node: " + id);
        }
        Map<String, Object> node = new HashMap<>(extra);
        node.put("id", id);
        node.put("kind", kind);
        node.put("projection", PROJECTION);
        nodes.add(node);
    }

    private static void addRelationship(List<Map<String, Object>> relationships, Set<String> ids,
            String source, String target, Map<String, Object> properties) {
        if (!ids.contains(source) || !ids.contains(target)) {
            throw new IllegalArgumentException("Projection endpoint missing: " + source + " -> " + target);
        }
        relationships.add(Map.of("source", source, "target", target, "properties", properties));
    }

    private static Document parse(Path file) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            return factory.newDocumentBuilder().parse(file.toFile());
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new IllegalArgumentException("Cannot read projection input: " + file, e);
        }
    }

    private static List<Element> children(Element parent, String namespace, String name) {
        List<Element> result = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node instanceof Element element && name.equals(element.getLocalName())
                    && java.util.Objects.equals(namespace, element.getNamespaceURI())) {
                result.add(element);
            }
        }
        return result;
    }

    private static List<Element> descendants(Element parent, String name) {
        NodeList elements = parent.getElementsByTagName(name);
        List<Element> result = new ArrayList<>();
        for (int i = 0; i < elements.getLength(); i++) {
            result.add((Element) elements.item(i));
        }
        return result;
    }

    private static String required(Element element, String attribute) {
        String value = element.getAttribute(attribute).trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Missing " + attribute + " on " + element.getTagName());
        }
        return value;
    }

    private static String required(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing architecture property: " + key);
        }
        return value.trim();
    }

    record Projection(List<Map<String, Object>> nodes, List<Map<String, Object>> flows,
            List<Map<String, Object>> reaches, List<Map<String, Object>> bindings, List<String> nodeIds) {
    }
}
