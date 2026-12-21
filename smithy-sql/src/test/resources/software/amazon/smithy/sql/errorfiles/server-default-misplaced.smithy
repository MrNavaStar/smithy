$version: "2.0"

namespace smithy.example

use smithy.sql#serverDefault

structure NotTabled {
    @serverDefault({ value: "now" })
    createdAt: Timestamp
}