package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Custom kotlinx.serialization serializer for java.math.BigDecimal.
 * Encodes values as unquoted JSON numeric primitives with 2-decimal precision.
 * Decodes JSON numeric primitives directly into BigDecimal without floating-point conversion.
 */
object BigDecimalSerializer : KSerializer<BigDecimal> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("BigDecimal", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: BigDecimal) {
        val scaled = value.setScale(2, RoundingMode.HALF_UP)
        if (encoder is JsonEncoder) {
            encoder.encodeJsonElement(JsonPrimitive(scaled))
        } else {
            encoder.encodeString(scaled.toPlainString())
        }
    }

    override fun deserialize(decoder: Decoder): BigDecimal {
        return if (decoder is JsonDecoder) {
            val element = decoder.decodeJsonElement()
            BigDecimal(element.jsonPrimitive.content)
        } else {
            BigDecimal(decoder.decodeString())
        }
    }
}
