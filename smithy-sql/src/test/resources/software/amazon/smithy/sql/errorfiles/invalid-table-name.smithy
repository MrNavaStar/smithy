$version: "2.0"

namespace smithy.example

use smithy.sql#table

@table(name: "customers; DROP TABLE customers")
structure Customer {
    @required
    id: String
}