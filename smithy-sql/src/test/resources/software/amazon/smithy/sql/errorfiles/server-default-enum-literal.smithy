$version: "2.0"

namespace smithy.example

use smithy.sql#serverDefault
use smithy.sql#table

enum YesNo {
    YES = "yes"
    NO = "no"
}

@table(name: "things")
structure Thing {
    @required
    id: String

    @serverDefault({ value: "maybe" })
    yn: YesNo
}