$version: "2.0"

namespace smithy.example

use smithy.sql#indexes
use smithy.sql#table

@table(name: "things")
@indexes(entries: [{ columns: ["nope"] }])
structure Thing {
    @required
    id: String
}