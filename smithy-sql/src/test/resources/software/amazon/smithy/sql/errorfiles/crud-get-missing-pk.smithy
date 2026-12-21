$version: "2.0"

namespace smithy.example

use smithy.sql#crud
use smithy.sql#table

@table(name: "things")
structure Thing {
    @required
    id: String
}

structure GetThingInput {
    other: String
}

@crud(name: "things", mode: "get")
operation GetThing {
    input: GetThingInput
    output: Thing
}