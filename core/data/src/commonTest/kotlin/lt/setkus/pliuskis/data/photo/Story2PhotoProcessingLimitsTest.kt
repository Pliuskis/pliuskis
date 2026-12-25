package lt.setkus.pliuskis.data.photo

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class Story2PhotoProcessingLimitsTest :
    FunSpec({

        test("testStory2_pixelLimitIsOneMillion") {
            PhotoProcessingLimits.MAX_PIXELS shouldBe 1_000_000
        }

        test("testStory2_byteCapIsOneMebibyte") {
            PhotoProcessingLimits.MAX_BYTES shouldBe 1_048_576
        }
    })
