$version: "2.0"

namespace smithy.example

use smithy.sql#table

@table(name: "things")
structure Thing {
    @required
    id: String

    x: X
}

structure X {
    y: Y
}

structure Y {
    z: X
}