package lt.setkus.pliuskis.data.plants

private const val ACCOUNT_FOLDER = "9dc8d0a7c39b06fcd96a47e265056dec18c0863a47b9c7915e1db13873619e3d"
private const val FIRST_ID = "11111111-1111-4111-8111-111111111111"
private const val SECOND_ID = "22222222-2222-4222-8222-222222222222"

private const val FIRST_PLANT =
    """{"version":1,"id":"$FIRST_ID","speciesId":"monstera-deliciosa",""" +
        """"commonName":"Monstera","latinName":"Monstera deliciosa","basicCareOnly":false,"nickname":"Monty",""" +
        """"room":"Kitchen","createdAtMillis":1700000900000,"updatedAtMillis":1700000900000}"""

private const val SECOND_PLANT =
    """{"version":1,"id":"$SECOND_ID","speciesId":"zamioculcas-zamiifolia",""" +
        """"commonName":null,"latinName":"Zamioculcas zamiifolia","basicCareOnly":true,"nickname":null,""" +
        """"room":null,"createdAtMillis":1700000000000,"updatedAtMillis":1700000000000}"""

internal val VERSION_1_FIXTURE: Map<String, ByteArray> =
    mapOf(
        "$ACCOUNT_FOLDER/$FIRST_ID.json" to FIRST_PLANT.encodeToByteArray(),
        "$ACCOUNT_FOLDER/$FIRST_ID.jpg" to
            byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3),
        "$ACCOUNT_FOLDER/$SECOND_ID.json" to SECOND_PLANT.encodeToByteArray(),
    )
