$version: "2.0"

namespace smithy.example

use smithy.sql#table

@table(name: "things", primaryKeys: ["loc"])
structure Thing {
    @required
    loc: Loc
}

structure Loc {
    @required
    city: String
}