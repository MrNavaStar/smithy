$version: "2.0"

namespace smithy.example

use smithy.sql#table

@table(name: "things", primaryKeys: ["nope"])
structure Thing {
    @required
    id: String
}