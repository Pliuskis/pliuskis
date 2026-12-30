import Vision
import XCTest

struct CareCardRGB: Hashable {
    let red: Int
    let green: Int
    let blue: Int

    init(_ hex: Int) {
        red = (hex >> 16) & 0xFF
        green = (hex >> 8) & 0xFF
        blue = hex & 0xFF
    }

    init(red: Int, green: Int, blue: Int) {
        self.red = red
        self.green = green
        self.blue = blue
    }

    func isNear(_ other: CareCardRGB, tolerance: Int = 6) -> Bool {
        abs(red - other.red) <= tolerance && abs(green - other.green) <= tolerance
            && abs(blue - other.blue) <= tolerance
    }

    var luminance: Double {
        func linear(_ value: Int) -> Double {
            let channel = Double(value) / 255
            return channel <= 0.04045 ? channel / 12.92 : pow((channel + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue)
    }

    func contrast(with other: CareCardRGB) -> Double {
        (max(luminance, other.luminance) + 0.05) / (min(luminance, other.luminance) + 0.05)
    }
}

struct CareCardPixels {
    private let data: [UInt8]
    private let width: Int
    private let height: Int
    let scale: CGFloat

    @MainActor
    init(_ app: XCUIApplication) throws {
        let image = try XCTUnwrap(app.screenshot().image.cgImage)
        let width = image.width
        let height = image.height
        var data = [UInt8](repeating: 0, count: width * height * 4)
        let space = try XCTUnwrap(CGColorSpace(name: CGColorSpace.sRGB))
        try data.withUnsafeMutableBytes { buffer in
            let context = try XCTUnwrap(CGContext(
                data: buffer.baseAddress,
                width: width,
                height: height,
                bitsPerComponent: 8,
                bytesPerRow: width * 4,
                space: space,
                bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
            ))
            context.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
        }
        self.data = data
        self.width = width
        self.height = height
        scale = CGFloat(width) / app.frame.width
    }

    func color(atX x: CGFloat, y: CGFloat) -> CareCardRGB {
        pixel(min(max(Int(x * scale), 0), width - 1), min(max(Int(y * scale), 0), height - 1))
    }

    func lineContrasts(in frame: CGRect) -> [Double] {
        let left = max(Int(frame.minX * scale), 0)
        let right = min(Int(frame.maxX * scale), width)
        let top = max(Int(frame.minY * scale), 0)
        let bottom = min(Int(frame.maxY * scale), height)
        guard left < right, top < bottom else { return [] }
        var counts: [CareCardRGB: Int] = [:]
        for y in top..<bottom {
            for x in left..<right {
                counts[pixel(x, y), default: 0] += 1
            }
        }
        guard let background = counts.max(by: { $0.value < $1.value })?.key else { return [] }
        var lines: [Double] = []
        var rows = 0
        var best = 1.0
        for y in top...bottom {
            var row = 1.0
            if y < bottom {
                for x in left..<right {
                    row = max(row, pixel(x, y).contrast(with: background))
                }
            }
            if row > 1.3 {
                rows += 1
                best = max(best, row)
            } else {
                if rows >= 6 {
                    lines.append(best)
                }
                rows = 0
                best = 1.0
            }
        }
        return lines
    }

    private func pixel(_ x: Int, _ y: Int) -> CareCardRGB {
        let index = (y * width + x) * 4
        return CareCardRGB(red: Int(data[index]), green: Int(data[index + 1]), blue: Int(data[index + 2]))
    }
}

enum CareCardAppearance: String {
    case light
    case dark

    var canvas: CareCardRGB {
        CareCardRGB(self == .dark ? 0x0A0F0A : 0xEFF3EA)
    }
}

enum CareCardUI {
    static let timeout: TimeInterval = 10
    static let areaIdentifier = "uiTestScenario.careCardArea"
    static let safety = "careCard.safety"
    static let answerTiles = ["careCard.whatItIs", "careCard.water", "careCard.placement", "careCard.ease"]

    @MainActor
    static func launch(
        _ fixture: String,
        area: CGSize? = nil,
        textSize: String = "UICTContentSizeCategoryL",
        extraArguments: [String] = []
    ) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", "careCard", "-careCardFixture", fixture]
        app.launchArguments += ["-UIPreferredContentSizeCategoryName", textSize]
        app.launchArguments += ["-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
        app.launchArguments += extraArguments
        if let area {
            app.launchArguments += ["-careCardArea", "\(Int(area.width))x\(Int(area.height))"]
        }
        app.launch()
        XCTAssertTrue(
            element(app, safety).waitForExistence(timeout: timeout),
            "Scenario careCard \(fixture) did not show the safety tile"
        )
        return app
    }

    @MainActor
    static func launch(_ fixture: String, appearance: CareCardAppearance) throws -> XCUIApplication {
        let app = launch(fixture, extraArguments: ["-careCardAppearance", appearance.rawValue])
        let y = element(app, safety).frame.midY
        let deadline = Date().addingTimeInterval(timeout)
        var page = try CareCardPixels(app).color(atX: 4, y: y)
        while !page.isNear(appearance.canvas, tolerance: 3), Date() < deadline {
            page = try CareCardPixels(app).color(atX: 4, y: y)
        }
        XCTAssertTrue(
            page.isNear(appearance.canvas, tolerance: 3),
            "\(fixture) is not shown in \(appearance.rawValue) mode: \(page)"
        )
        return app
    }

    @MainActor
    static func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }

    @MainActor
    static func safetyTile(_ app: XCUIApplication, saying headline: String) -> XCUIElement {
        app.descendants(matching: .any)
            .matching(NSPredicate(format: "identifier == %@ AND label CONTAINS %@", safety, headline))
            .firstMatch
    }

    @MainActor
    static func count(_ app: XCUIApplication, _ identifier: String) -> Int {
        app.descendants(matching: .any).matching(identifier: identifier).count
    }

    @MainActor
    static func count(_ app: XCUIApplication, labelContaining text: String) -> Int {
        app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", text)).count
    }

    @MainActor
    static func traits(_ element: XCUIElement) throws -> UIAccessibilityTraits {
        let snapshot = try element.snapshot()
        let value = try XCTUnwrap((snapshot as AnyObject).value(forKey: "traits") as? NSNumber)
        return UIAccessibilityTraits(rawValue: value.uint64Value)
    }

    @MainActor
    static func launchCard(
        _ fixture: String,
        state: String? = nil,
        freshness: String? = nil,
        area: CGSize? = nil,
        textSize: String = "UICTContentSizeCategoryL",
        appearance: CareCardAppearance? = nil,
        extraFeedback: String? = nil
    ) throws -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", "careCard", "-careCardFixture", fixture]
        if let extraFeedback {
            app.launchArguments += ["-careCardFeedback", extraFeedback]
        }
        app.launchArguments += ["-UIPreferredContentSizeCategoryName", textSize]
        app.launchArguments += ["-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
        if let state {
            app.launchArguments += ["-careCardState", state]
        }
        if let freshness {
            app.launchArguments += ["-careCardFreshness", freshness]
        }
        if let appearance {
            app.launchArguments += ["-careCardAppearance", appearance.rawValue]
        }
        if let area {
            app.launchArguments += ["-careCardArea", "\(Int(area.width))x\(Int(area.height))"]
        }
        app.launch()
        let name = element(app, "careCard.name")
        XCTAssertTrue(name.waitForExistence(timeout: timeout), "Scenario careCard \(fixture) did not show the name")
        if let appearance {
            let y = name.frame.midY
            let deadline = Date().addingTimeInterval(timeout)
            var page = try CareCardPixels(app).color(atX: 4, y: y)
            while !page.isNear(appearance.canvas, tolerance: 3), Date() < deadline {
                page = try CareCardPixels(app).color(atX: 4, y: y)
            }
            XCTAssertTrue(page.isNear(appearance.canvas, tolerance: 3), "Not in \(appearance.rawValue) mode: \(page)")
        }
        return app
    }

    @MainActor
    static func sheet(_ app: XCUIApplication, _ part: String) -> XCUIElement {
        element(app, "careCard.feedbackSheet.\(part)")
    }

    @MainActor
    static func reveal(_ app: XCUIApplication, _ target: XCUIElement) {
        let title = sheet(app, "title")
        settle(title)
        settle(target)
        var attempts = 0
        while !(target.exists && target.isHittable) && attempts < 6 {
            let start = title.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 4))
            let end = title.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: -2))
            start.press(forDuration: 0.05, thenDragTo: end)
            attempts += 1
        }
        XCTAssertTrue(target.exists && target.isHittable, "\(target.identifier) cannot be reached in the sheet")
    }

    @MainActor
    static func settle(_ target: XCUIElement) {
        var previous = target.frame
        var stable = false
        var attempts = 0
        while !stable && attempts < 20 {
            Thread.sleep(forTimeInterval: 0.25)
            let current = target.frame
            stable = current == previous
            previous = current
            attempts += 1
        }
    }

    @MainActor
    static func viewport(_ app: XCUIApplication) -> CGRect {
        let area = element(app, areaIdentifier)
        if area.exists {
            return area.frame
        }
        return app.frame.inset(by: UIEdgeInsets(top: 62, left: 0, bottom: 34, right: 0))
    }

    @MainActor
    static func scroll(_ app: XCUIApplication, by distance: CGFloat) {
        let visible = viewport(app)
        let origin = app.coordinate(withNormalizedOffset: .zero)
        let start = origin.withOffset(CGVector(dx: visible.midX, dy: visible.midY + distance / 2))
        let end = origin.withOffset(CGVector(dx: visible.midX, dy: visible.midY - distance / 2))
        start.press(forDuration: 0.05, thenDragTo: end, withVelocity: .slow, thenHoldForDuration: 0.3)
    }

    @MainActor
    static func scrollIntoView(_ app: XCUIApplication, _ target: XCUIElement) {
        for _ in 0..<20 {
            let visible = viewport(app)
            let frame = target.frame
            if frame.minY >= visible.minY, frame.maxY <= visible.maxY {
                return
            }
            let delta = frame.maxY > visible.maxY ? frame.maxY - visible.maxY : frame.minY - visible.minY
            let step = max(min(abs(delta) + 24, visible.height / 2), 60)
            scroll(app, by: delta > 0 ? step : -step)
        }
        XCTFail("\(target.identifier) cannot be scrolled fully into view")
    }
}

