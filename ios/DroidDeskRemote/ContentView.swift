import SwiftUI

struct ContentView: View {
    @EnvironmentObject var client: WebClient
    @State private var shareURL: URL?
    @State private var showShare = false

    var body: some View {
        NavigationStack {
            if !client.connected {
                Form {
                    Section("Connexion au téléphone Android") {
                        TextField("Adresse IP (ex. 192.168.1.42)", text: $client.host)
                            .keyboardType(.numbersAndPunctuation)
                            .autocapitalization(.none)
                        TextField("Port", text: $client.port)
                            .keyboardType(.numberPad)
                        SecureField("Token (affiché dans DroidDesk)", text: $client.token)
                            .autocapitalization(.none)
                        Button("Se connecter") {
                            Task { await client.connect() }
                        }
                        .buttonStyle(.borderedProminent)
                        if !client.message.isEmpty {
                            Text(client.message).foregroundStyle(.red)
                        }
                    }
                    Section {
                        Text("Sur le téléphone Android : ouvrez DroidDesk, activez « Accès web depuis un PC », même Wi-Fi, puis copiez l'URL et le token ici.")
                    }
                }
                .navigationTitle("DroidDesk Remote")
            } else {
                List {
                    Section("Statut") {
                        Text(client.statusText)
                        Button("Rafraîchir") {
                            Task { await client.connect() }
                        }
                        if !client.message.isEmpty {
                            Text(client.message).foregroundStyle(.secondary)
                        }
                    }
                    Section("Applications (\(client.apps.count))") {
                        ForEach(client.apps) { app in
                            Button(app.label) {
                                Task { await client.launchApp(app.packageName) }
                            }
                        }
                    }
                    Section("Fichiers du téléphone (\(client.files.count))") {
                        ForEach(client.files) { f in
                            HStack {
                                VStack(alignment: .leading) {
                                    Text(f.name).lineLimit(1)
                                    Text(ByteCountFormatter.string(fromByteCount: f.size, countStyle: .file))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Button("Télécharger") {
                                    Task {
                                        if let url = await client.download(f) {
                                            shareURL = url
                                            showShare = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                .navigationTitle("DroidDesk Remote")
                .toolbar {
                    ToolbarItem(placement: .topBarLeading) {
                        Button("Déconnecter") { client.connected = false }
                    }
                }
                .sheet(isPresented: $showShare) {
                    if let shareURL {
                        ShareLink(item: shareURL)
                    }
                }
            }
        }
    }
}
