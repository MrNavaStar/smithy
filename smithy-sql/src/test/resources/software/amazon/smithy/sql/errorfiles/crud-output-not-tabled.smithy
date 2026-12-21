$version: "2.0"

namespace smithy.example

use smithy.sql#crud

structure Thing {
    @required
    id: String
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