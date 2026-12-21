$version: "2.0"

namespace smithy.sql

/// Marks a structure shape as a persisted entity and names the SQL table that
/// stores it.
///
/// A tabled shape is the single source of truth for an entity: code generators
/// derive the table's columns, nullability, and constraints from the shape and
/// its members, so the mapping between the API/domain type and the storage type
/// is reviewable in the model rather than buried in generator code.
///
/// Derivation rules (see the Smithy SQL specification for details):
///
/// * One column is derived per member, named with the snake_case form of the
///   member name unless `@smithy.sql#column` overrides it.
/// * A member that is `@required` produces a `NOT NULL` column.
/// * Members that target non-tabled structure shapes are flattened into
///   prefixed columns (e.g., a `total: Money` member produces `total_amount`
///   and `total_currency` columns).
/// * Members that target enums produce constrained text columns.
///
/// Every member of the shape must be mappable to a column. Members that target
/// tabled shapes, unions, or other unsupported shapes are model errors.
@trait(selector: "structure")
structure table {
    /// The name of the SQL table that stores the entity.
    ///
    /// Table names are stable identifiers: renaming a table is a migration,
    /// not a refactor, and generated DDL references this name.
    @required
    name: String

    /// An optional schema qualifier for the table (e.g., `"app"`). When set,
    /// generators qualify the table as `<schema>.<name>`.
    schema: String

    /// The names of the structure members that form the table's primary key.
    ///
    /// Each entry MUST be the name of a member of the tabled shape, and each
    /// of those members MUST be `@required` and MUST expand to exactly one
    /// column. When this member is not set, the primary key defaults to the
    /// member named `id`; if the shape has no `id` member, the model is
    /// invalid.
    primaryKeys: StringList
}

/// Overrides how a member of a `@smithy.sql#table` shape maps to a column.
@trait(selector: "structure > member")
structure column {
    /// The name of the column. Defaults to the snake_case form of the member
    /// name (e.g., `createdAt` becomes `created_at`). When the member is
    /// flattened from a nested structure, this name is appended to the
    /// flattening prefix.
    name: String

    /// A full SQL type override for the column (e.g., `"char(3)"`, `"jsonb"`,
    /// `"numeric(12,2)"`). When set, the type derived from the member's target
    /// shape is ignored by DDL generators. The value is dialect-specific.
    sqlType: String
}

/// Marks a structure shape as a monetary value object.
///
/// The trait opts the shape into the portable monetary mapping regardless of
/// the shape's name: the `amount` member must be an `integer`, `long`, `byte`,
/// or `short` (floats are rejected) and is persisted as integer minor units,
/// and the `currency` member must be a `string` and is persisted as a
/// 3-character ISO 4217 code. User-provided `@smithy.sql#column` overrides win.
///
/// The mapping is deliberately dialect-agnostic — it never relies on a
/// database-native money type — so the same model persists cleanly on every
/// supported dialect.
@trait(selector: "structure")
structure money {}

/// Declares a foreign key from a member of a `@smithy.sql#table` shape to a
/// column of another tabled shape. The build fails if the referenced table is
/// not tabled or the referenced member does not exist.
///
/// In version 1 of this specification, the referenced member MUST be the
/// single-column primary key of the referenced shape; foreign keys that
/// target composite keys or non-key columns are model errors.
@trait(selector: "structure > member")
structure references {
    /// The name (as declared by `@smithy.sql#table`) of the referenced table.
    /// Matching is case-insensitive.
    @required
    table: String

    /// The name of the member of the referenced shape that this foreign key
    /// points at. Defaults to `id`.
    column: String

    /// The `ON DELETE` behavior of the foreign key. Defaults to `restrict`.
    onDelete: OnDelete
}

/// Declares secondary indexes on a `@smithy.sql#table` shape.
///
/// The trait value is a list of index entries; each entry names the members
/// that form the index, in order.
///
/// A unique index doubles as the deduplication invariant for the columns it
/// covers; generators rely on it to make upsert-style operations well-defined.
@trait(selector: "structure")
list indexes {
    member: IndexEntry
}

