package lt.setkus.pliuskis.core.presentation.control

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.systemstate.SystemState
import kotlin.time.Instant

// Today's thresholds: a reading below 5 is low; 5 itself is not.
private const val THRESHOLD = 5f
private const val BELOW_THRESHOLD = 4.99f
private const val ABOVE_THRESHOLD = 5.01f
private const val EMPTY = 0f
private const val PLENTY = 70f

// 2026-11-19T18:02:48Z
private val READ_AT = Instant.fromEpochSeconds(1_795_111_368L)

private fun reading(
    humidity: Float = PLENTY,
    waterLevel: Float = PLENTY,
) = SystemState(humidity = humidity, waterLevel = waterLevel, timestamp = READ_AT)

/**
 * STORY-9: the shared status logic turns a reading into its meaning and the reading time, with no display text.
 * Covers AC43.
 */
class Story9DeviceStatusMapperTest :
    FunSpec({

        val target = DeviceStatusMapper()

        test("testStory9_humidityBelowThresholdIsThirsty") {
            target(reading(humidity = BELOW_THRESHOLD)).humidity shouldBe HumidityStatus.THIRSTY
        }

        test("testStory9_zeroHumidityIsThirsty") {
            target(reading(humidity = EMPTY)).humidity shouldBe HumidityStatus.THIRSTY
        }

        test("testStory9_humidityAtThresholdIsGood") {
            target(reading(humidity = THRESHOLD)).humidity shouldBe HumidityStatus.GOOD
        }

        test("testStory9_humidityAboveThresholdIsGood") {
            target(reading(humidity = ABOVE_THRESHOLD)).humidity shouldBe HumidityStatus.GOOD
        }

        test("testStory9_waterLevelBelowThresholdIsLow") {
            target(reading(waterLevel = BELOW_THRESHOLD)).waterLevel shouldBe WaterLevelStatus.LOW
        }

        test("testStory9_zeroWaterLevelIsLow") {
            target(reading(waterLevel = EMPTY)).waterLevel shouldBe WaterLevelStatus.LOW
        }

        test("testStory9_waterLevelAtThresholdIsEnough") {
            target(reading(waterLevel = THRESHOLD)).waterLevel shouldBe WaterLevelStatus.ENOUGH
        }

        test("testStory9_waterLevelAboveThresholdIsEnough") {
            target(reading(waterLevel = ABOVE_THRESHOLD)).waterLevel shouldBe WaterLevelStatus.ENOUGH
        }

        test("testStory9_statusHoldsBothMeaningsAndReadingInstant") {
            target(reading(humidity = BELOW_THRESHOLD, waterLevel = THRESHOLD)) shouldBe
                DeviceStatus(
                    humidity = HumidityStatus.THIRSTY,
                    waterLevel = WaterLevelStatus.ENOUGH,
                    updatedAt = READ_AT,
                    soilMoisturePercent = 50,
                    waterLevelPercent = 50,
                )
        }

        test("testStory9_goodHumidityWithLowWaterKeepsReadingInstant") {
            target(reading(humidity = ABOVE_THRESHOLD, waterLevel = BELOW_THRESHOLD)) shouldBe
                DeviceStatus(
                    humidity = HumidityStatus.GOOD,
                    waterLevel = WaterLevelStatus.LOW,
                    updatedAt = READ_AT,
                    soilMoisturePercent = 50,
                    waterLevelPercent = 50,
                )
        }

        test("readingsBecomeWholePercentages") {
            val status = target(reading(humidity = 7.24f, waterLevel = 10f))

            status.soilMoisturePercent shouldBe 72
            status.waterLevelPercent shouldBe 100
        }

        test("readingsOutsideTheScaleAreClamped") {
            val status = target(reading(humidity = -1f, waterLevel = PLENTY))

            status.soilMoisturePercent shouldBe 0
            status.waterLevelPercent shouldBe 100
        }
    })
