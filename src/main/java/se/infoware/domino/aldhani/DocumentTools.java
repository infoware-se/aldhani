package se.infoware.domino.aldhani;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * DRAPI basis and setup calls for application documents. Design stays on Kyber.
 * The agent names an NSF; this class maps that path to the DRAPI scope.
 */
final class DocumentTools {
    static final Set<String> READ_NAMES = Set.of(
            "list_scopes", "get_schema", "list_documents", "get_document", "query_documents",
            "run_formula", "query_formula",
            "list_attachments", "get_attachment", "get_richtext",
            "bulk_get_documents");
    static final Set<String> WRITE_NAMES = Set.of(
            "enable_rest", "create_document", "update_document", "delete_document",
            "add_attachment", "delete_attachment",
            "bulk_create_documents", "bulk_update_documents", "bulk_delete_documents",
            "bulk_folder_documents");
    static final Set<String> AGENT_NAMES = Set.of("run_agent", "run_agent_with_context");

    private static final String JSON = "application/json; charset=utf-8";

    private final AldhaniConfig config;
    private final KyberGet drapi;

    DocumentTools(AldhaniConfig config, KyberGet drapi) {
        this.config = config;
        this.drapi = drapi;
    }

    String call(String name, Map<String, Object> arguments) {
        return switch (name) {
            case "list_scopes" -> listScopes(arguments);
            case "get_schema" -> getSchema(arguments);
            case "list_documents" -> listDocuments(arguments);
            case "get_document" -> getDocument(arguments);
            case "query_documents" -> queryDocuments(arguments);
            case "run_formula" -> runFormula(arguments);
            case "query_formula" -> queryFormula(arguments);
            case "list_attachments" -> listAttachments(arguments);
            case "get_attachment" -> getAttachment(arguments);
            case "get_richtext" -> getRichText(arguments);
            case "add_attachment" -> addAttachment(arguments);
            case "delete_attachment" -> deleteAttachment(arguments);
            case "bulk_get_documents" -> bulkGetDocuments(arguments);
            case "bulk_create_documents" -> bulkCreateDocuments(arguments);
            case "bulk_update_documents" -> bulkUpdateDocuments(arguments);
            case "bulk_delete_documents" -> bulkDeleteDocuments(arguments);
            case "bulk_folder_documents" -> bulkFolderDocuments(arguments);
            case "enable_rest" -> enableRest(arguments);
            case "create_document" -> createDocument(arguments);
            case "update_document" -> updateDocument(arguments);
            case "delete_document" -> deleteDocument(arguments);
            case "run_agent" -> runAgent(arguments);
            case "run_agent_with_context" -> runAgentWithContext(arguments);
            default -> throw new IllegalArgumentException("Unknown tool " + name);
        };
    }