struct CareCardPageText: CustomStringConvertible {
    let lines: [[String]]
    let description: String

    func contains(_ text: String) -> Bool {
        let target = Array(text)
        var found = target.isEmpty
        var reached: Set<Int> = []
        for readings in lines where !found {
            var next: Set<Int> = []
            for reading in readings.map(Array.init) {
                for start in reading.indices {
                    let step = Self.match(Array(reading[start...]), target, from: 0)
                    found = found || step.whole
                    next.formUnion(step.next)
                }
                for position in reached {
                    let step = Self.match(reading, target, from: position)
                    found = found || step.whole
                    next.formUnion(step.next)
                }
            }
            reached = next
        }
        return found
    }

    private static func match(
        _ reading: [Character],
        _ target: [Character],
        from position: Int
    ) -> (whole: Bool, next: Set<Int>) {
        let rest = target[position...]
        let whole = rest.count <= reading.count && reading.starts(with: rest)
        let next: Set<Int> = !whole && rest.starts(with: reading) ? [position + reading.count] : []
        return (whole, next)
    }
}

extension XCTestCase {
    @MainActor
    func attachCareCardScreenshot(_ app: XCUIApplication, name: String) {
        let attachment = XCTAttachment(screenshot: app.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    @MainActor
    func readWholePage(_ app: XCUIApplication, name: String) throws -> CareCardPageText {
        let area = CareCardUI.element(app, CareCardUI.areaIdentifier).frame
        XCTAssertEqual(area.width, 375, accuracy: 1)
        let anchor = CareCardUI.element(app, "careCard.name")
        let start = anchor.frame.minY
        var lines: [(y: CGFloat, text: String, readings: [String])] = []
        var previous = CGFloat.greatestFiniteMagnitude
        for step in 0..<240 {
            let offset = start - anchor.frame.minY
            if abs(offset - previous) < 1 {
                break
            }
            previous = offset
            let screenshot = app.screenshot()
            if step % 4 == 0 {
                let attachment = XCTAttachment(screenshot: screenshot)
                attachment.name = "\(name).\(step)"
                attachment.lifetime = .keepAlways
                add(attachment)
            }
            for found in try recognizedLines(screenshot, in: area, screen: app.frame.size) {
                let y = found.midY + offset
                let reading = normalizedPageText(found.text)
                if let index = lines.firstIndex(where: { abs($0.y - y) < found.height / 2 }) {
                    if !lines[index].readings.contains(reading) {
                        lines[index].readings.append(reading)
                    }
                    if found.text.count > lines[index].text.count {
                        lines[index].y = y
                        lines[index].text = found.text
                    }
                } else {
                    lines.append((y, found.text, [reading]))
                }
            }
            CareCardUI.scroll(app, by: area.height / 4)
        }
        let sorted = lines.sorted { $0.y < $1.y }
        return CareCardPageText(
            lines: sorted.map(\.readings),
            description: normalizedPageText(sorted.map(\.text).joined(separator: " "))
        )
    }

    private func recognizedLines(
        _ screenshot: XCUIScreenshot,
        in area: CGRect,
        screen: CGSize
    ) throws -> [(midY: CGFloat, height: CGFloat, text: String)] {
        let image = try XCTUnwrap(screenshot.image.cgImage)
        let scale = CGFloat(image.width) / screen.width
        let cropped = try XCTUnwrap(image.cropping(to: area.applying(CGAffineTransform(scaleX: scale, y: scale))))
        let request = VNRecognizeTextRequest()
        request.recognitionLevel = .accurate
        request.recognitionLanguages = ["en-US"]
        request.usesLanguageCorrection = true
        try VNImageRequestHandler(cgImage: cropped).perform([request])
        return (request.results ?? []).compactMap { observation in
            let box = observation.boundingBox
            let top = (1 - box.maxY) * area.height
            let bottom = (1 - box.minY) * area.height
            guard top > 2, bottom < area.height - 2,
                  let text = observation.topCandidates(1).first?.string else { return nil }
            return (area.minY + (top + bottom) / 2, bottom - top, text)
        }
    }

    func normalizedPageText(_ text: String) -> String {
        String(text.lowercased().filter { $0.isLetter || $0.isNumber }.map { character in
            switch character {
            case "i", "1": return "l"
            case "0": return "o"
            default: return character
            }
        })
    }
}
