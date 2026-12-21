$version: "2.0"

namespace smithy.example

use smithy.sql#serverDefault
use smithy.sql#table

@table(name: "things")
structure Thing {
    @required
    id: String

    @serverDefault({ value: "now" })
    createdAt: Integer
}