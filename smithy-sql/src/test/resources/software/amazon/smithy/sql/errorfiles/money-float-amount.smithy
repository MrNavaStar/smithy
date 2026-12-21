$version: "2.0"

namespace smithy.example

use smithy.sql#money
use smithy.sql#table

@money
structure Money {
    @required
    amount: Float

    @required
    currency: String
}

@table(name: "things")
structure Thing {
    @required
    id: String

    price: Money
}