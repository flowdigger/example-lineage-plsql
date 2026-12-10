# 4-knowledge-graph

Knowledge-graph module exposes two separate capabilities:

1. Generated lineage projection and verification (Neo4j).
2. Collibra-emulator style metadata ingestion API.

The projection imports published GraphML direct flows, computed reachability,
and selected architecture/configuration bindings from the stitched
application. It uses `ExampleLineageNode` nodes and separate
`EXAMPLE_LINEAGE_FLOW`, `EXAMPLE_LINEAGE_REACHES` and
`EXAMPLE_LINEAGE_BINDING` relationships. Bindings are declared metadata;
reachability is a closure, not direct flow. The import replaces only
relationships owned by this projection and removes obsolete nodes only when
they have no remaining relationships. The API uses separate `Asset` nodes; it
does not automatically expose this projection.

## API surface

```text
POST /api/assets
GET  /api/assets/{id}
GET  /api/assets
POST /api/relationships
GET  /api/relationships
POST /api/lineage
POST /api/validation
```

## Concept model

The metadata API can store both technical lineage and governance metadata.

- Technical view: `READS`, `WRITES`, `CALLS`, `CONTAINS`
- Catalog view: `BELONGS_TO`, `OWNED_BY`, `DESCRIBES`, `PART_OF`, `SAME_AS`

Asset type set:

```text
TABLE, COLUMN, PROCEDURE, JOB, DOMAIN, BUSINESS_TERM, COMMUNITY, PERSON
```

Validation rules include:

- unknown asset type
- empty name
- missing source system
- missing domain for domain-bound asset types
- invalid relationship definitions

## Fast local verification

Run module tests only:

```bash
./gradlew :knowledgeGraph:test
```

Load generated lineage into the example local Neo4j instance:

```bash
export NEO4J_PASSWORD='<choose-a-local-password>'
docker compose -f 4-knowledge-graph/compose.yaml up -d --wait
./gradlew loadKnowledgeGraph
docker compose -f 4-knowledge-graph/compose.yaml down
```

`./gradlew verifyKnowledgeGraph` uses a disposable Neo4j Testcontainer to
verify generated artifacts. The older `*StubData` and `verifyKnowledgeGraphModel`
tasks remain separate stub-based smoke tests.
