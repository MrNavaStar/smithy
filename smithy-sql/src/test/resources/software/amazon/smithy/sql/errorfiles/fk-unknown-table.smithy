$version: "2.0"

namespace smithy.example

use smithy.sql#references
use smithy.sql#table

@table(name: "things")
structure Thing {
    @required
    id: String

    @references(table: "nope")
    other: String
}