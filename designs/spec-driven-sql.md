# Spec-driven SQL for Smithy

* **Authors**: Smithy team
* **Created**: 2026-12-19
* **Last updated**: 2026-12-19

## Abstract

This proposal introduces spec-driven SQL to the Smithy repository: a set of
model traits (`smithy-sql-traits`) and a build-time toolchain (`smithy-sql`)
that derive a relational schema from a Smithy model, validate the mapping
loudly at build time, and emit deterministic DDL. Generated persistence code
(consumers such as smithy-rs) implements the declared mapping instead of
inventing one.

## Motivation

Persistence metadata is usually scattered across generator internals, ORM
annotations, or hand-written migration files, and the mapping between a model
and a database is discovered at runtime rather than reviewed in the model.
This leads to three recurring problems:

1. **Silent mapping decisions.** A generator quietly picks a type, a nullable
   column, or a missing default, and the surprise surfaces in production.
2. **Drift.** The committed migration artifact and the model diverge because
   nothing checks them against each other at build time.
3. **Inconsistent CRUD semantics.** Two generators implement "upsert"
   differently because the contract was never written down.

Smithy's answer to all three is the same: declare the mapping in the model,
validate it at build time, and emit deterministic artifacts.

## Proposal

Two new modules, plus a test corpus:

* **`smithy-sql-traits`** — the trait definitions (`@smithy.sql#table`,
  `@smithy.sql#column`, `@smithy.sql#references`, `@smithy.sql#indexes`,
  `@smithy.sql#crud`, `@smithy.sql#serverDefault`, and the `CrudMode` /
  `OnDelete` enums) plus their Java trait classes. Definitions only; no
  validation logic lives here.
* **`smithy-sql`** — the projection model (`SqlSchema`, `SqlTable`,
  `SqlColumn`, `SqlForeignKey`, `SqlIndex`, `SqlCrudOperation`), the planner
  (`SqlSchemaPlanner`), the model validator (`SqlModelValidator`, event id
  `SqlSchema`), the dialect-driven DDL emitter (PostgreSQL, SQLite, MySQL),
and the `sqlSchema` smithy-build
  plugin.
* **`smithy-sql-test-model`** — a `com.example.bistro` model corpus that
  exercises every feature of the specification, used by the tests of both
  modules.

Code generation from the planned schema (e.g., smithy-rs Rust codegen) is
explicitly out of scope for this repository; the modules produce the schema
projection and DDL that any generator can consume.

### Design principles

* **Fail loudly at build time.** Every unmappable decision — a member that
  targets a union, a foreign key that does not resolve, a CRUD input that
  cannot satisfy the mode's contract — is a validation error with event id
  `SqlSchema`. Nothing is silently skipped, and nothing is deferred to runtime.
* **Emit-only DDL.** The DDL is a committed migration artifact that is
  drift-checked against the model. Nothing in this repository applies DDL to a
  database.
* **Determinism.** The same model always produces byte-identical
  `sql-schema.json` and DDL output: tables are topologically ordered by
  foreign key dependencies with alphabetical tie-breaking, columns follow
  projection order, and indexes follow table order.
* **Money is never a float.** Monetary values are integer minor units plus an
  ISO 4217 currency code.

### Traits

`@smithy.sql#table` (structure) marks a shape as a persisted entity and names
the table; `@smithy.sql#column` (structure > member) overrides a member's
column name or SQL type; `@smithy.sql#money` (structure) marks a monetary
value object; `@smithy.sql#references` (structure > member) declares a foreign
key; `@smithy.sql#indexes` (structure) declares secondary indexes;
`@smithy.sql#crud` (operation) declares CRUD semantics;
`@smithy.sql#serverDefault` (structure > member) declares server-side defaults.

The trait named `serverDefault` rather than `default` to avoid colliding with
the prelude's `smithy.api#default` trait, which serves a different purpose
(protocol deserialization defaults).

### Column derivation

* One column per member, named with the snake_case form of the member name
  unless `@smithy.sql#column` overrides it.
* `@required` members produce `NOT NULL` columns; optional members produce
  nullable columns.
