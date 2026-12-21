$version: "2.0"

namespace smithy.example

use smithy.sql#serverDefault
use smithy.sql#table

@table(name: "things")
structure Thing {
    @required
    @serverDefault({ value: "uuid4" })
    id: String
}