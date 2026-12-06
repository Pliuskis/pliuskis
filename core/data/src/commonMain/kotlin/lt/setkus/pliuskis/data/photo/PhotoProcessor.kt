package lt.setkus.pliuskis.data.photo

interface PhotoProcessor {
    fun process(source: ByteArray): ByteArray?
}
