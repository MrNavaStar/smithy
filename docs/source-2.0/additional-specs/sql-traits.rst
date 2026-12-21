.. _sql-traits:

==================
Smithy SQL traits
==================

Smithy SQL traits let a model declare how its shapes persist to a relational
database. The traits are the single source of truth for the storage mapping:
column names, nullability, primary keys, foreign keys, indexes, server-side
defaults, and CRUD semantics are all declared in the model, validated at build
time, and emitted as deterministic DDL by the ``smithy-sql`` module.

The mapping is designed to fail loudly. Every decision that cannot be mapped
(e.g., a member that targets a union, a foreign key that does not resolve, or a
CRUD operation whose input cannot satisfy the mode's contract) is a model
validation error, so nothing is silently skipped or deferred to runtime.

The traits are defined in the ``smithy.sql`` namespace and provided by the
``smithy-sql-traits`` package. They describe the schema only; they do not
define wire protocols or generate service operations on their own.

.. contents::
    :local:
    :depth: 1

--------------
Type mapping
--------------

A structure shape with the ``smithy.sql#table`` trait becomes a table, and each
of its members becomes one or more columns. The following Smithy types map to
PostgreSQL types:

.. list-table::
    :header-rows: 1
    :widths: 30 70

    * - Smithy type
      - SQL type
    * - ``string`` constrained to a UUID pattern (or ``uuid``-typed)
      - ``uuid``
    * - ``string``
      - ``text``; ``varchar(n)`` when ``@length`` has equal ``min`` and ``max``
    * - ``byte``, ``short``, ``integer``
      - ``integer``
    * - ``long``
      - ``bigint``
    * - ``boolean``
      - ``boolean``
    * - ``timestamp``
      - ``timestamptz``
    * - ``float``
      - ``real``
    * - ``double``
      - ``double precision``
    * - ``blob``
      - ``bytea``
    * - ``document``, ``list``, ``set``, ``map``
      - ``jsonb``
    * - ``enum``
      - ``text`` with a ``CHECK`` constraint over the wire values
    * - ``intEnum``
      - ``integer`` with a ``CHECK`` constraint over the wire values

A ``@required`` member produces a ``NOT NULL`` column; an optional member
produces a nullable column. A member that targets a non-tabled structure shape
is *flattened*: each of its members becomes a column prefixed with the
snake_case form of the outer member's name (or its ``@smithy.sql#column``
``name`` override when set).

A structure marked with ``@smithy.sql#money`` follows a monetary convention:
its ``amount`` member must be an ``integer`` or ``long`` (floats are rejected)
and is emitted as ``bigint`` minor units, and its ``currency`` member must be
a ``string`` and is emitted as ``char(3)`` (an ISO 4217 code) unless
overridden.

Anything that cannot be mapped — a member targeting a tabled shape, a union, a
collection of tabled shapes, ``BigInteger``/``BigDecimal``, or an unmapped type
— is a model error.

.. smithy-trait:: smithy.sql#table
    :package: smithy-sql-traits
.. _smithy-sql-table-trait:

-----------------
``table`` trait
-----------------

Summary
    Marks a structure shape as a persisted entity and names the SQL table that stores it.
Trait selector
    ``structure``
Value type
    ``map``

The tabled shape is the single source of truth for an entity. The following
members are supported:

.. list-table::
    :header-rows: 1
    :widths: 15 15 70

    * - Property
      - Type
      - Description
    * - name
      - ``string``
      - **Required.** The name of the SQL table. Table names are stable
        identifiers: renaming a table is a migration, not a refactor.
    * - schema
      - ``string``
      - An optional schema qualifier (e.g., ``"app"``). When set, the table is
        emitted as ``<schema>.<name>``.
    * - primaryKeys
      - ``list`` of ``string``
      - The names of the structure members that form the primary key. Each
        entry must be a member of the shape, must be ``@required``, and must
        expand to exactly one column. Defaults to the member named ``id``.

.. code-block:: smithy

    use smithy.sql#table

    @table(name: "restaurants")
    structure Restaurant {
        @required
        id: Id

        @required
        name: String
    }

Composite primary keys are supported by listing multiple member names:

.. code-block:: smithy

    @table(name: "orders", primaryKeys: ["customer", "menuItem"])
    structure Order {
        @required
        customer: Id

        @required
        menuItem: Id
    }

.. smithy-trait:: smithy.sql#column
    :package: smithy-sql-traits
.. _smithy-sql-column-trait:

------------------
``column`` trait
------------------

Summary
    Overrides how a member of a tabled shape maps to a column.