/// One index declaration within `@smithy.sql#indexes`.
@private
structure IndexEntry {
    /// The name of the index. Defaults to a name derived from the table name
    /// and the indexed columns (e.g., `customers_email_idx`).
    name: String

    /// The names of the members that form the index, in order. Each entry MUST
    /// be the name of a member of the tabled shape that expands to exactly one
    /// column.
    @required
    columns: StringList

    /// Whether the index enforces uniqueness.
    unique: Boolean
}

/// The list member type used by `@smithy.sql#table` and
/// `@smithy.sql#indexes` to name shape members.
@private
list StringList {
    member: String
}

/// The CRUD modes supported by `@smithy.sql#crud`.
///
/// Each mode defines a contract that every conforming code generator must
/// implement identically:
///
/// * `create`: insert a row from the operation input; required table members
///   that the input does not provide must have a `@smithy.sql#serverDefault`.
/// * `get`: look up exactly one row by the primary key; a missing row maps to
///   the operation's first non-InternalError declared error (or an internal
///   error if none is declared).
/// * `update`: patch the columns named by the (optional) input members of an
///   existing row identified by the primary key; NOT NULL columns are only
///   overwritten when present in the input.
/// * `upsert`: insert the row when it does not exist, otherwise patch the
///   columns named by the input; server-managed fields are refreshed on the
///   update path but never wiped.
enum CrudMode {
    /// Insert a new row.
    CREATE = "create"

    /// Look up a single row by primary key.
    GET = "get"

    /// Patch the optional members of an existing row.
    UPDATE = "update"

    /// Insert a new row or patch an existing one.
    UPSERT = "upsert"
}

/// The `ON DELETE` behaviors supported by `@smithy.sql#references`.
enum OnDelete {
    /// Prevent deletion of a referenced row that is still referenced
    /// (PostgreSQL `RESTRICT`). This is the default.
    RESTRICT = "restrict"

    /// Delete referencing rows when the referenced row is deleted
    /// (PostgreSQL `CASCADE`).
    CASCADE = "cascade"

    /// Set the referencing column to null when the referenced row is deleted
    /// (PostgreSQL `SET NULL`). The referencing column must be nullable.
    SET_NULL = "setNull"
}

/// Marks an operation as mechanically pluggable CRUD against a tabled shape.
///
/// The trait is a model-level claim about an operation's semantics: it is
/// validated independently of any code generator, and conforming generators
/// implement the mode's contract (see `@smithy.sql#CrudMode`) identically.
///
/// Preconditions enforced at build time:
///
/// * The operation's output shape MUST be a `@smithy.sql#table` shape, and
///   `name` MUST match that shape's table name.
/// * The operation's input shape MUST NOT be `smithy.api#Unit`, and every
///   input member MUST map to a member of the tabled shape.
/// * `get`, `update`, and `upsert` inputs MUST cover the primary key.
/// * `update` inputs MUST only patch optional (non-`@required`) members.
/// * `create` and `upsert`: required members of the tabled shape that are
///   absent from the input MUST have a `@smithy.sql#serverDefault`.
@trait(selector: "operation")
structure crud {
    /// The name of the table the operation CRUDs. MUST match the table name
    /// declared by the output shape's `@smithy.sql#table` trait.
    @required
    name: String

    /// The CRUD mode the operation implements.
    @required
    mode: CrudMode
}

/// Applies a server-side default to a member of a `@smithy.sql#table` shape:
/// when a client omits the member, the server fills it in before persisting.
///
/// The `value` member is either:
///
/// * The reserved value `uuid4`: generates a random UUID. Only valid on
///   members that map to UUID columns (e.g., strings constrained by a UUID
///   pattern).
/// * The reserved value `now`: fills in the current timestamp. Only valid on
///   members that map to timestamp columns.
/// * Any other string: a literal default, validated against the member's
///   target shape at build time (enum membership, integer/boolean parsing,
///   UUID format).
///
/// Generators emit a SQL `DEFAULT` clause for literal defaults; computed
/// defaults (`uuid4`, `now`) are filled by generated code and do not emit a
/// database default.
@trait(selector: "structure > member")
structure serverDefault {
    /// The default value: `uuid4`, `now`, or a literal validated against the
    /// member's target shape.
    @required
    value: String
}
