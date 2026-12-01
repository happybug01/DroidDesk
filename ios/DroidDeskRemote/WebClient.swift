import Foundation
import Combine

struct StatusResponse: Codable {
    let url: String
    let urls: [String]?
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

final class TrustDelegate: NSObject, URLSessionDelegate {
    func urlSession(
        _ session: URLSession,
        didReceive challenge: URLAuthenticationChallenge,
        completionHandler: @escaping (URLSession.AuthChallengeDisposition, URLCredential?) -> Void
    ) {
        guard challenge.protectionSpace.authenticationMethod == NSURLAuthenticationMethodServerTrust,
              let trust = challenge.protectionSpace.serverTrust else {
            completionHandler(.performDefaultHandling, nil)
            return
        }
        completionHandler(.useCredential, URLCredential(trust: trust))
    }
}

@MainActor
final class WebClient: ObservableObject {
    @Published var host: String = UserDefaults.standard.string(forKey: "host") ?? ""
    @Published var token: String = UserDefaults.standard.string(forKey: "token") ?? ""
    @Published var connected = false
    @Published var statusText = ""
    @Published var apps: [AppEntry] = []
    @Published var files: [FileEntry] = []
    @Published var message = ""

    private let session = URLSession(configuration: .default, delegate: TrustDelegate(), delegateQueue: nil)
    private var base = ""

    private func save() {
        UserDefaults.standard.set(host, forKey: "host")
        UserDefaults.standard.set(token, forKey: "token")
    }

    func connect() async {
        save()
        let cleanHost = host.trimmingCharacters(in: .whitespaces)
        guard !cleanHost.isEmpty else {
            message = "Indiquez l’adresse du téléphone (IP ou droiddesk.local)"
            return
        }
        let candidates = [("https", "8443"), ("http", "8080")]
        for (scheme, port) in candidates {
            let candidateBase = "\(scheme)://\(cleanHost):\(port)"
            if await tryConnect(base: candidateBase) {
                base = candidateBase
                connected = true
                message = ""
                await loadApps()
                await loadFiles()
                return
            }
        }
        connected = false
        message = "Connexion impossible (essayé https://\(cleanHost):8443 puis http://\(cleanHost):8080). Vérifiez le Wi-Fi, le token et le pare-feu."
    }

    private func tryConnect(base: String) async -> Bool {
        guard let url = URL(string: base + "/api/status") else { return false }
        var req = URLRequest(url: url)
        req.addValue(token, forKey: "X-DroidDesk-Token")
        req.timeoutInterval = 6
        do {
            let (data, resp) = try await session.data(for: req)
            guard (resp as? HTTPURLResponse)?.statusCode == 200 else { return false }
            let s = try JSONDecoder().decode(StatusResponse.self, from: data)
            statusText = "Écrans externes : \(s.displays.joined(separator: ", ")) — \(s.sessionCount) fenêtre(s) en session"
            return true
        } catch {
            return false
        }
    }

    func loadApps() async {
        guard let url = URL(string: base + "/api/apps") else { return }
        var req = URLRequest(url: url)
        req.addValue(token, forKey: "X-DroidDesk-Token")
        if let (data, _) = try? await session.data(for: req),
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
        _ = try? await session.data(for: req)
        message = "Lancement demandé"
    }

    func loadFiles() async {
        guard let url = URL(string: base + "/api/files") else { return }
        var req = URLRequest(url: url)
        req.addValue(token, forKey: "X-DroidDesk-Token")
        if let (data, _) = try? await session.data(for: req),
           let list = try? JSONDecoder().decode([FileEntry].self, from: data) {
            files = list
        }
    }

    func download(_ f: FileEntry) async -> URL? {
        var comps = URLComponents(string: base + "/api/file")
        comps?.queryItems = [
            URLQueryItem(name: "uri", value: f.uri),
            URLQueryItem(name: "t", value: token)
        ]
        guard let url = comps?.url else { return nil }
        do {
            let (data, _) = try await session.data(from: url)
            let tmp = FileManager.default.temporaryDirectory.appendingPathComponent(f.name)
            try data.write(to: tmp)
            return tmp
        } catch {
            message = "Téléchargement échoué : \(error.localizedDescription)"
            return nil
        }
    }
}
