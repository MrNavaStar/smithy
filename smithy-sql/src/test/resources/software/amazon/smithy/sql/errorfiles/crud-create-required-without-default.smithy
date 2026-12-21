$version: "2.0"

namespace smithy.example

use smithy.sql#crud
use smithy.sql#table

@table(name: "things")
structure Thing {
    @required
    id: String

    @required
    name: String
}

structure CreateThingInput {
    @required
    id: String
}

@crud(name: "things", mode: "create")
operation CreateThing {
    input: CreateThingInput
    output: Thing
}