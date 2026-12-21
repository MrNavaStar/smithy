$version: "2.0"

namespace smithy.example

use smithy.sql#references
use smithy.sql#table

@table(name: "as")
structure A {
    @required
    id: String

    @references(table: "bs")
    b: String
}

@table(name: "bs")
structure B {
    @required
    id: String

    @references(table: "as")
    a: String
}