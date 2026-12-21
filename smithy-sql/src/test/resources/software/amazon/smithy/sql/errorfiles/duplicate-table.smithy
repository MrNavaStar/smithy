$version: "2.0"

namespace smithy.example

use smithy.sql#table

@table(name: "dupes")
structure First {
    @required
    id: String
}

@table(name: "dupes")
structure Second {
    @required
    id: String
}