* Type mapping: UUID-pattern strings → `uuid`; strings → `text` (or
  `varchar(n)` when `@length` has equal min and max); byte/short/integer →
  `integer`; long → `bigint`; boolean → `boolean`; timestamp → `timestamptz`;
  document/list/set/map → `jsonb`; enums → `text` with a `CHECK` constraint
  over the wire values in declaration order; int enums → `integer` with a
  `CHECK` constraint.
* UUID detection is a heuristic: a string shape (or member) whose `@pattern`
  accepts a canonical lowercase UUID is treated as a UUID. `@column.sqlType`
  is the escape hatch.
* Members targeting non-tabled structures are flattened into prefixed columns
  (snake_case prefix, trailing underscore). Recursive flattening, members
  targeting tabled shapes, unions, and collections of tabled shapes are
  errors. Column name collisions within a table are errors.
* A structure marked `@money` is a monetary value object: `amount` must be
  integer or long (floats are errors) and becomes `bigint`; `currency` must be
  string and becomes `char(3)`. User `@column.sqlType` overrides win.

### Primary keys, foreign keys, indexes

* Primary keys are member names; the default is `["id"]`. Every PK member must
  be `@required` and must expand to exactly one column (no flattened PKs).
  Composite PKs are allowed.
* Foreign keys resolve their table case-insensitively against declared table
  names. In v1 the referenced member must be the target's single-column PK
  member (default `column: "id"`). Self-references are allowed; cycles of
  length ≥ 2 are errors because they make inline constraint ordering
  unsatisfiable. `onDelete: setNull` requires a nullable column.
* Index entries name members that must each expand to exactly one column;
  index names default to `<table>_<cols>_idx` and duplicates are errors.

### Server defaults

`@smithy.sql#serverDefault` takes either a computed value (`uuid4` — only on
UUID columns; `now` — only on timestamp columns) or a literal validated per
kind at build time (enum membership, integer/boolean parsing, UUID format,
timestamp parsing, JSON parsing; BLOB literals are errors). DDL emits a
`DEFAULT` clause only for literals; computed defaults are server-fill only.
The trait may only be applied to members of `@table` shapes — a placement check
performed in the planner (not via trait selector enforcement) so the event id
stays `SqlSchema`.

### CRUD contracts

`@smithy.sql#crud` is a model-level claim validated independently of any
generator. Preconditions: the output shape must be tabled and `name` must
match its table name; the input must be a non-`Unit` structure whose members
map by name to table members; `get`/`update`/`upsert` inputs must cover the
PK; `update` inputs may only patch optional (non-required, non-PK) members;
`create`/`upsert` require required table members to be present in the input or
have a `serverDefault`.

### Build plugin

The `sqlSchema` plugin always writes `sql-schema.json`
(`{"version": 1, "tables": [...], "crud": [...]}`) and, when the `ddlPath`
setting is configured, emits DDL to that path. The `dialect` setting selects
the SQL dialect (`postgres` is the default; `sqlite` and `mysql` are
also supported). Planning failures are
wrapped in `SmithyBuildException`.

## Smithy 1.0 → 2.0

No impact. The traits live in a new `smithy.sql` namespace and are additive.

## FAQ

### Why is validation in `smithy-sql` rather than enforced by trait selectors?

Trait selectors can enforce shape-type targets but not semantic rules (PK
requiredness, FK resolution, CRUD contracts). Keeping all planning logic in
one place lets every issue share the event id `SqlSchema` and the same
message style, and lets the planner be reused by the validator, the plugin,
and downstream generators without duplicating rules.

### Why emit DDL instead of applying migrations?

Applying migrations requires credentials, target environments, and state
management that a build tool should not own. Emit-only DDL keeps the artifact
reviewable and committed, and lets CI drift-check it against the model.

### Why is `serverDefault` not named `default`?

The prelude already defines `smithy.api#default` for protocol deserialization
defaults. Reusing the name would collide in the IDL and confuse the two
concepts; `serverDefault` names the behavior (the server fills the value when
the client omits it).

### Why are FK cycles rejected?

DDL emission inlines foreign key constraints in `CREATE TABLE` statements and
orders tables topologically so that references resolve. A cycle of two or more
tables makes that ordering unsatisfiable. Self-references are allowed because
they do not constrain ordering.