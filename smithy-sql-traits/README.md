# Smithy SQL Traits

This module provides the `smithy.sql` traits that declare relational
persistence mappings directly in a Smithy model:

| Trait | Target | Purpose |
|---|---|---|
| `smithy.sql#table` | structure | Marks a structure as a persisted entity and names its table |
| `smithy.sql#column` | structure member | Column name / SQL type overrides |
| `smithy.sql#money` | structure | Monetary value object: amount as integer minor units, currency as ISO 4217 code |
| `smithy.sql#references` | structure member | Foreign key to another tabled shape |
| `smithy.sql#indexes` | structure | Secondary index declarations |
| `smithy.sql#crud` | operation | Mechanically pluggable CRUD against a tabled shape |
| `smithy.sql#serverDefault` | structure member | Server-side default applied when input omits a member |

The traits are the declarative half of spec-driven SQL: the
[`smithy-sql`](../smithy-sql) module consumes them to build a canonical
`SqlSchema` projection plan (columns, types, keys, constraints, CRUD
operations) that any language codegen can consume, and that is validated at
model-load time so invalid mappings fail the build instead of surfacing at
runtime.

See [`designs/spec-driven-sql.md`](../designs/spec-driven-sql.md) for the
full specification: derivation rules, validation contract, and the codegen
contract.

## Usage

Add the traits to your model and annotate your shapes:

```smithy
$version: "2.0"

namespace com.example.bistro

use smithy.sql#table
use smithy.sql#references
use smithy.sql#serverDefault

@table(name: "customers")
structure Customer {
    @required
    @serverDefault({ value: "uuid4" })
    id: Id

    @required
    name: String

    @required
    @references(table: "restaurants")
    homeRestaurant: Id
}
```