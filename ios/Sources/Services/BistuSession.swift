import Foundation
import Security
import SwiftUI
import WebKit

final class BistuSession {
    static let shared = BistuSession()

    private let cookieDefaultsKey = "bisitu.persisted.cookies.v1"
    private let keychainService = "edu.bistu.bisitu.session"
    private let keychainAccount = "cookies_v1"
    private let userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"

    private let urlSession: URLSession = {
        let cfg = URLSessionConfiguration.default
        cfg.httpCookieStorage = HTTPCookieStorage.shared
        cfg.httpCookieAcceptPolicy = .always
        cfg.httpShouldSetCookies = true
        cfg.timeoutIntervalForRequest = 20
        cfg.timeoutIntervalForResource = 30
        return URLSession(configuration: cfg)
    }()

    private init() {
        restoreCookies()
    }

    var hasCampusCookies: Bool {
        let cookies = HTTPCookieStorage.shared.cookies ?? []
        return cookies.contains { c in
            let d = c.domain.lowercased()
            return d.contains("jwxt.bistu.edu.cn") || d.contains("sso.bistu.edu.cn")
        }
    }

    func persistCookies() {
        let cookies = HTTPCookieStorage.shared.cookies ?? []
        let props: [[String: Any]] = cookies.compactMap { c in
            guard let p = c.properties else { return nil }
            var out: [String: Any] = [:]
            for (k, v) in p {
                if v is String || v is NSNumber || v is Date {
                    out[k.rawValue] = v
                }
            }
            return out
        }
        if let data = try? NSKeyedArchiver.archivedData(withRootObject: props, requiringSecureCoding: true) {
            UserDefaults.standard.set(data, forKey: cookieDefaultsKey)
            saveToKeychain(data)
        }
    }

    func restoreCookies() {
        let rawData = UserDefaults.standard.data(forKey: cookieDefaultsKey) ?? loadFromKeychain()
        guard let data = rawData,
              let arr = try? NSKeyedUnarchiver.unarchivedObject(
                ofClasses: [NSArray.self, NSDictionary.self, NSString.self, NSNumber.self, NSDate.self],
                from: data
              ) as? [[String: Any]] else {
            return
        }
        if UserDefaults.standard.data(forKey: cookieDefaultsKey) == nil {
            UserDefaults.standard.set(data, forKey: cookieDefaultsKey)
        }
        for raw in arr {
            var props: [HTTPCookiePropertyKey: Any] = [:]
            for (k, v) in raw {
                props[HTTPCookiePropertyKey(rawValue: k)] = v
            }
            if let cookie = HTTPCookie(properties: props) {
                HTTPCookieStorage.shared.setCookie(cookie)
            }
        }
    }

    private func saveToKeychain(_ data: Data) {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: keychainService,
            kSecAttrAccount as String: keychainAccount
        ]
        SecItemDelete(query as CFDictionary)
        var attrs = query
        attrs[kSecValueData as String] = data
        attrs[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlock
        SecItemAdd(attrs as CFDictionary, nil)
    }

    private func loadFromKeychain() -> Data? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: keychainService,
            kSecAttrAccount as String: keychainAccount,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        return status == errSecSuccess ? (result as? Data) : nil
    }

    private func deleteFromKeychain() {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: keychainService,
            kSecAttrAccount as String: keychainAccount
        ]
        SecItemDelete(query as CFDictionary)
    }

    func syncFromWKCookieStore(completion: @escaping () -> Void) {
        WKWebsiteDataStore.default().httpCookieStore.getAllCookies { [weak self] cookies in
            for cookie in cookies {
                HTTPCookieStorage.shared.setCookie(cookie)
            }
            self?.persistCookies()
            DispatchQueue.main.async {
                completion()
            }
        }
    }

    func clearSession(completion: (() -> Void)? = nil) {
        UserDefaults.standard.removeObject(forKey: cookieDefaultsKey)
        deleteFromKeychain()
        for cookie in HTTPCookieStorage.shared.cookies ?? [] {
            HTTPCookieStorage.shared.deleteCookie(cookie)
        }
        let types = WKWebsiteDataStore.allWebsiteDataTypes()
        WKWebsiteDataStore.default().removeData(ofTypes: types, modifiedSince: .distantPast) {
            DispatchQueue.main.async {
                completion?()
            }
        }
    }

    func get(urlString: String, headers: [String: String] = [:]) async throws -> String {
        guard let url = URL(string: urlString) else {
            throw NSError(domain: "BiSiTu", code: -1, userInfo: [NSLocalizedDescriptionKey: "无效的请求地址"])
        }
        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.setValue(userAgent, forHTTPHeaderField: "User-Agent")
        for (k, v) in headers {
            req.setValue(v, forHTTPHeaderField: k)
        }
        let (data, _) = try await urlSession.data(for: req)
        return String(data: data, encoding: .utf8) ?? ""
    }

    func postForm(urlString: String, form: [String: String], headers: [String: String] = [:]) async throws -> String {
        guard let url = URL(string: urlString) else {
            throw NSError(domain: "BiSiTu", code: -1, userInfo: [NSLocalizedDescriptionKey: "无效的请求地址"])
        }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue(userAgent, forHTTPHeaderField: "User-Agent")
        req.setValue("application/x-www-form-urlencoded; charset=UTF-8", forHTTPHeaderField: "Content-Type")
        req.setValue("XMLHttpRequest", forHTTPHeaderField: "X-Requested-With")
        for (k, v) in headers {
            req.setValue(v, forHTTPHeaderField: k)
        }
        let allowed = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: "-._~"))
        let body = form.map { key, value in
            let ek = key.addingPercentEncoding(withAllowedCharacters: allowed) ?? key
            let ev = value.addingPercentEncoding(withAllowedCharacters: allowed) ?? value
            return "\(ek)=\(ev)"
        }.joined(separator: "&")
        req.httpBody = body.data(using: .utf8)
        let (data, _) = try await urlSession.data(for: req)
        return String(data: data, encoding: .utf8) ?? ""
    }
}

