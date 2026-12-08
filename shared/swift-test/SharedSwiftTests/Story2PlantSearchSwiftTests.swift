import Shared
import XCTest

final class Story2PlantSearchSwiftTests: XCTestCase {
    @MainActor
    func testStory2_plantSearchViewModelFromFactoryFindsMonsteraForATypo() throws {
        let settings = MqttSettings(clientId: "story2plantsearchswift", host: "localhost", port: 1883, tlsMode: TlsMode.none)
        try SharedEntryPointKt.doInitShared(settings: settings, transport: NoPlantSearchBrokerTransport())

        let viewModel = SharedEntryPointKt.createPlantSearchViewModel()
        XCTAssertTrue(viewModel.state.value is PlantSearchStateEmpty, "A new search ViewModel starts Empty")

        viewModel.onQueryChange(text: "monstrea")

        let deadline = Date().addingTimeInterval(30)
        while !(viewModel.state.value is PlantSearchStateSuggestions), Date() < deadline {
            RunLoop.main.run(until: Date().addingTimeInterval(0.1))
        }
        let settled = viewModel.state.value as? PlantSearchStateSuggestions
        XCTAssertEqual(settled?.rows.first?.speciesId, "monstera-deliciosa")
    }
}

private final class NoPlantSearchBrokerTransport: NSObject, MqttTransport {
    var listener: MqttTransportListener?

    func connect(host: String, port: Int32, clientId: String) {
        listener?.onDisconnected()
    }

    func disconnect() {}
    func subscribe(topicFilter: String) {}

    func unsubscribe(topicFilter: String) {}

    func publish(topic: String, payload: Data) -> Int32 { -1 }
}
