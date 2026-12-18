package se.infoware.domino.aldhani;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** OAuth 2.1 and OIDC discovery for MCP clients. The design API stays on {@link McpServlet}. */
public class OauthServlet extends HttpServlet {
    private static final int MAX_BODY = 100_000;
    /** Authorize HTML errors only — never raw exception text (info exposure / XSS). */
    private static final Set<String> PUBLIC_AUTHORIZE_ERRORS = Set.of(
            "invalid_request",
            "redirect_uri is not allowed",
            "code_challenge must be S256",
            "The token was not accepted",
            "Aldhani is not configured");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = path(request);
        if (path.endsWith("/authorize")) {
            writeHtml(response, form(request, null));
            return;
        }
        if (path.endsWith("/jwks")) {
            writeJson(response, 200, Json.write(store().jwks()));
            return;
        }
        if (path.contains("oauth-protected-resource")) {
            writeJson(response, 200, Json.write(OauthStore.resource(origin(request))));
            return;
        }
        if (path.contains("openid-configuration") || path.contains("oauth-authorization-server")) {
            writeJson(response, 200, Json.write(metadata(origin(request))));
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = path(request);
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Map<String, String> form = formBody(read(request), request.getContentType());
        try {
            if (path.endsWith("/authorize")) {
                String redirectUri = form.get("redirect_uri");
                String location = store().authorizationRedirect(
                        form.get("client_id"),
                        redirectUri,
                        form.get("code_challenge"),
                        form.get("code_challenge_method"),
                        form.get("state"),
                        subject(),
                        form.get("token"),
                        bearer());
                sendAuthorizationRedirect(response, redirectUri, location);
                return;
            }
            if (path.endsWith("/token")) {
                Map<String, Object> issued = token(form, origin(request));
                String accessToken = Json.string(issued.get("access_token"));
                long expires = issued.get("expires_in") instanceof Number number ? number.longValue() : 600L;
                AccessCookie.attach(response, accessToken, expires, AccessCookie.secureRequest(request));
                writeJson(response, 200, Json.write(issued));
                return;
            }
            if (path.endsWith("/register")) {
                writeJson(response, 201, Json.write(register(form)));
                return;
            }
        } catch (IllegalArgumentException ex) {
            if (path.endsWith("/authorize")) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                writeHtml(response, postedForm(form, publicAuthorizeError(ex)));
                return;
            }
            writeJson(response, 400, Json.write(OauthStore.errorBody(ex.getMessage())));
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private Map<String, Object> token(Map<String, String> form, String origin) {
        String grant = form.get("grant_type");
        OauthStore.Access access;
        if ("authorization_code".equals(grant)) {
            access = store().exchangeCode(
                    form.get("client_id"),
                    form.get("redirect_uri"),
                    form.get("code"),
                    form.get("code_verifier"),
                    origin + "/oauth",
                    origin);
        } else if ("refresh_token".equals(grant)) {
            access = store().refresh(form.get("refresh_token"), origin + "/oauth", origin);
        } else {
            throw new IllegalArgumentException("unsupported_grant_type");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("access_token", access.accessToken());
        body.put("token_type", "Bearer");
        body.put("expires_in", access.expiresIn());
        body.put("refresh_token", access.refreshToken());
        body.put("scope", OauthStore.SCOPE);
        OauthStore.attachClientHints(body);
        return body;
    }

    private Map<String, Object> register(Map<String, String> form) {
        String raw = form.get("redirect_uris");
        List<String> redirects = new ArrayList<>();
        if (raw != null && raw.startsWith("[")) {
            Object parsed = Json.parse(raw);
            if (parsed instanceof List<?> list) {
                for (Object item : list) {
                    String uri = Json.string(item);
                    if (uri != null) {
                        redirects.add(uri);
                    }
                }
            }
        } else if (raw != null && !raw.isBlank()) {
            redirects.add(raw);
        }
        String id = store().register(redirects);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("client_id", id);
        body.put("client_id_issued_at", System.currentTimeMillis() / 1000);
        body.put("redirect_uris", redirects);
        body.put("token_endpoint_auth_method", "none");
        body.put("grant_types", List.of("authorization_code", "refresh_token"));
        return body;
    }

    private static Map<String, Object> metadata(String origin) {
        String issuer = origin + "/oauth";
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("issuer", issuer);
        body.put("authorization_endpoint", issuer + "/authorize");
        body.put("token_endpoint", issuer + "/token");
        body.put("registration_endpoint", issuer + "/register");
        body.put("jwks_uri", issuer + "/jwks");
        body.put("response_types_supported", List.of("code"));
        body.put("grant_types_supported", List.of("authorization_code", "refresh_token"));
        body.put("code_challenge_methods_supported", List.of("S256"));
        body.put("token_endpoint_auth_methods_supported", List.of("none"));
        body.put("scopes_supported", List.of(OauthStore.SCOPE));
        return body;
    }

    private static String postedForm(Map<String, String> form, String error) {
        return page(error, value(form, "client_id"), value(form, "redirect_uri"), value(form, "code_challenge"),
                value(form, "code_challenge_method"), value(form, "state"));
    }

    private static String form(HttpServletRequest request, String error) {
        return page(error, query(request, "client_id"), query(request, "redirect_uri"), query(request, "code_challenge"),
                query(request, "code_challenge_method"), query(request, "state"));
    }

    private static String page(String error, String clientId, String redirect, String challenge, String method, String state) {
        StringBuilder html = new StringBuilder(1200);
        html.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head><meta charset=\"utf-8\"><title>Aldhani</title></head>\n<body>\n");
        html.append("<h1>Aldhani</h1>\n");
        if (error != null && !error.isBlank()) {
            html.append("<p>").append(encodeForHtml(error)).append("</p>\n");
        }
        html.append("<p>Enter the Aldhani caller token from aldhani.json (<code>bearerToken</code>).</p>\n");
        html.append("<p>After the client exchanges the code, send the access token as\n");
        html.append("<code>Authorization: Aldhani &lt;access_token&gt;</code> or\n");
        html.append("<code>X-Aldhani-Token</code>. Domino may consume <code>Authorization: Bearer</code>\n");
        html.append("unless the Internet Site trusts this server as an OIDC provider.</p>\n");
        html.append("<form method=\"post\">\n");
        appendHidden(html, "client_id", clientId);
        appendHidden(html, "redirect_uri", redirect);
        appendHidden(html, "code_challenge", challenge);
        appendHidden(html, "code_challenge_method", method);
        appendHidden(html, "state", state);
        html.append("<label>Token <input type=\"password\" name=\"token\" autocomplete=\"off\" required></label>\n");
        html.append("<button type=\"submit\">Continue</button>\n");
        html.append("</form>\n</body>\n</html>\n");
        return html.toString();
    }

    private static void appendHidden(StringBuilder html, String name, String value) {
        html.append("<input type=\"hidden\" name=\"")
                .append(encodeForHtml(name))
                .append("\" value=\"")
                .append(encodeForHtml(value == null ? "" : value))
                .append("\">\n");
    }

    /**
     * Only fixed OAuth HTML messages — never exception text that could leak internals or inject markup.
     */
    private static String publicAuthorizeError(IllegalArgumentException ex) {
        String message = ex.getMessage();
        if (message != null && PUBLIC_AUTHORIZE_ERRORS.contains(message)) {
            return message;
        }
        return "invalid_request";
    }

    /**
     * Re-check the registered redirect before {@code sendRedirect} so open-redirect taint is cut in-servlet.
     */
    private static void sendAuthorizationRedirect(
            HttpServletResponse response, String redirectUri, String location) throws IOException {
        if (redirectUri == null || redirectUri.isBlank() || location == null || location.isBlank()) {
            throw new IllegalArgumentException("redirect_uri is not allowed");
        }
        if (!OauthStore.httpsOrLoopback(redirectUri)) {
            throw new IllegalArgumentException("redirect_uri is not allowed");
        }
        if (!location.startsWith(redirectUri)) {
            throw new IllegalArgumentException("redirect_uri is not allowed");
        }
        char next = location.length() > redirectUri.length() ? location.charAt(redirectUri.length()) : '?';
        if (next != '?' && next != '&') {
            throw new IllegalArgumentException("redirect_uri is not allowed");
        }
        URI uri;
        try {
            uri = URI.create(location);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("redirect_uri is not allowed");
        }
        String scheme = uri.getScheme();
        if (scheme == null) {
            throw new IllegalArgumentException("redirect_uri is not allowed");
        }
        String lower = scheme.toLowerCase();
        if (!"https".equals(lower) && !"http".equals(lower) && !"cursor".equals(lower)) {
            throw new IllegalArgumentException("redirect_uri is not allowed");
        }
        response.sendRedirect(location);
    }

    private static String value(Map<String, String> form, String key) {
        String text = form.get(key);
        return text == null ? "" : text;
    }

    private String origin(HttpServletRequest request) {
        AldhaniConfig config = liveConfig();
        return PublicOrigin.of(request, config == null ? null : config.publicBaseUrl);
    }

    private static String subject() {
        AldhaniConfig config = liveConfig();
        if (config == null) {
            throw new IllegalArgumentException("Aldhani is not configured");
        }
        if (config.oauthSubject != null && !config.oauthSubject.isBlank()) {
            return config.oauthSubject;
        }
        return config.kyberUser;
    }

    private static String bearer() {
        AldhaniConfig config = liveConfig();
        return config == null ? null : config.bearerToken;
    }

    /** The file when it parses, otherwise the last good configuration. */
    private static AldhaniConfig liveConfig() {
        try {
            return ActiveConfig.shared().open(AldhaniConfig.configFile());
        } catch (Exception ex) {
            return null;
        }
    }

    private static OauthStore store() {
        return OauthStore.open(AldhaniConfig.configFile());
    }

    private static String path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri == null ? "" : uri;
    }