    private String listScopes(Map<String, Object> arguments) {
        List<String> paths = new ArrayList<>();
        if (present(arguments, "nsfPath") || config.onlyNsf() != null) {
            paths.add(allowlisted(nsf(arguments)));
        } else {
            paths.addAll(config.allowedNsf);
        }
        List<Object> databases = new ArrayList<>();
        for (String nsf : paths) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("nsfPath", nsf);
            row.put("schemas", schemas(nsf));
            databases.add(row);
        }
        return Json.write(Map.of("databases", databases));
    }

    private String getSchema(Map<String, Object> arguments) {
        String nsf = allowlisted(nsf(arguments));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nsfPath", nsf);
        body.put("schemas", schemas(nsf));
        return Json.write(body);
    }

    /**
     * Evaluates a Domino formula. {@code save} writes computed values back and needs
     * {@code allowWrite}. Otherwise the call is a read.
     */
    private String runFormula(Map<String, Object> arguments) {
        boolean save = Boolean.TRUE.equals(arguments.get("save"));
        String nsf = save ? writable(nsf(arguments)) : allowlisted(nsf(arguments));
        String formula = required(arguments, "formula");
        boolean hasUnid = present(arguments, "unid");
        boolean hasQuery = present(arguments, "query");
        if (hasUnid && hasQuery) {
            throw new IllegalArgumentException("pass unid or query, not both");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("formula", formula);
        body.put("save", save);
        body.put("type", "domino");
        body.put("user", "");
        if (hasUnid) {
            body.put("unid", unid(arguments));
        }
        if (hasQuery) {
            body.put("query", Json.string(arguments.get("query")).trim());
        }
        String scope = scopeForNsf(nsf, arguments);
        KyberExchange client = save ? writer() : exchange();
        return client.exchange(
                "POST",
                "/api/v1/run/formula?" + KyberClient.query("dataSource", scope),
                Json.write(body),
                JSON);
    }

    private String queryFormula(Map<String, Object> arguments) {
        String nsf = allowlisted(nsf(arguments));
        String formula = Json.string(arguments.get("formula"));
        if (formula == null || formula.isBlank()) {
            formula = required(arguments, "query");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", formula.trim());
        String mode = Json.string(arguments.get("mode"));
        if (mode != null && !mode.isBlank()) {
            body.put("mode", mode.trim());
        }
        String scope = scopeForNsf(nsf, arguments);
        String query = KyberClient.query("dataSource", scope);
        if (arguments.get("count") instanceof Number count) {
            query += "&" + KyberClient.query("count", Long.toString(count.longValue()));
        }
        if (arguments.get("start") instanceof Number start) {
            query += "&" + KyberClient.query("start", Long.toString(start.longValue()));
        }
        return exchange().exchange(
                "POST",
                "/api/v1/queryformula?" + query,
                Json.write(body),
                JSON);
    }

    private String listAttachments(Map<String, Object> arguments) {
        String id = unid(arguments);
        String nsf = allowlisted(nsf(arguments));
        String scope = scopeForNsf(nsf, arguments);
        String query = KyberClient.query("dataSource", scope);
        if (Boolean.TRUE.equals(arguments.get("includeEmbedded"))) {
            query += "&" + KyberClient.query("includeEmbedded", "true");
        }
        return drapi.get("/api/v1/attachmentnames/" + id + "?" + query);
    }

    private String getAttachment(Map<String, Object> arguments) {
        String id = unid(arguments);
        String name = attachmentName(arguments);
        String nsf = allowlisted(nsf(arguments));
        String scope = scopeForNsf(nsf, arguments);
        byte[] bytes = drapi.getBytes("/api/v1/attachments/" + id + "/"
                + KyberClient.pathSegment(name)
                + "?" + KyberClient.query("dataSource", scope));
        String encoded = Base64.getEncoder().encodeToString(bytes);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("unid", id);
        result.put("name", name);
        result.put("bytes", bytes.length);
        if (encoded.length() > DesignTools.MAX_CHARS) {
            result.put("truncated", true);
            result.put("chars", encoded.length());
            return Json.write(result);
        }
        result.put("contentBase64", encoded);
        return Json.write(result);
    }

    private String getRichText(Map<String, Object> arguments) {
        String id = unid(arguments);
        String format = richTextFormat(arguments);
        String nsf = allowlisted(nsf(arguments));
        String scope = scopeForNsf(nsf, arguments);
        String query = KyberClient.query("dataSource", scope);
        if (present(arguments, "item")) {
            query += "&" + KyberClient.query("item", Json.string(arguments.get("item")).trim());
        }
        if (present(arguments, "mode")) {
            query += "&" + KyberClient.query("mode", Json.string(arguments.get("mode")).trim());
        }
        byte[] bytes = drapi.getBytes("/api/v1/richtext/" + KyberClient.pathSegment(format) + "/"
                + id + "?" + query);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("unid", id);
        result.put("richTextAs", format);
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.length() > DesignTools.MAX_CHARS) {
            result.put("truncated", true);
            result.put("chars", text.length());
            return Json.write(result);
        }
        result.put("text", text);
        return Json.write(result);
    }

    private String addAttachment(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        String id = unid(arguments);
        String name = attachmentName(arguments);
        String encoded = required(arguments, "contentBase64");
        byte[] data;
        try {
            data = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("contentBase64 is not valid Base64");
        }
        String scope = scopeForNsf(nsf, arguments);
        String query = KyberClient.query("dataSource", scope);
        if (present(arguments, "fieldName")) {
            query += "&" + KyberClient.query("fieldName", Json.string(arguments.get("fieldName")).trim());
        }
        String contentType = Json.string(arguments.get("contentType"));
        return writer().postMultipart(
                "/api/v1/attachments/" + id + "?" + query,
                name,
                contentType,
                data);
    }

    private String deleteAttachment(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        String id = unid(arguments);
        String name = attachmentName(arguments);
        String scope = scopeForNsf(nsf, arguments);
        String query = KyberClient.query("dataSource", scope);
        if (present(arguments, "fieldName")) {
            query += "&" + KyberClient.query("fieldName", Json.string(arguments.get("fieldName")).trim());
        }
        return writer().exchange(
                "DELETE",
                "/api/v1/attachments/" + id + "/" + KyberClient.pathSegment(name) + "?" + query,
                null,
                null);
    }

    private static String attachmentName(Map<String, Object> arguments) {
        String name = required(arguments, "name");
        if (name.contains("..")
                || name.indexOf('/') >= 0
                || name.indexOf('\\') >= 0
                || name.indexOf(':') >= 0) {
            throw new IllegalArgumentException("attachment name is not allowed: " + name);
        }
        return name;
    }

    private static String richTextFormat(Map<String, Object> arguments) {
        String format = Json.string(arguments.get("richTextAs"));
        if (format == null || format.isBlank()) {
            return "html";
        }
        String normalized = format.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("plain", "mime", "html", "markdown").contains(normalized)) {
            throw new IllegalArgumentException("richTextAs must be plain, mime, html, or markdown");
        }
        return normalized;
    }

    private String bulkGetDocuments(Map<String, Object> arguments) {
        String nsf = allowlisted(nsf(arguments));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("unids", unids(arguments));
        String mode = Json.string(arguments.get("mode"));
        if (mode != null && !mode.isBlank()) {
            body.put("mode", mode.trim());
        }
        String scope = scopeForNsf(nsf, arguments);
        return exchange().exchange(
                "POST",
                "/api/v1/bulk/unid?" + KyberClient.query("dataSource", scope),
                Json.write(body),
                JSON);
    }

    private String bulkCreateDocuments(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        Object raw = arguments.get("documents");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new IllegalArgumentException("documents must be a non-empty array");
        }
        List<Object> documents = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?>)) {
                throw new IllegalArgumentException("each document must be an object of fields");
            }
            Map<String, Object> document = new LinkedHashMap<>(Json.object(item));
            String form = Json.string(document.get("Form"));
            if (form == null || form.isBlank()) {
                throw new IllegalArgumentException("document.Form is required");
            }
            documents.add(document);
        }
        String scope = scopeForNsf(nsf, arguments);
        return writer().exchange(
                "POST",
                "/api/v1/bulk/create?" + KyberClient.query("dataSource", scope),
                Json.write(Map.of("documents", documents)),
                JSON);
    }

    private String bulkUpdateDocuments(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        String query = required(arguments, "query");
        Object replace = arguments.get("replaceItems");
        if (!(replace instanceof Map<?, ?>) || Json.object(replace).isEmpty()) {
            throw new IllegalArgumentException("replaceItems must be an object of fields");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", query);
        body.put("replaceItems", Json.object(replace));
        String mode = Json.string(arguments.get("mode"));
        if (mode != null && !mode.isBlank()) {
            body.put("mode", mode.trim());
        }
        String scope = scopeForNsf(nsf, arguments);
        return writer().exchange(
                "PATCH",
                "/api/v1/bulk/update?" + KyberClient.query("dataSource", scope),
                Json.write(body),
                JSON);
    }

    private String bulkDeleteDocuments(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("unids", unids(arguments));
        String mode = Json.string(arguments.get("mode"));
        if (mode != null && !mode.isBlank()) {
            body.put("mode", mode.trim());
        }
        String scope = scopeForNsf(nsf, arguments);
        return writer().exchange(
                "POST",
                "/api/v1/bulk/delete?" + KyberClient.query("dataSource", scope),
                Json.write(body),
                JSON);
    }

    private String bulkFolderDocuments(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        String action = required(arguments, "action").toLowerCase(Locale.ROOT);
        if (!"add".equals(action) && !"remove".equals(action)) {
            throw new IllegalArgumentException("action must be add or remove");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", action);
        body.put("folderName", required(arguments, "folderName"));
        body.put("unids", unids(arguments));
        String mode = Json.string(arguments.get("mode"));
        if (mode != null && !mode.isBlank()) {
            body.put("mode", mode.trim());
        }
        String scope = scopeForNsf(nsf, arguments);
        return writer().exchange(
                "POST",
                "/api/v1/bulk/folder?" + KyberClient.query("dataSource", scope),
                Json.write(body),
                JSON);
    }

    private String enableRest(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        String scope = scopeName(arguments, nsf);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("apiName", scope);
        body.put("schemaName", scope);
        body.put("nsfPath", nsf);
        body.put("isActive", true);
        KyberExchange writer = writer();
        try {
            return writer.exchange(
                    "POST",
                    "/api/setup-v1/admin/scope?createSchema=true",
                    Json.write(body),
                    JSON);
        } catch (KyberException ex) {
            if (schemas(nsf).isEmpty()) {
                throw ex;
            }
            return writer.exchange(
                    "POST",
                    "/api/setup-v1/admin/scope",
                    Json.write(body),
                    JSON);
        }
    }

    private String listDocuments(Map<String, Object> arguments) {
        String scope = scopeFor(arguments);
        String view = Json.string(arguments.get("view"));
        if (view == null || view.isBlank()) {
            return drapi.get("/api/v1/lists?" + KyberClient.query("dataSource", scope));
        }
        return drapi.get("/api/v1/lists/" + KyberClient.pathSegment(view.trim())
                + "?" + KyberClient.query("dataSource", scope));
    }

    private String getDocument(Map<String, Object> arguments) {
        String id = unid(arguments);
        String scope = scopeFor(arguments);
        return drapi.get("/api/v1/document/" + id
                + "?" + KyberClient.query("dataSource", scope));
    }

    private String queryDocuments(Map<String, Object> arguments) {
        String scope = scopeFor(arguments);
        String query = required(arguments, "query");
        String mode = mode(arguments);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", query);
        body.put("mode", mode);
        return exchange().exchange(
                "POST",
                "/api/v1/query?" + KyberClient.query("dataSource", scope)
                        + "&" + KyberClient.query("action", "execute")
                        + "&" + KyberClient.query("mode", mode),
                Json.write(body),
                JSON);
    }

    private String createDocument(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        Map<String, Object> document = document(arguments, true);
        String scope = scopeForNsf(nsf, arguments);
        return writer().exchange(
                "POST",
                "/api/v1/document?" + KyberClient.query("dataSource", scope),
                Json.write(document),
                JSON);
    }

    private String updateDocument(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        String id = unid(arguments);
        Map<String, Object> document = document(arguments, false);
        String scope = scopeForNsf(nsf, arguments);
        return writer().exchange(
                "PATCH",
                "/api/v1/document/" + id
                        + "?" + KyberClient.query("dataSource", scope)
                        + "&" + KyberClient.query("mode", mode(arguments)),
                Json.write(document),
                JSON);
    }

    private String deleteDocument(Map<String, Object> arguments) {
        String nsf = writable(nsf(arguments));
        String id = unid(arguments);
        String scope = scopeForNsf(nsf, arguments);
        return writer().exchange(
                "DELETE",
                "/api/v1/document/" + id
                        + "?" + KyberClient.query("dataSource", scope),
                null,
                null);
    }

    /**
     * Runs one NSF agent through DRAPI. Design writes stay on Kyber. The NSF needs a REST
     * schema, the same as document tools.
     */
    private String runAgent(Map<String, Object> arguments) {
        String nsf = runnable(nsf(arguments));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("agentName", required(arguments, "name"));
        Object payload = arguments.get("payload");
        if (payload != null) {
            if (!(payload instanceof Map<?, ?>)) {
                throw new IllegalArgumentException("payload must be an object");
            }
            body.put("payload", Json.object(payload));
        }
        String scope = scopeForNsf(nsf, arguments);
        return agentWriter().exchange(
                "POST",
                "/api/v1/run/agent?" + KyberClient.query("dataSource", scope),
                Json.write(body),
                JSON);
    }

    private String runAgentWithContext(Map<String, Object> arguments) {
        String nsf = runnable(nsf(arguments));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("agentName", required(arguments, "name"));
        body.put("unids", unids(arguments));
        String returnMode = Json.string(arguments.get("returnMode"));
        if (returnMode != null && !returnMode.isBlank()) {
            body.put("returnMode", returnMode.trim());
        }
        String scope = scopeForNsf(nsf, arguments);
        return agentWriter().exchange(
                "POST",
                "/api/v1/run/agentWithContext?" + KyberClient.query("dataSource", scope),
                Json.write(body),
                JSON);
    }

    private String scopeFor(Map<String, Object> arguments) {
        return scopeForNsf(allowlisted(nsf(arguments)), arguments);
    }

    private String scopeForNsf(String nsf, Map<String, Object> arguments) {
        List<Object> found = schemas(nsf);
        if (found.isEmpty()) {
            throw new IllegalArgumentException(
                    "NSF has no DRAPI schema: " + nsf + ". Call enable_rest first.");
        }
        String requested = Json.string(arguments.get("scope"));
        if (requested != null && !requested.isBlank()) {
            String wanted = requested.trim();
            for (Object item : found) {
                if (wanted.equalsIgnoreCase(schemaName(item))) {
                    return schemaName(item);
                }
            }
            throw new IllegalArgumentException("scope is not on this NSF: " + wanted);
        }
        if (found.size() == 1) {
            String name = schemaName(found.get(0));
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("DRAPI schema on " + nsf + " has no scope name");
            }
            return name;
        }
        throw new IllegalArgumentException("scope is required when the NSF has more than one DRAPI schema");
    }

    private List<Object> schemas(String nsf) {
        String raw = drapi.get("/api/setup-v1/schemas?" + KyberClient.query("nsfPath", nsf));
        Object parsed;
        try {
            parsed = Json.parse(raw);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("DRAPI schema list was not JSON");
        }
        if (parsed instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        if (parsed instanceof Map<?, ?>) {
            Map<String, Object> object = Json.object(parsed);
            Object nested = object.get("schemas");
            if (nested instanceof List<?> list) {
                return new ArrayList<>(list);
            }
            if (schemaName(object) != null) {
                return List.of(object);
            }
        }
        return List.of();
    }

    private static String schemaName(Object item) {
        if (item instanceof String text) {
            return text;
        }
        if (!(item instanceof Map<?, ?>)) {
            return null;
        }
        Map<String, Object> schema = Json.object(item);
        for (String key : List.of("schemaName", "apiName", "name", "configName")) {
            String value = Json.string(schema.get(key));
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String scopeName(Map<String, Object> arguments, String nsf) {
        String requested = Json.string(arguments.get("scope"));
        if (requested != null && !requested.isBlank()) {
            return safeScope(requested.trim());
        }
        String file = nsf;
        int slash = Math.max(file.lastIndexOf('/'), file.lastIndexOf('\\'));
        if (slash >= 0) {
            file = file.substring(slash + 1);
        }
        int dot = file.lastIndexOf('.');
        if (dot > 0) {
            file = file.substring(0, dot);
        }
        return safeScope(file.toLowerCase(Locale.ROOT));
    }

    private static String safeScope(String scope) {
        if (!scope.matches("[A-Za-z0-9][A-Za-z0-9._-]*")) {
            throw new IllegalArgumentException("scope must be a DRAPI scope name");
        }
        return scope;
    }

    private Map<String, Object> document(Map<String, Object> arguments, boolean create) {
        Object raw = arguments.get("document");
        if (raw == null) {
            raw = arguments.get("fields");
        }
        if (!(raw instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("document must be an object of fields");
        }
        Map<String, Object> document = new LinkedHashMap<>(Json.object(raw));
        if (create) {
            String form = Json.string(document.get("Form"));
            if (form == null || form.isBlank()) {
                throw new IllegalArgumentException("document.Form is required");
            }
        }
        if (document.isEmpty()) {
            throw new IllegalArgumentException("document must be an object of fields");
        }
        return document;
    }

    private static String unid(Map<String, Object> arguments) {
        return unidValue(required(arguments, "unid"));
    }

    private static String unidValue(String unid) {
        if (!unid.matches("[0-9A-Fa-f]{32}")) {
            throw new IllegalArgumentException("unid must be 32 hex digits");
        }
        return unid;
    }

    private static List<String> unids(Map<String, Object> arguments) {
        Object raw = arguments.get("unids");
        List<String> ids = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                String value = Json.string(item);
                if (value == null || value.isBlank()) {
                    throw new IllegalArgumentException("unids must be 32 hex digits");
                }
                ids.add(unidValue(value.trim()));
            }
        } else if (present(arguments, "unid")) {
            ids.add(unid(arguments));
        }
        if (ids.isEmpty()) {
            throw new IllegalArgumentException("unid or unids is required");
        }
        return ids;
    }

    private static String mode(Map<String, Object> arguments) {
        String mode = Json.string(arguments.get("mode"));
        if (mode == null || mode.isBlank()) {
            return "default";
        }
        return mode.trim();
    }

    private String nsf(Map<String, Object> arguments) {
        String given = Json.string(arguments.get("nsfPath"));
        String path = (given == null || given.isBlank()) ? config.onlyNsf() : given;
        if (path == null) {
            throw new IllegalArgumentException(
                    "nsfPath is required when more than one database is allowlisted ("
                            + String.join(", ", config.allowedNsf) + ")");
        }
        return path;
    }

    private String allowlisted(String path) {
        String normalized = AldhaniConfig.normalizeNsf(path);
        if (!config.allows(normalized)) {
            throw new IllegalArgumentException("NSF is not in the Aldhani allowlist: " + normalized);
        }
        return normalized;
    }

    private String writable(String path) {
        if (!config.allowWrite) {
            throw new IllegalArgumentException("Aldhani writes are off");
        }
        String nsf = allowlisted(path);
        if (!config.writes(nsf)) {
            throw new IllegalArgumentException("NSF is not writable through Aldhani: " + nsf);
        }
        return nsf;
    }

    private String runnable(String path) {
        if (!config.allowAgentRun) {
            throw new IllegalArgumentException("Aldhani agent run is off");
        }
        return writable(path);
    }

    private KyberExchange writer() {
        if (!config.allowWrite) {
            throw new IllegalArgumentException("Aldhani writes are off");
        }
        return exchange();
    }

    private KyberExchange agentWriter() {
        writer();
        if (!config.allowAgentRun) {
            throw new IllegalArgumentException("Aldhani agent run is off");
        }
        return exchange();
    }

    private KyberExchange exchange() {
        if (drapi instanceof KyberExchange exchange) {
            return exchange;
        }
        throw new IllegalArgumentException("DRAPI client cannot write");
    }

    private static boolean present(Map<String, Object> arguments, String key) {
        String value = Json.string(arguments.get(key));
        return value != null && !value.isBlank();
    }

    private static String required(Map<String, Object> arguments, String key) {
        String value = Json.string(arguments.get(key));
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(key + " is required");
        }
        return value.trim();
    }
}
