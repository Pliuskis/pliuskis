package lt.setkus.pliuskis.data.integrity

fun interface IntegrityProof {
    suspend fun tokenFor(requestHash: String): String?
}