// MARK: - SSO Login WebView Sheet

struct BistuSSOLoginSheet: View {
    @Environment(\.dismiss) private var dismiss
    let onLoginSuccess: () -> Void
    @State private var statusText = "正在打开北信科统一身份认证…"
    @State private var didFinish = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    ProgressView()
                        .scaleEffect(0.8)
                    Text(statusText)
                        .font(.footnote)
                        .foregroundColor(.secondary)
                    Spacer()
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .background(BiSiTuColors.card)

                SSOWebViewContainer { message, completed in
                    statusText = message
                    if completed && !didFinish {
                        didFinish = true
                        BistuSession.shared.syncFromWKCookieStore {
                            onLoginSuccess()
                            dismiss()
                        }
                    }
                }
            }
            .navigationTitle("统一身份认证登录")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("已完成") {
                        BistuSession.shared.syncFromWKCookieStore {
                            onLoginSuccess()
                            dismiss()
                        }
                    }
                }
            }
        }
    }
}

private struct SSOWebViewContainer: UIViewRepresentable {
    let onEvent: (String, Bool) -> Void

    private static let loginURL = "https://sso.bistu.edu.cn/login?service=https%3A%2F%2Fjwxt.bistu.edu.cn%2Fjwapp%2Fsys%2Fyjsrzfwapp%2FbistuLogin%2FcasLogin.do"

    func makeCoordinator() -> Coordinator {
        Coordinator(onEvent: onEvent)
    }

    func makeUIView(context: Context) -> WKWebView {
        let cfg = WKWebViewConfiguration()
        cfg.websiteDataStore = .default()
        let web = WKWebView(frame: .zero, configuration: cfg)
        web.navigationDelegate = context.coordinator
        if let url = URL(string: Self.loginURL) {
            web.load(URLRequest(url: url))
        }
        return web
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    final class Coordinator: NSObject, WKNavigationDelegate {
        let onEvent: (String, Bool) -> Void
        private var triggered = false

        init(onEvent: @escaping (String, Bool) -> Void) {
            self.onEvent = onEvent
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            let current = webView.url?.absoluteString ?? ""
            if current.contains("jwxt.bistu.edu.cn/jwapp") && !current.contains("casLogin.do") && !triggered {
                triggered = true
                onEvent("登录成功，正在同步课表与成绩…", true)
            } else if current.contains("sso.bistu.edu.cn") {
                onEvent("请输入学号与密码完成北信科统一认证", false)
            } else {
                onEvent("页面加载完成", false)
            }
        }
    }
}

// MARK: - Generic Authenticated WebView

struct AuthenticatedWebView: UIViewRepresentable {
    let urlString: String
    var reloadToken: Int = 0

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> WKWebView {
        let cfg = WKWebViewConfiguration()
        cfg.websiteDataStore = .default()
        let web = WKWebView(frame: .zero, configuration: cfg)
        context.coordinator.lastURL = urlString
        context.coordinator.lastToken = reloadToken
        syncCookiesThenLoad(web: web, urlString: urlString)
        return web
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {
        if context.coordinator.lastURL != urlString || context.coordinator.lastToken != reloadToken {
            context.coordinator.lastURL = urlString
            context.coordinator.lastToken = reloadToken
            syncCookiesThenLoad(web: uiView, urlString: urlString)
        }
    }

    private func syncCookiesThenLoad(web: WKWebView, urlString: String) {
        guard let target = URL(string: urlString) else { return }
        let store = WKWebsiteDataStore.default().httpCookieStore
        let cookies = HTTPCookieStorage.shared.cookies ?? []
        let group = DispatchGroup()
        for cookie in cookies where cookie.domain.lowercased().contains("bistu.edu.cn") {
            group.enter()
            store.setCookie(cookie) { group.leave() }
        }
        group.notify(queue: .main) {
            web.load(URLRequest(url: target))
        }
    }

    final class Coordinator {
        var lastURL: String = ""
        var lastToken: Int = -1
    }
}
