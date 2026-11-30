import Foundation
import Combine

struct StatusResponse: Codable {
    let url: String
    let displays: [String]
    let sessionCount: Int
}

struct AppEntry: Codable, Identifiable {
    let label: String
    let packageName: String
    var id: String { packageName }
}

struct FileEntry: Codable, Identifiable {
    let name: String
    let size: Int64
    let mime: String?
    let uri: String
    let dateModified: Int64
    var id: String { uri }
}

@MainActor
final class WebClient: ObservableObject {
    @Published var host: String = UserDefaults.standard.string(forKey: "host") ?? ""
    @Published var port: String = UserDefaults.standard.string(forKey: "port") ?? "8080"
    @Published var token: String = UserDefaults.standard.string(forKey: "token") ?? ""
    @Published var connected = false
    @Published var statusText = ""
    @Published var apps: [AppEntry] = []
    @Published var files: [FileEntry] = []
    @Published var message = ""

    private var base: String {
        "http://\(host.trimmingCharacters(in: .whitespaces)):\(port.trimmingCharacters(in: .whitespaces))"
    }

    private func save() {
        UserDefaults.standard.set(host, forKey: "host")
        UserDefaults.standard.set(port, forKey: "port")
        UserDefaults.standard.set(token, forKey: "token")
    }

    func connect() async {
        save()
        guard let url = URL(string: base + "/api/status") else {
            message = "Adresse invalide"
            return
        }
        var req = URLRequest(url: url)
        req.addValue(token, forKey: "X-DroidDesk-Token")
        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? -1
            guard code == 200 else {
                connected = false
                message = "Token refusé ou serveur injoignable (HTTP \(code))"
                return
            }
            let s = try JSONDecoder().decode(StatusResponse.self, from: data)
            statusText = "Écrans externes : \(s.displays.joined(separator: ", ")) — \(s.sessionCount) fenêtre(s) en session"
            connected = true
            message = ""
            await loadApps()
            await loadFiles()
        } catch {
            connected = false
            message = "Connexion impossible : \(error.localizedDescription)"
        }
    }

    func loadApps() async {
        guard let url = URL(string: base + "/api/apps") else { return }
        var req = URLRequest(url: url)
        req.addValue(token, forKey: "X-DroidDesk-Token")
        if let (data, _) = try? await URLSession.shared.data(for: req),
           let list = try? JSONDecoder().decode([AppEntry].self, from: data) {
            apps = list
        }
    }

    func launchApp(_ pkg: String) async {
        var comps = URLComponents(string: base + "/api/launch")
        comps?.queryItems = [URLQueryItem(name: "pkg", value: pkg)]
        guard let url = comps?.url else { return }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.addValue(token, forKey: "X-DroidDesk-Token")
        _ = try? await URLSession.shared.data(for: req)
        message = "Lancement demandé"
    }

    func loadFiles() async {
        guard let url = URL(string: base + "/api/files") else { return }
        var req = URLRequest(url: url)
        req.addValue(token, forKey: "X-DroidDesk-Token")
        if let (data, _) = try? await URLSession.shared.data(for: req),
           let list = try? JSONDecoder().decode([FileEntry].self, from: data) {
            files = list
        }
    }

    func download(_ f: FileEntry) async -> URL? {
        var comps = URLComponents(string: base + "/api/file")
        comps?.queryItems = [
            URLQueryItem(name: "uri", value: f.uri),
            URLQueryItem(name: "token", value: token)
        ]
        guard let url = comps?.url else { return nil }
        do {
            let (data, _) = try await URLSession.shared.data(from: url)
            let tmp = FileManager.default.temporaryDirectory.appendingPathComponent(f.name)
            try data.write(to: tmp)
            return tmp
        } catch {
            message = "Téléchargement échoué : \(error.localizedDescription)"
            return nil
        }
    }
}
