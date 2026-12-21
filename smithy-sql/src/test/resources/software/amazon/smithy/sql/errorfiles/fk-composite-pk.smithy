$version: "2.0"

namespace smithy.example

use smithy.sql#references
use smithy.sql#table

@table(name: "parents", primaryKeys: ["left", "right"])
structure Parent {
    @required
    left: String

    @required
    right: String
}

@table(name: "children")
structure Child {
    @required
    id: String

    @references(table: "parents")
    parent: String
}