package mittag.tichu.infra.rest

import mittag.tichu.domain.MatchTotals
import tools.jackson.core.JsonGenerator
import tools.jackson.databind.SerializationContext
import tools.jackson.databind.ValueSerializer

/**
 * Writes a Match's [MatchTotals] as the array `[side0, side1]`, the shape the Match's progress and the Play's details
 * have always had on the wire. The domain keeps the named type; only the JSON is an array.
 */
internal class MatchTotalsSerializer : ValueSerializer<MatchTotals>() {

    override fun serialize(value: MatchTotals, gen: JsonGenerator, ctxt: SerializationContext) {
        gen.writeStartArray()
        gen.writeNumber(value.side0)
        gen.writeNumber(value.side1)
        gen.writeEndArray()
    }
}
