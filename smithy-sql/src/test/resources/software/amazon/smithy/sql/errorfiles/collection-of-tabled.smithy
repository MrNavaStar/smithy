$version: "2.0"

namespace smithy.example

use smithy.sql#table

@table(name: "others")
structure Other {
    @required
    id: String
}

list OtherList {
    member: Other
}

@table(name: "things")
structure Thing {
    @required
    id: String

    items: OtherList
}