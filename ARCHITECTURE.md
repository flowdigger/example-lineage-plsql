# Architecture overview

The runnable customer slice accepts `POST /customers`, inserts a raw customer
through Java and JDBC, then calls the Oracle `load_customer_lineage` procedure.
The procedure reads `raw_customer` and `customer_reference`, writes
`valid_customer`, and uses it to write `merged_customer`.

```mermaid
flowchart LR
    client["POST /customers"] --> controller["CustomerIntakeController"]
    controller --> service["CustomerIntakeService"]
    service --> jdbc["JdbcRawCustomerRepository"]
    jdbc --> raw[("raw_customer")]
    service --> loader["LineageLoaderService / Repository"]
    loader --> proc["load_customer_lineage"]
    raw --> proc
    reference[("customer_reference")] --> proc
    proc --> valid[("valid_customer")]
    valid --> proc
    proc --> merged[("merged_customer")]
```

`1-architecture` models this slice in ArchiMate. Component properties declare
bindings to the Spring configuration, Java controller and Oracle procedure.
Embedded XML selects the database call and Java entrypoint for application
stitching. These declarations are not proof that the application ran.

`2-application` contains Java and Liquibase changelogs. Its Gradle task
extracts SQL into `build/projects/application/ddl/` without deploying Oracle.
`3-lineage` configures `org.flowdigger.lineage` to parse the current checkout,
derive and validate flows, stitch them with architecture, and publish
projections. SQL schema `DEMO_DSA_OWNER` maps to logical domain `dsa`.

`4-knowledge-graph` loads generated GraphML, reachability and selected stitched
architecture properties into Neo4j. Direct flows, reachability and declared
architecture bindings use distinct relationship types. `endToEndTest` imports
and verifies these outputs in an isolated Neo4j Testcontainer; the local
Compose workflow provides a queryable instance. The metadata API emulator and
legacy stub tasks remain separate. See the [README](README.md) for commands and
limitations.
