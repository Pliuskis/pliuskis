package lt.setkus.pliuskis.core.plants

enum class WindowDirection { NORTH, EAST, SOUTH, WEST, NOT_SURE }

enum class WindowDistance { ON_THE_SILL, ONE_TO_TWO_METRES, FURTHER }

enum class RoomWarmth { COOL, COMFORTABLE, WARM }

enum class DrainageHole { YES, NO, NOT_SURE }

data class PlantHome(
    val cats: Boolean = false,
    val dogs: Boolean = false,
    val children: Boolean = false,
)

data class PlantPlace(
    val window: WindowDirection? = null,
    val distance: WindowDistance? = null,
    val warmth: RoomWarmth? = null,
    val nearHeater: Boolean? = null,
    val drainageHole: DrainageHole? = null,
    val home: PlantHome? = null,
)
