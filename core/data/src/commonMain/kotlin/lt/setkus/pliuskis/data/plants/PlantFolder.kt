package lt.setkus.pliuskis.data.plants

internal interface PlantFolder {
    fun names(directory: String): List<String>

    fun read(path: String): ByteArray?

    fun write(
        path: String,
        bytes: ByteArray,
    )

    fun delete(path: String)
}
