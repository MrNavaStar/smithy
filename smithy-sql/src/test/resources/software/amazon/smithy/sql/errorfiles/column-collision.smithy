$version: "2.0"

namespace smithy.example

use smithy.sql#column
use smithy.sql#table

@table(name: "things")
structure Thing {
    @required
    id: String

    @column(name: "x")
    a: String

    @column(name: "x")
    b: String
}