    private static String query(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value;
    }

    private static Map<String, String> formBody(String body, String contentType) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (contentType != null && contentType.contains("application/json") && body.startsWith("{")) {
            Map<String, Object> json = Json.object(Json.parse(body));
            for (Map.Entry<String, Object> entry : json.entrySet()) {
                if (entry.getValue() instanceof List<?> list) {
                    fields.put(entry.getKey(), Json.write(list));
                } else {
                    String text = Json.string(entry.getValue());
                    fields.put(entry.getKey(), text == null ? String.valueOf(entry.getValue()) : text);
                }
            }
            return fields;
        }
        for (String pair : body.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String key = decode(eq < 0 ? pair : pair.substring(0, eq));
            String value = decode(eq < 0 ? "" : pair.substring(eq + 1));
            fields.put(key, value);
        }
        return fields;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String read(HttpServletRequest request) throws IOException {
        StringBuilder body = new StringBuilder();
        char[] buffer = new char[2048];
        try (var reader = request.getReader()) {
            int count;
            while ((count = reader.read(buffer)) >= 0) {
                if (body.length() + count > MAX_BODY) {
                    throw new IOException("OAuth body is too large");
                }
                body.append(buffer, 0, count);
            }
        }
        return body.toString();
    }

    private static void writeJson(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json");
        response.getWriter().write(json);
    }

    private static void writeHtml(HttpServletResponse response, String html) throws IOException {
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/html; charset=utf-8");
        response.setHeader("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'");
        response.getWriter().write(html);
    }

    /** HTML attribute/text encoder — recognized sanitizer shape for XSS sinks. */
    private static String encodeForHtml(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                case '/' -> out.append("&#47;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
