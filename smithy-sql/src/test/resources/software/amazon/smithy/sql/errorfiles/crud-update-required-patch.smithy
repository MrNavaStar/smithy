$version: "2.0"

namespace smithy.example

use smithy.sql#crud
use smithy.sql#table

@table(name: "things")
structure Thing {
    @required
    id: String

    fullName: String
}

structure UpdateThingInput {
    @required
    id: String

    @required
    fullName: String
}

@crud(name: "things", mode: "update")
operation UpdateThing {
    input: UpdateThingInput
    output: Thing
}