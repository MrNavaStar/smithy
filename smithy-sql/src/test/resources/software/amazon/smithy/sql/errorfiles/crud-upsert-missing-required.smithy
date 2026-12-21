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

structure UpsertThingInput {
    id: String
}

@crud(name: "things", mode: "upsert")
operation UpsertThing {
    input: UpsertThingInput
    output: Thing
}