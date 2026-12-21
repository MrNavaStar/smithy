$version: "2.0"

namespace smithy.example

use smithy.sql#table

@table(name: "things")
structure Thing {
    @required
    id: String

    t: Other
}

@table(name: "others")
structure Other {
    @required
    id: String
}