Trait selector
    ``structure > member``
Value type
    ``map``

.. list-table::
    :header-rows: 1
    :widths: 15 15 70

    * - Property
      - Type
      - Description
    * - name
      - ``string``
      - The column name. Defaults to the snake_case form of the member name
        (e.g., ``createdAt`` becomes ``created_at``).
    * - sqlType
      - ``string``
      - A full SQL type override (e.g., ``"char(3)"``, ``"jsonb"``,
        ``"numeric(12,2)"``). When set, the derived type is ignored. The value
        is dialect-specific.

.. code-block:: smithy

    use smithy.sql#column

    structure Customer {
        @column(name: "email")
        @length(min: 3, max: 254)
        emailAddress: String

        @column(sqlType: "smallint")
        loyaltyPoints: Integer
    }

.. smithy-trait:: smithy.sql#money
    :package: smithy-sql-traits
.. _smithy-sql-money-trait:

---------------
``money`` trait
---------------

Summary
    Marks a structure shape as a monetary value object.
Trait selector
    ``structure``
Value type
    Annotation trait.

The trait opts the shape into the portable monetary mapping regardless of its
name: its ``amount`` member must be integral (floats are rejected) and is
emitted as ``bigint`` minor units, and its ``currency`` member must be a
``string`` and is emitted as ``char(3)`` (an ISO 4217 code) unless overridden
with ``@smithy.sql#column``. Both members are required: a ``@money`` shape
missing either, or whose ``amount`` targets a float, is a model error.

The mapping is deliberately dialect-agnostic — it never relies on a
database-native money type — so the same model persists cleanly on every
supported dialect.

.. code-block:: smithy

    use smithy.sql#money

    @money
    structure Price {
        @required
        amount: Long

        @required
        currency: String
    }

.. smithy-trait:: smithy.sql#references
    :package: smithy-sql-traits
.. _smithy-sql-references-trait:

----------------------
``references`` trait
----------------------

Summary
    Declares a foreign key from a member of a tabled shape to another tabled shape.
Trait selector
    ``structure > member``
Value type
    ``map``

.. list-table::
    :header-rows: 1
    :widths: 15 15 70

    * - Property
      - Type
      - Description
    * - table
      - ``string``
      - **Required.** The name of the referenced table, as declared by its
        ``@smithy.sql#table`` trait. Matching is case-insensitive.
    * - column
      - ``string``
      - The name of the member of the referenced shape. Defaults to ``id``.
    * - onDelete
      - ``OnDelete``
      - The ``ON DELETE`` behavior. Defaults to ``restrict``.

In version 1 of this specification, the referenced member must be the
single-column primary key of the referenced shape. Foreign keys that target
composite keys or non-key columns are model errors, and foreign key cycles of
two or more tables are rejected (self-references are allowed).

The ``OnDelete`` enum has the following values:

.. list-table::
    :header-rows: 1
    :widths: 20 80

    * - Value
      - Meaning
    * - ``restrict``
      - Prevent deletion of a referenced row that is still referenced
        (PostgreSQL ``RESTRICT``). The default.
    * - ``cascade``
      - Delete referencing rows when the referenced row is deleted
        (PostgreSQL ``CASCADE``).
    * - ``setNull``
      - Set the referencing column to null when the referenced row is deleted
        (PostgreSQL ``SET NULL``). The referencing column must be nullable.

.. code-block:: smithy

    use smithy.sql#references

    structure Customer {
        @required
        @references(table: "restaurants")
        homeRestaurant: Id

        @references(table: "restaurants", onDelete: "setNull")
        favoriteRestaurant: Id
    }

.. smithy-trait:: smithy.sql#indexes
    :package: smithy-sql-traits
.. _smithy-sql-indexes-trait:

-------------------
``indexes`` trait
-------------------

Summary
    Declares secondary indexes on a tabled shape.
Trait selector
    ``structure``
Value type
    ``list`` of index entries

Each entry supports the following members:

.. list-table::
    :header-rows: 1
    :widths: 15 15 70

    * - Property
      - Type
      - Description
    * - name
      - ``string``
      - The name of the index. Defaults to a name derived from the table name
        and the indexed columns (e.g., ``customers_email_idx``).
    * - columns
      - ``list`` of ``string``
      - **Required.** The names of the members that form the index, in order.
        Each entry must be a member of the shape that expands to exactly one
        column.
    * - unique
      - ``boolean``
      - Whether the index enforces uniqueness. A unique index doubles as the
        deduplication invariant for the columns it covers.

