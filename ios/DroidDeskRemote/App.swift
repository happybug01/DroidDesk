import SwiftUI

@main
struct DroidDeskRemoteApp: App {
    @StateObject private var client = WebClient()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(client)
        }
    }
}
