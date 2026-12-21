$version: "2.0"

namespace smithy.example

use smithy.sql#money
use smithy.sql#table

@money
structure Price {
    @required
    amount: Long
}

@table(name: "things")
structure Thing {
    @required
    id: String

    price: Price
}