.. code-block:: smithy

    use smithy.sql#indexes

    @table(name: "customers")
    @indexes([{ columns: ["emailAddress"], unique: true }])
    structure Customer {
        @required
        id: Id

        @length(min: 3, max: 254)
        emailAddress: String
    }

.. smithy-trait:: smithy.sql#crud
    :package: smithy-sql-traits
.. _smithy-sql-crud-trait:

----------------
``crud`` trait
----------------

Summary
    Marks an operation as mechanically pluggable CRUD against a tabled shape.
Trait selector
    ``operation``
Value type
    ``map``

.. list-table::
    :header-rows: 1
    :widths: 15 15 70

    * - Property
      - Type
      - Description
    * - name
      - ``string``
      - **Required.** The name of the table the operation CRUDs. Must match the
        table name declared by the output shape's ``@smithy.sql#table`` trait.
    * - mode
      - ``CrudMode``
      - **Required.** The CRUD mode the operation implements.

The ``CrudMode`` enum has the following values:

.. list-table::
    :header-rows: 1
    :widths: 20 80

    * - Value
      - Contract
    * - ``create``
      - Insert a row from the operation input. Required table members that the
        input does not provide must have a ``@smithy.sql#serverDefault``.
    * - ``get``
      - Look up exactly one row by the primary key.
    * - ``update``
      - Patch the columns named by the optional input members of an existing
        row identified by the primary key.
    * - ``upsert``
      - Insert the row when it does not exist, otherwise patch the columns
        named by the input.

The trait is a model-level claim about an operation's semantics, validated
independently of any code generator:

* The output shape must have the ``@smithy.sql#table`` trait, and ``name``
  must match that shape's table name.
* The input shape must not be ``smithy.api#Unit``, and every input member must
  map to a member of the tabled shape (by name).
* ``get``, ``update``, and ``upsert`` inputs must cover the primary key.
* ``update`` inputs must only patch optional (non-``@required``) members.
* ``create`` and ``upsert``: required table members absent from the input must
  have a ``@smithy.sql#serverDefault``.

.. code-block:: smithy

    use smithy.sql#crud

    structure GetCustomerInput {
        @required
        id: Id
    }

    @crud(name: "customers", mode: "get")
    operation GetCustomer {
        input: GetCustomerInput
        output: Customer
    }

.. smithy-trait:: smithy.sql#serverDefault
    :package: smithy-sql-traits
.. _smithy-sql-server-default-trait:

-------------------------
``serverDefault`` trait
-------------------------

Summary
    Applies a server-side default to a member of a tabled shape.
Trait selector
    ``structure > member``
Value type
    ``map``

.. list-table::
    :header-rows: 1
    :widths: 15 15 70

    * - Property
      - Type
      - Description
    * - value
      - ``string``
      - **Required.** The default value: ``uuid4``, ``now``, or a literal.

The ``value`` member is one of:

* ``uuid4`` — generates a random UUID. Only valid on members that map to UUID
  columns.
* ``now`` — fills in the current timestamp. Only valid on members that map to
  timestamp columns.
* Any other string — a literal default, validated against the member's target
  shape at build time (enum membership, integer/boolean parsing, UUID format,
  timestamp parsing, JSON parsing).

Generators emit a SQL ``DEFAULT`` clause for literal defaults; computed defaults
(``uuid4``, ``now``) are filled by generated code and do not emit a database
default. A ``serverDefault`` may only be applied to members of shapes with the
``@smithy.sql#table`` trait.

.. code-block:: smithy

    use smithy.sql#serverDefault

    structure Order {
        @required
        customer: Id

        @required
        menuItem: Id

        @serverDefault({ value: "pending" })
        status: OrderStatus

        @serverDefault({ value: "true" })
        isRefundable: Boolean
    }

------------
DDL output
------------

The ``smithy-sql`` module provides a ``sqlSchema`` smithy-build plugin that
plans the schema of the projected model and writes it to ``sql-schema.json``.
When the ``ddlPath`` setting is configured, the plugin also emits DDL for the
schema (the ``dialect`` setting selects the SQL dialect and currently only
``postgres`` is supported).

DDL emission is emit-only: the output is a committed migration artifact that is
drift-checked against the model, not something the build applies to a database.
Table order respects foreign key dependencies, identifiers are quoted only when
the dialect requires it, and money is always integer minor units plus an ISO
4217 currency code — never floating point.

.. code-block:: json

    {
        "plugins": {
            "sqlSchema": {
                "dialect": "postgres",
                "ddlPath": "db/migrations/0001_init.sql"
            }
        }
    }