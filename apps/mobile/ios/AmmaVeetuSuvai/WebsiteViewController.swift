import UIKit
import WebKit

final class WebsiteViewController: UIViewController, WKNavigationDelegate, WKUIDelegate {
    private let green = UIColor(red: 21/255, green: 61/255, blue: 39/255, alpha: 1)
    private let orange = UIColor(red: 197/255, green: 75/255, blue: 12/255, alpha: 1)
    private let gold = UIColor(red: 232/255, green: 186/255, blue: 43/255, alpha: 1)
    private let background = UIColor(red: 242/255, green: 248/255, blue: 243/255, alpha: 1)
    private var web: WKWebView!
    private let progress = UIProgressView(progressViewStyle: .bar)
    private let content = UIView()
    private var notice: UIView?
    private var progressObservation: NSKeyValueObservation?
    private var backObservation: NSKeyValueObservation?
    private var backItem: UIBarButtonItem!
    private var moreItem: UIBarButtonItem!
    private var site: URL?
    private var failedURL: URL?

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = background
        view.tintColor = green
        overrideUserInterfaceStyle = .light
        if let file = Bundle.main.url(forResource: "SiteConfig", withExtension: "json"),
           let data = try? Data(contentsOf: file),
           let config = try? JSONDecoder().decode(SiteConfiguration.self, from: data) {
            site = validatedOrigin(config.url)
        }
        #if DEBUG
        if let saved = UserDefaults.standard.string(forKey: "developmentSite") { site = validatedOrigin(saved) }
        #endif
        let configuration = WKWebViewConfiguration()
        configuration.websiteDataStore = .default()
        configuration.preferences.javaScriptCanOpenWindowsAutomatically = false
        configuration.defaultWebpagePreferences.allowsContentJavaScript = true
        web = WKWebView(frame: .zero, configuration: configuration)
        web.navigationDelegate = self
        web.uiDelegate = self
        web.allowsBackForwardNavigationGestures = true
        web.customUserAgent = nil
        web.backgroundColor = background
        web.isOpaque = false
        #if DEBUG
        if #available(iOS 16.4, *) { web.isInspectable = true }
        #endif
        content.addSubview(web)
        web.translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activate([
            web.topAnchor.constraint(equalTo: content.topAnchor), web.bottomAnchor.constraint(equalTo: content.bottomAnchor),
            web.leadingAnchor.constraint(equalTo: content.leadingAnchor), web.trailingAnchor.constraint(equalTo: content.trailingAnchor)
        ])
        progress.progressTintColor = orange
        progress.trackTintColor = background
        let toolbar = UIToolbar()
        toolbar.tintColor = green
        let appearance = UIToolbarAppearance()
        appearance.configureWithOpaqueBackground()
        appearance.backgroundColor = background
        toolbar.standardAppearance = appearance
        toolbar.scrollEdgeAppearance = appearance
        backItem = UIBarButtonItem(title: "Back", style: .plain, target: self, action: #selector(goBack))
        moreItem = UIBarButtonItem(title: "More", style: .plain, target: self, action: #selector(showMore))
        toolbar.items = [backItem, .flexibleSpace(),
            UIBarButtonItem(title: "Home", style: .plain, target: self, action: #selector(loadSite)), .flexibleSpace(),
            UIBarButtonItem(title: "Reload", style: .plain, target: self, action: #selector(retry)), .flexibleSpace(), moreItem]
        let line = UIView(); line.backgroundColor = gold
        let stack = UIStackView(arrangedSubviews: [progress, content, line, toolbar])
        stack.axis = .vertical
        view.addSubview(stack)
        stack.translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor),
            stack.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor),
            stack.leadingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.trailingAnchor),
            progress.heightAnchor.constraint(equalToConstant: 3), line.heightAnchor.constraint(equalToConstant: 2),
            toolbar.heightAnchor.constraint(equalToConstant: 48)
        ])
        progressObservation = web.observe(\.estimatedProgress, options: [.new]) { [weak self] web, _ in
            self?.progress.setProgress(Float(web.estimatedProgress), animated: true)
        }
        backObservation = web.observe(\.canGoBack, options: [.initial, .new]) { [weak self] web, _ in self?.backItem.isEnabled = web.canGoBack }
        loadSite()
    }

    private struct SiteConfiguration: Decodable { let url: String }
    private func validatedOrigin(_ value: String) -> URL? {
        guard let parts = URLComponents(string: value.trimmingCharacters(in: .whitespacesAndNewlines)),
              let host = parts.host?.lowercased(), !host.isEmpty, parts.user == nil, parts.password == nil,
              parts.query == nil, parts.fragment == nil, parts.path.isEmpty || parts.path == "/" else { return nil }
        let scheme = parts.scheme?.lowercased()
        var allowed = scheme == "https"
        #if DEBUG
        let local = host.range(of: #"^(localhost|127\.0\.0\.1|10(?:\.\d{1,3}){3}|192\.168(?:\.\d{1,3}){2}|172\.(?:1[6-9]|2\d|3[01])(?:\.\d{1,3}){2})$"#, options: .regularExpression) != nil
        allowed = allowed || (scheme == "http" && local)
        #endif
        guard allowed else { return nil }
        var clean = parts; clean.path = ""; clean.host = host; clean.scheme = scheme
        return clean.url
    }
    private func trusted(_ url: URL?) -> Bool {
        guard let url, let site else { return false }
        let port: (URL) -> Int = { $0.port ?? ($0.scheme?.lowercased() == "https" ? 443 : 80) }
        return url.user == nil && url.password == nil && url.scheme?.lowercased() == site.scheme?.lowercased()
            && url.host?.lowercased() == site.host?.lowercased() && port(url) == port(site)
    }
    @objc private func loadSite() {
        guard let site else { showSetup(); return }
        hideNotice(); failedURL = nil; web.load(URLRequest(url: site))
    }
    @objc private func retry() {
        guard let site else { showSetup(); return }
        let target = trusted(failedURL) ? failedURL! : trusted(web.url) ? web.url! : site
        hideNotice(); web.load(URLRequest(url: target))
    }
    @objc private func goBack() { hideNotice(); if web.canGoBack { web.goBack() } }
    private func openExternal(_ url: URL) {
        guard let scheme = url.scheme?.lowercased(), ["https", "tel", "mailto", "geo", "upi", "tez", "phonepe", "paytmmp"].contains(scheme) else { return }
        UIApplication.shared.open(url, options: [:])
    }
    func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        guard let url = navigationAction.request.url else { decisionHandler(.cancel); return }
        // HTTPS payment frames may load inside the trusted website. Top-level navigation stays first-party.
        if navigationAction.targetFrame?.isMainFrame == false { decisionHandler(.allow); return }
        if trusted(url) { decisionHandler(.allow) } else { openExternal(url); decisionHandler(.cancel) }
    }
    func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration, for navigationAction: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
        if let url = navigationAction.request.url {
            if trusted(url) { web.load(navigationAction.request) } else { openExternal(url) }
        }
        return nil
    }
    func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
        hideNotice(); failedURL = nil; progress.alpha = 1
    }
    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) { progress.alpha = 0 }
    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) { connectionFailed(error) }
    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) { connectionFailed(error) }
    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) { retry() }
    func webView(_ webView: WKWebView, decidePolicyFor navigationResponse: WKNavigationResponse, decisionHandler: @escaping (WKNavigationResponsePolicy) -> Void) {
        if navigationResponse.isForMainFrame, let response = navigationResponse.response as? HTTPURLResponse, response.statusCode >= 500 {
            failedURL = response.url; decisionHandler(.cancel)
            showPanel(title: "The kitchen will be back soon", message: "The website is temporarily unavailable. Please try again shortly.", action: "Try again", handler: { [weak self] in self?.retry() })
        } else { decisionHandler(.allow) }
    }
    private func connectionFailed(_ error: Error) {
        let nsError = error as NSError
        guard nsError.code != NSURLErrorCancelled else { return }
        failedURL = nsError.userInfo[NSURLErrorFailingURLErrorKey] as? URL
        showPanel(title: "We couldn't connect", message: "Check your connection and try again. For local testing, keep your iPhone and computer on the same Wi-Fi.", action: "Try again", handler: { [weak self] in self?.retry() })
    }
    func webView(_ webView: WKWebView, runJavaScriptAlertPanelWithMessage message: String, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping () -> Void) {
        let alert = UIAlertController(title: "Amma Veetu Suvai", message: message, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default) { _ in completionHandler() })
        present(alert, animated: true)
    }
    func webView(_ webView: WKWebView, runJavaScriptConfirmPanelWithMessage message: String, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping (Bool) -> Void) {
        let alert = UIAlertController(title: "Amma Veetu Suvai", message: message, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "Continue", style: .default) { _ in completionHandler(true) })
        alert.addAction(UIAlertAction(title: "Cancel", style: .cancel) { _ in completionHandler(false) })
        present(alert, animated: true)
    }
    private func showPanel(title: String, message: String, action: String, handler: @escaping () -> Void) {
        hideNotice(); progress.alpha = 0
        let panel = UIView(); panel.backgroundColor = background; panel.translatesAutoresizingMaskIntoConstraints = false
        content.addSubview(panel)
        NSLayoutConstraint.activate([panel.topAnchor.constraint(equalTo: content.topAnchor), panel.bottomAnchor.constraint(equalTo: content.bottomAnchor), panel.leadingAnchor.constraint(equalTo: content.leadingAnchor), panel.trailingAnchor.constraint(equalTo: content.trailingAnchor)])
        let heading = UILabel(); heading.text = title; heading.font = .preferredFont(forTextStyle: .title1); heading.textColor = green; heading.textAlignment = .center; heading.numberOfLines = 0; heading.adjustsFontForContentSizeCategory = true
        let body = UILabel(); body.text = message; body.font = .preferredFont(forTextStyle: .body); body.textColor = green; body.textAlignment = .center; body.numberOfLines = 0; body.adjustsFontForContentSizeCategory = true
        var config = UIButton.Configuration.filled(); config.title = action; config.baseBackgroundColor = orange; config.baseForegroundColor = .white; config.cornerStyle = .medium
        let button = UIButton(configuration: config, primaryAction: UIAction { _ in handler() })
        let stack = UIStackView(arrangedSubviews: [heading, body, button]); stack.axis = .vertical; stack.spacing = 20; stack.translatesAutoresizingMaskIntoConstraints = false
        panel.addSubview(stack)
        NSLayoutConstraint.activate([stack.centerYAnchor.constraint(equalTo: panel.centerYAnchor), stack.leadingAnchor.constraint(equalTo: panel.leadingAnchor, constant: 28), stack.trailingAnchor.constraint(equalTo: panel.trailingAnchor, constant: -28), button.heightAnchor.constraint(greaterThanOrEqualToConstant: 48)])
        notice = panel
    }
    private func hideNotice() { notice?.removeFromSuperview(); notice = nil }
    private func showSetup() {
        #if DEBUG
        showPanel(title: "Amma Veetu Suvai", message: "Connect this test app to your live website or a local server on the same Wi-Fi.", action: "Website address", handler: { [weak self] in self?.editWebsite() })
        #else
        showPanel(title: "Amma Veetu Suvai", message: "The website address is missing. Please contact support for an updated app.", action: "Try again", handler: { [weak self] in self?.loadSite() })
        #endif
    }
    #if DEBUG
    private func editWebsite() {
        let alert = UIAlertController(title: "Website address", message: "Use the complete HTTPS address. For local testing, a private HTTP address is supported.", preferredStyle: .alert)
        alert.addTextField { field in field.placeholder = "https://your-website.com"; field.text = self.site?.absoluteString; field.keyboardType = .URL; field.autocapitalizationType = .none; field.autocorrectionType = .no }
        alert.addAction(UIAlertAction(title: "Cancel", style: .cancel))
        alert.addAction(UIAlertAction(title: "Connect", style: .default) { [weak self, weak alert] _ in
            guard let self, let text = alert?.textFields?.first?.text, let url = self.validatedOrigin(text) else {
                self?.showPanel(title: "Check the website address", message: "Enter only the HTTPS website origin, without a page path or sign-in details.", action: "Edit address", handler: { [weak self] in self?.editWebsite() }); return
            }
            self.site = url; UserDefaults.standard.set(url.absoluteString, forKey: "developmentSite"); self.loadSite()
        })
        present(alert, animated: true)
    }
    #endif
    @objc private func showMore() {
        let menu = UIAlertController(title: "Amma Veetu Suvai", message: nil, preferredStyle: .actionSheet)
        if let url = trusted(web.url) ? web.url : site {
            menu.addAction(UIAlertAction(title: "Share page", style: .default) { [weak self] _ in
                guard let self else { return }
                let share = UIActivityViewController(activityItems: [url], applicationActivities: nil)
                share.popoverPresentationController?.barButtonItem = self.moreItem
                self.present(share, animated: true)
            })
            menu.addAction(UIAlertAction(title: "Open in browser", style: .default) { _ in UIApplication.shared.open(url) })
            menu.addAction(UIAlertAction(title: "Print / save PDF", style: .default) { [weak self] _ in
                guard let self else { return }
                let printer = UIPrintInteractionController.shared
                printer.printFormatter = self.web.viewPrintFormatter()
                printer.present(from: self.moreItem, animated: true, completionHandler: nil)
            })
        }
        #if DEBUG
        menu.addAction(UIAlertAction(title: "Website address", style: .default) { [weak self] _ in self?.editWebsite() })
        #endif
        menu.addAction(UIAlertAction(title: "Cancel", style: .cancel))
        menu.popoverPresentationController?.barButtonItem = moreItem
        present(menu, animated: true)
    }
}
