package com.cartogenesis.worldgen.pipeline

/** TH1 prototype: the extra fields a history run leaves for the design probe. Never shipped. */
object TectonicHistoryProbe {
    class Extra {
        val floats = LinkedHashMap<String, FloatArray>()
        val ints = LinkedHashMap<String, IntArray>()
    }
    var last: Extra? = null
}
