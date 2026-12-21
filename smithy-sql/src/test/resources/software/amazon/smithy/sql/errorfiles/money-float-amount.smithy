$version: "2.0"

namespace smithy.example

use smithy.sql#table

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