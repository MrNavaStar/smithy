$version: "2.0"

namespace smithy.example

use smithy.sql#table

@table(name: "things")
structure Thing {
    id: String
}