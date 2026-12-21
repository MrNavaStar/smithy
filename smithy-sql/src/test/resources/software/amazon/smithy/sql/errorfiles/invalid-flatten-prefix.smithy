$version: "2.0"

namespace smithy.example

use smithy.sql#table
use smithy.sql#column

@table(name: "widgets")
structure Widget {
    @required
    id: String

    @column(name: "bad prefix")
    address: Address
}

structure Address {
    city: String
}