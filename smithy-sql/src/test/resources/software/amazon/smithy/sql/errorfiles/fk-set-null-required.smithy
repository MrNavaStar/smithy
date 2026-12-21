$version: "2.0"

namespace smithy.example

use smithy.sql#references
use smithy.sql#table

@table(name: "parents")
structure Parent {
    @required
    id: String
}

@table(name: "children")
structure Child {
    @required
    id: String

    @required
    @references(table: "parents", onDelete: "setNull")
    parent: String
}