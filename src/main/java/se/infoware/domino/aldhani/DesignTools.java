package se.infoware.domino.aldhani;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DesignTools {
    static final int MAX_CHARS = 100_000;
    static final int PAGE = 40_000;

    private static final Map<String, String> COLLECTIONS = new LinkedHashMap<>();
    private static final List<String> COLLECTION_NAMES;
    private static final List<String> SINGLETONS = List.of(
            "about",
            "acl",
            "applicationproperties",
            "databasescript",
            "dbicon",
            "launchsettings",
            "using",
            "xspproperties");
    private static final Set<String> FILE_TYPES = Set.of(
            "database", "notes_database", "1247",
            "template", "1248",
            "replica_candidate", "1245",
            "template_candidate", "1246");
    private static final Set<String> CREATABLE_NOTES = Set.of(
            "about", "using", "databasescript", "xspproperties");
    private static final Set<String> UPDATABLE_NOTES = Set.of(
            "about", "using", "databasescript", "xspproperties", "applicationproperties", "dbicon");
    private static final Set<String> DELETABLE_NOTES = CREATABLE_NOTES;
    private static final Set<String> KINDED = Set.of("agents", "scriptlibraries", "javasources");
    private static final Set<String> READ_NAMES = Set.of(
            "list_databases", "list_design", "get_design", "export_design", "inventory_design",
            "search_design", "list_templates", "preview_starter", "get_content",
            "list_fields", "list_columns", "get_design_summary", "diff_design", "list_agents_schedule",
            "compare_inventories", "list_acl_entries", "list_acl_roles",
            "repo_path", "repo_status", "sync_repo", "debug_kyber");
    private static final Set<String> WRITE_NAMES = Set.of(
            "list_databases", "list_design", "get_design", "export_design", "inventory_design",
            "search_design", "list_templates", "preview_starter", "get_content",
            "list_fields", "list_columns", "get_design_summary", "diff_design", "list_agents_schedule",
            "compare_inventories", "list_acl_entries", "list_acl_roles",
            "repo_path", "repo_status", "sync_repo", "debug_kyber",
            "create_database", "create_database_from_template", "set_db_title", "set_kyber_enabled",
            "create_design", "update_design", "patch_design",
            "copy_design", "rename_design", "update_content", "recompile_lotusscript",
            "inherit_design", "import_design", "import_design_element", "delete_design", "validate_design");
    /** Listed only when {@code allowWrite} and {@code allowAclWrite} are both true. */
    private static final Set<String> ACL_WRITE_NAMES = Set.of(
            "set_acl_entry", "delete_acl_entry", "create_acl_role", "delete_acl_role", "replace_acl");
    /** Listed only when {@code allowWrite} and {@code allowDatabaseDelete} are both true. */
    private static final Set<String> DATABASE_DELETE_NAMES = Set.of("delete_database");
    private static final int SKIPPED_DETAIL_LIMIT = 50;
    private static final Set<String> SEARCH_MATCH = Set.of("name", "dxl", "both");
    private static final Set<String> FIELD_TYPES = Set.of("form", "subform");
    private static final Set<String> COLUMN_TYPES = Set.of("view", "folder");
    private static final Set<String> CONTENT_TYPES = Set.of("image", "fileresource", "jar", "dbicon");
    private static final String XML = "text/xml; charset=utf-8";
    private static final String JSON = "application/json; charset=utf-8";
    private static final Set<String> VOLATILE_DXL_ATTRS = Set.of(
            "noteid", "unid", "replicaid", "sequence", "updatedby", "wassignedby",
            "lastmodified", "lastaccessed", "created", "modified", "revision",
            "designerversion", "fromtemplate", "templatemodifiedtime", "database",
            "adminserver", "path", "formatnoteid", "codepath", "maintenanceversion",
            "version", "sign", "summary");
    private static final String[] VOLATILE_DXL_TAGS = {
            "noteinfo", "revisions", "updatedby", "wassignedby", "revision", "creation",
            "modified", "lastmodified", "lastaccessed", "logentry", "designchange",
            "rundata", "agentmodified", "datamodified", "designmodified"};
    private static final Pattern XML_DECL = Pattern.compile("<\\?xml\\b[^?]*\\?>", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOCTYPE = Pattern.compile("<!DOCTYPE[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern DXL_TAG = Pattern.compile("<[^>]+>");
    private static final Pattern QUOTED_ATTR = Pattern.compile(
            "\\s+([A-Za-z_:][\\w:.-]*)\\s*=\\s*(['\"])(.*?)\\2");
    private static final Pattern VOLATILE_ITEM = Pattern.compile(
            "(?is)<item\\s+name=(['\"])(?:\\$DesignerBuild|\\$\\$ScriptName|\\$UpdatedBy|"
                    + "\\$Revisions|\\$DesignerVersion|\\$TemplateServerName|\\$ScriptLib_error|"
                    + "\\$FileModDT|\\$EditFilePath)\\1[^>]*(?:/>|>.*?</item>)");

    static {
        alias("agents", "agent");
        alias("applets", "applet");
        alias("compositeapplications", "compositeapplication");
        alias("compositecomponents", "compositecomponent");
        alias("customcontrols", "customcontrol");
        alias("dataconnections", "dataconnection");
        alias("fileresources", "fileresource");
        alias("folders", "folder");
        alias("forms", "form");
        alias("framesets", "frameset");
        alias("images", "image");
        alias("jars", "jar");
        alias("javasources", "javasource");
        alias("navigators", "navigator");
        alias("outlines", "outline");
        alias("pages", "page");
        alias("scriptlibraries", "scriptlibrary");
        alias("sharedactions", "sharedaction");
        alias("sharedcolumns", "sharedcolumn");
        alias("sharedfields", "sharedfield");
        alias("stylesheets", "stylesheet");
        alias("subforms", "subform");
        alias("themes", "theme");
        alias("views", "view");
        alias("webcontent", "webcontent");
        alias("webserviceconsumers", "webserviceconsumer");
        alias("webservices", "webservice");
        alias("wiringproperties", "wiringproperty");
        alias("xpages", "xpage");
        alias("xpagesresources", "xpagesresource");
        alias("designnotes", "designnote");
        COLLECTION_NAMES = List.copyOf(new java.util.LinkedHashSet<>(COLLECTIONS.values()));
    }

    static List<String> collections() {
        return COLLECTION_NAMES;
    }

    static List<String> singletons() {
        return SINGLETONS;
    }

    List<String> allowedNsf() {
        return config.allowedNsf;
    }

    AldhaniConfig config() {
        return config;
    }

    private final AldhaniConfig config;
    private final KyberGet kyber;
    private final DocumentTools documents;

    DesignTools(AldhaniConfig config, KyberGet kyber) {
        this.config = config;
        this.kyber = kyber;
        this.documents = new DocumentTools(config, kyber);
    }

    ToolResult call(String name, Map<String, Object> arguments) {
        try {
            String text = switch (name) {
                case "list_databases" -> listDatabases(arguments);
                case "list_design" -> listDesign(arguments);
                case "get_design" -> getDesign(arguments);
                case "export_design" -> exportDesign(arguments);
                case "inventory_design" -> inventoryDesign(arguments);
                case "search_design" -> searchDesign(arguments);
                case "list_templates" -> listTemplates(arguments);
                case "preview_starter" -> previewStarter(arguments);
                case "get_content" -> getContent(arguments);
                case "list_fields" -> listFields(arguments);
                case "list_columns" -> listColumns(arguments);
                case "get_design_summary" -> getDesignSummary(arguments);
                case "diff_design" -> diffDesign(arguments);
                case "list_agents_schedule" -> listAgentsSchedule(arguments);
                case "compare_inventories" -> compareInventories(arguments);
                case "list_acl_entries" -> listAclEntries(arguments);
                case "list_acl_roles" -> listAclRoles(arguments);
                case "set_acl_entry" -> setAclEntry(arguments);
                case "delete_acl_entry" -> deleteAclEntry(arguments);
                case "create_acl_role" -> createAclRole(arguments);
                case "delete_acl_role" -> deleteAclRole(arguments);
                case "replace_acl" -> replaceAcl(arguments);
                case "repo_path" -> RepoLayout.describe(arguments);
                case "repo_status" -> Json.write(RepoSync.status(config));
                case "sync_repo" -> syncRepo(arguments);
                case "debug_kyber" -> debugKyber();
                case "create_database" -> createDatabase(arguments);
                case "create_database_from_template" -> createDatabaseFromTemplate(arguments);
                case "delete_database" -> deleteDatabase(arguments);
                case "set_db_title" -> setDbTitle(arguments);
                case "set_kyber_enabled" -> setKyberEnabled(arguments);
                case "create_design" -> createDesign(arguments);
                case "update_design" -> updateDesign(arguments);
                case "patch_design" -> patchDesign(arguments);
                case "copy_design" -> copyDesign(arguments);
                case "rename_design" -> renameDesign(arguments);
                case "update_content" -> updateContent(arguments);
                case "recompile_lotusscript" -> recompileLotusScript(arguments);
                case "inherit_design" -> inheritDesign(arguments);
                case "import_design" -> importDesign(arguments);
                case "import_design_element" -> importDesignElement(arguments);
                case "delete_design" -> deleteDesign(arguments);
                case "validate_design" -> validateDesign(arguments);
                case "list_scopes", "get_schema", "list_documents", "get_document", "query_documents",
                        "run_formula", "query_formula",
                        "list_attachments", "get_attachment", "get_richtext",
                        "bulk_get_documents",
                        "add_attachment", "delete_attachment",
                        "bulk_create_documents", "bulk_update_documents",
                        "bulk_delete_documents", "bulk_folder_documents",
                        "enable_rest", "create_document", "update_document", "delete_document",
                        "run_agent", "run_agent_with_context" ->
                        documents.call(name, arguments);
                default -> throw new IllegalArgumentException("Unknown tool " + name);
            };
            return new ToolResult(clip(text), false);
        } catch (IllegalArgumentException ex) {
            return new ToolResult(ex.getMessage(), true);
        } catch (KyberException ex) {
            String detail = ex.status == 0
                    ? ex.getMessage()
                    : "Kyber returned HTTP " + ex.status + ": " + ex.getMessage();
            return new ToolResult(detail, true);
        } catch (RuntimeException ex) {
            if (Thread.currentThread().isInterrupted()) {
                return new ToolResult("Cancelled", true);
            }
            throw ex;
        }
    }

    private String listDatabases(Map<String, Object> arguments) {
        String fileType = Json.string(arguments.get("fileType"));
        if (fileType == null || fileType.isBlank()) {
            fileType = "database";
        }
        if (!FILE_TYPES.contains(fileType)) {
            throw new IllegalArgumentException(
                    "fileType must be database, template, replica_candidate, or template_candidate");
        }
        String body = kyber.get("/api/kyber-v1/databases?" + KyberClient.query("fileType", fileType));
        Map<String, Object> json = Json.object(Json.parse(body));
        Object raw = json.get("databases");
        List<Object> present = new ArrayList<>();
        if (raw instanceof List<?> databases) {
            for (Object item : databases) {
                if (!(item instanceof Map<?, ?> map)) {
                    continue;
                }
                String path = Json.string(map.get("nsfPath"));
                if (path != null && config.allows(path)) {
                    present.add(item);
                }
            }
        }
        List<String> missing = new ArrayList<>();
        for (String allowed : config.allowedNsf) {
            boolean found = false;
            for (Object item : present) {
                String path = Json.string(Json.object(item).get("nsfPath"));
                if (path != null && config.allows(path) && allowed.equalsIgnoreCase(AldhaniConfig.normalizeNsf(path))) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                missing.add(allowed);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("allowedNsf", config.allowedNsf);
        result.put("databases", present);
        result.put("missing", missing);
        Object more = json.get("more");
        if (Boolean.TRUE.equals(more)) {
            result.put("more", true);
        }
        return Json.write(result);
    }

    private String listDesign(Map<String, Object> arguments) {
        DesignKind kind = resolve(required(arguments, "type"));
        if (kind.singleton) {
            throw new IllegalArgumentException(kind.path + " is one design note; use get_design");
        }
        Integer limit = limit(arguments);
        String body = kyber.get("/api/kyber-v1/" + kind.path + "?" + KyberClient.query("nsfPath", nsf(arguments)));
        if (limit == null) {
            return body;
        }
        return applyLimit(body, limit);
    }

    private String createDesign(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        DesignKind kind = resolve(required(arguments, "type"));
        String nsf = writableNsf(arguments);
        String dxl = dxl(arguments, false);
        boolean hasTemplate = present(arguments, "template");
        if (hasTemplate && dxl != null && !dxl.isBlank()) {
            throw new IllegalArgumentException("template cannot be combined with dxl or dxlParts");
        }
        if (kind.singleton) {
            if (!CREATABLE_NOTES.contains(kind.path)) {
                throw new IllegalArgumentException(kind.path + " cannot be created");
            }
            if (present(arguments, "name")) {
                throw new IllegalArgumentException(kind.path + " has no element name");
            }
            if (hasTemplate) {
                throw new IllegalArgumentException(kind.path + " has no template");
            }
            rejectKind(arguments);
            return finish(nsf, writer.exchange(
                    "POST",
                    "/api/kyber-v1/" + kind.path + "?" + KyberClient.query("nsfPath", nsf),
                    dxl == null ? "" : dxl,
                    XML));
        }
        String name = required(arguments, "name");
        String query = KyberClient.query("nsfPath", nsf) + "&" + KyberClient.query("name", name);
        if (KINDED.contains(kind.path)) {
            if (present(arguments, "kind")) {
                query += "&" + KyberClient.query("kind", Json.string(arguments.get("kind")));
            }
        } else if (present(arguments, "kind")) {
            throw new IllegalArgumentException(kind.path + " has no kind");
        }
        if (hasTemplate) {
            query += "&" + KyberClient.query("template", Json.string(arguments.get("template")));
        }
        return finish(nsf, writer.exchange(
                "POST",
                "/api/kyber-v1/" + kind.path + "?" + query,
                dxl == null ? "" : dxl,
                XML));
    }

    private String updateDesign(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        DesignKind kind = resolve(required(arguments, "type"));
        String nsf = writableNsf(arguments);
        String dxl = dxl(arguments, true);
        rejectKind(arguments);
        if ("acl".equals(kind.path)) {
            return replaceAcl(arguments);
        }
        if (kind.singleton) {
            if (!UPDATABLE_NOTES.contains(kind.path)) {
                throw new IllegalArgumentException(kind.path + " cannot be replaced through Aldhani");
            }
            if (present(arguments, "name")) {
                throw new IllegalArgumentException(kind.path + " has no element name");
            }
            return finish(nsf, writer.exchange(
                    "PUT",
                    "/api/kyber-v1/" + kind.path + "?" + KyberClient.query("nsfPath", nsf),
                    dxl,
                    XML));
        }
        String name = required(arguments, "name");
        return finish(nsf, writer.exchange("PUT", elementUrl(kind, name, nsf), dxl, XML));
    }

    private String deleteDesign(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        DesignKind kind = resolve(required(arguments, "type"));
        String nsf = writableNsf(arguments);
        rejectKind(arguments);
        if (present(arguments, "dxl") || arguments.get("dxlParts") instanceof List<?>) {
            throw new IllegalArgumentException("delete_design does not take dxl or dxlParts");
        }
        if (kind.singleton) {
            if (!DELETABLE_NOTES.contains(kind.path)) {
                throw new IllegalArgumentException(kind.path + " cannot be deleted");
            }
            if (present(arguments, "name")) {
                throw new IllegalArgumentException(kind.path + " has no element name");
            }
            return finish(nsf, writer.exchange(
                    "DELETE",
                    "/api/kyber-v1/" + kind.path + "?" + KyberClient.query("nsfPath", nsf),
                    null,
                    null));
        }
        String name = required(arguments, "name");
        return finish(nsf, writer.exchange("DELETE", elementUrl(kind, name, nsf), null, null));
    }

    private String finish(String nsf, String body) {
        if (!config.syncs(nsf)) {
            if (config.repoRoot == null) {
                Map<String, Object> skipped = new LinkedHashMap<>();
                skipped.put("skipped", true);
                skipped.put("reason",
                        "repoRoot is not set in aldhani.json; Domino was updated but no Package Explorer tree was refreshed. "
                                + "Set repoRoot (absolute, or relative to the Domino data directory) and call sync_repo.");
                return withRepoSync(body, skipped);
            }
            return body;
        }
        Map<String, Object> sync;
        try {
            sync = RepoSync.write(config, kyber, nsf);
        } catch (RuntimeException ex) {
            if (Thread.currentThread().isInterrupted()) {
                throw ex;
            }
            sync = new LinkedHashMap<>();
            sync.put("nsfPath", nsf);
            sync.put("error", ex.getMessage() == null ? "repo sync failed" : ex.getMessage());
        }
        return withRepoSync(body, sync);
    }

    private static String withRepoSync(String body, Map<String, Object> sync) {
        try {
            Object parsed = Json.parse(body);
            if (parsed instanceof Map<?, ?> map) {
                Map<String, Object> copy = new LinkedHashMap<>(Json.object(map));
                copy.put("repoSync", sync);
                return Json.write(copy);
            }
        } catch (IllegalArgumentException ignored) {
            // Kyber's body stays as it was when it is not a JSON object.
        }
        return body;
    }

    private String debugKyber() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("kyberBaseUrl", config.kyberBaseUrl);
        Map<String, Object> last = kyber.lastExchange();
        if (last.isEmpty()) {
            result.put("last", Map.of());
        } else {
            result.put("last", last);
        }
        return Json.write(result);
    }

    Map<String, Object> lastKyber() {
        return kyber.lastExchange();
    }

    private String syncRepo(Map<String, Object> arguments) {
        if (config.repoRoot == null) {
            throw new IllegalArgumentException(
                    "repoRoot is not set in aldhani.json; set it to an absolute directory "
                            + "(or a path relative to the Domino data directory) then call sync_repo again");
        }
        String given = Json.string(arguments.get("nsfPath"));
        List<String> targets = new ArrayList<>();
        if (given == null || given.isBlank()) {
            targets.addAll(config.syncTargets());
        } else {
            String nsf = nsf(arguments);
            if (!config.syncs(nsf)) {
                throw new IllegalArgumentException("NSF is not in repoNsf: " + nsf);
            }
            targets.add(nsf);
        }
        if (targets.isEmpty()) {
            throw new IllegalArgumentException("repoNsf is empty");
        }
        List<Object> databases = new ArrayList<>();
        int total = targets.size();
        for (int i = 0; i < targets.size(); i++) {
            String target = targets.get(i);
            reportProgress("Syncing " + target, i, total);
            databases.add(RepoSync.write(config, kyber, target));
        }
        reportProgress("Finished sync_repo", total, total);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("databases", databases);
        return Json.write(result);
    }

    private String validateDesign(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        Object raw = arguments.get("elements");
        if (!(raw instanceof List<?> elements) || elements.isEmpty()) {
            throw new IllegalArgumentException("elements is required");
        }
        List<Object> normalized = new ArrayList<>();
        for (Object item : elements) {
            if (!(item instanceof Map<?, ?>)) {
                throw new IllegalArgumentException("each element must be an object");
            }
            Map<String, Object> source = Json.object(item);
            String type = Json.string(source.get("type"));
            if (type == null || type.isBlank()) {
                throw new IllegalArgumentException("each element needs a type");
            }
            boolean deleting = Boolean.TRUE.equals(source.get("delete"));
            Map<String, Object> copy = new LinkedHashMap<>();
            copy.put("type", kyberType(type));
            if (source.containsKey("name")) {
                copy.put("name", source.get("name"));
            }
            String piece = dxl(source, !deleting);
            if (piece != null) {
                copy.put("dxl", piece);
            }
            if (source.containsKey("delete")) {
                copy.put("delete", source.get("delete"));
            }
            normalized.add(copy);
        }
        return writer.exchange(
                "POST",
                "/api/kyber-v1/validate?" + KyberClient.query("nsfPath", nsf(arguments)),
                Json.write(Map.of("elements", normalized)),
                JSON);
    }

    private KyberExchange writer() {
        if (!config.allowWrite) {
            throw new IllegalArgumentException("Aldhani writes are off");
        }
        return client();
    }

    private KyberExchange aclWriter() {
        writer();
        if (!config.allowAclWrite) {
            throw new IllegalArgumentException("Aldhani ACL writes are off");
        }
        return client();
    }

    private KyberExchange client() {
        if (kyber instanceof KyberExchange exchange) {
            return exchange;
        }
        throw new IllegalArgumentException("Kyber client cannot write");
    }

    private String listAclEntries(Map<String, Object> arguments) {
        String nsf = nsf(arguments);
        return kyber.get("/api/kyber-v1/acl/entries?" + KyberClient.query("nsfPath", nsf));
    }

    private String listAclRoles(Map<String, Object> arguments) {
        String nsf = nsf(arguments);
        return kyber.get("/api/kyber-v1/acl/roles?" + KyberClient.query("nsfPath", nsf));
    }

    private String setAclEntry(Map<String, Object> arguments) {
        KyberExchange writer = aclWriter();
        String nsf = requireAclWritable(nsf(arguments));
        String name = required(arguments, "name");
        String level = required(arguments, "level");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("level", level);
        if (arguments.containsKey("flags")) {
            body.put("flags", stringArray(arguments, "flags"));
        }
        if (arguments.containsKey("roles")) {
            body.put("roles", stringArray(arguments, "roles"));
        }
        return finish(nsf, writer.exchange(
                "PUT",
                "/api/kyber-v1/acl/entries/" + KyberClient.pathSegment(name)
                        + "?" + KyberClient.query("nsfPath", nsf),
                Json.write(body),
                JSON));
    }

    private String deleteAclEntry(Map<String, Object> arguments) {
        KyberExchange writer = aclWriter();
        String nsf = requireAclWritable(nsf(arguments));
        String name = required(arguments, "name");
        return finish(nsf, writer.exchange(
                "DELETE",
                "/api/kyber-v1/acl/entries/" + KyberClient.pathSegment(name)
                        + "?" + KyberClient.query("nsfPath", nsf),
                null,
                null));
    }

    private String createAclRole(Map<String, Object> arguments) {
        KyberExchange writer = aclWriter();
        String nsf = requireAclWritable(nsf(arguments));
        String name = required(arguments, "name");
        return finish(nsf, writer.exchange(
                "PUT",
                "/api/kyber-v1/acl/roles/" + KyberClient.pathSegment(name)
                        + "?" + KyberClient.query("nsfPath", nsf),
                "",
                JSON));
    }

    private String deleteAclRole(Map<String, Object> arguments) {
        KyberExchange writer = aclWriter();
        String nsf = requireAclWritable(nsf(arguments));
        String name = required(arguments, "name");
        return finish(nsf, writer.exchange(
                "DELETE",
                "/api/kyber-v1/acl/roles/" + KyberClient.pathSegment(name)
                        + "?" + KyberClient.query("nsfPath", nsf),
                null,
                null));
    }

    /**
     * Full ACL replace from DXL. Listed only when ACL writes are on. Kyber keeps the Manager
     * check and refuses a body that drops {@code -Default-} or {@code LocalDomainServers}.
     */
    private String replaceAcl(Map<String, Object> arguments) {
        if (!config.allowAclWrite) {
            throw new IllegalArgumentException("acl cannot be replaced through Aldhani");
        }
        KyberExchange writer = aclWriter();
        String nsf = requireAclWritable(nsf(arguments));
        if (present(arguments, "name")) {
            throw new IllegalArgumentException("acl has no element name");
        }
        rejectKind(arguments);
        String dxl = dxl(arguments, true);
        return finish(nsf, writer.exchange(
                "PUT",
                "/api/kyber-v1/acl?" + KyberClient.query("nsfPath", nsf),
                dxl,
                XML));
    }

    private static List<String> stringArray(Map<String, Object> arguments, String key) {
        Object raw = arguments.get(key);
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> list)) {
            throw new IllegalArgumentException(key + " must be a list of strings");
        }
        List<String> values = new ArrayList<>();
        for (Object item : list) {
            String text = Json.string(item);
            if (text == null) {
                throw new IllegalArgumentException(key + " entries must be text");
            }
            values.add(text);
        }
        return values;
    }

    private static String contentType(Map<String, Object> arguments) {
        String type = AldhaniConfig.lower(required(arguments, "type"));
        type = switch (type) {
            case "images" -> "image";
            case "fileresources" -> "fileresource";
            case "jars" -> "jar";
            default -> type;
        };
        if (!CONTENT_TYPES.contains(type)) {
            throw new IllegalArgumentException("type must be image, fileresource, jar, or dbicon");
        }
        return type;
    }

    private String getDesign(Map<String, Object> arguments) {
        boolean byUnid = present(arguments, "unid");
        boolean byNoteId = present(arguments, "noteId");
        if (byUnid || byNoteId) {
            if (byUnid && byNoteId) {
                throw new IllegalArgumentException("pass unid or noteId, not both");
            }
            if (present(arguments, "type") || present(arguments, "name")) {
                throw new IllegalArgumentException("unid or noteId lookup does not take type or name");
            }
            String query = KyberClient.query("nsfPath", nsf(arguments));
            if (byUnid) {
                query += "&" + KyberClient.query("unid", required(arguments, "unid"));
            } else {
                query += "&" + KyberClient.query("noteId", required(arguments, "noteId"));
            }
            if (Boolean.FALSE.equals(arguments.get("includeDxl"))) {
                query += "&includeDxl=false";
            }
            return page(kyber.get("/api/kyber-v1/lookup?" + query), arguments);
        }
        DesignKind kind = resolve(required(arguments, "type"));
        if (kind.singleton) {
            if (present(arguments, "name")) {
                throw new IllegalArgumentException(kind.path + " has no element name");
            }
            if ("launchsettings".equals(kind.path)) {
                return page(readLaunchSettings(nsf(arguments), true), arguments);
            }
            return page(kyber.get("/api/kyber-v1/" + kind.path + "?" + KyberClient.query("nsfPath", nsf(arguments))), arguments);
        }
        String name = required(arguments, "name");
        return page(kyber.get(elementUrl(kind, name, nsf(arguments))), arguments);
    }

    private String searchDesign(Map<String, Object> arguments) {
        String query = KyberClient.query("nsfPath", nsf(arguments))
                + "&" + KyberClient.query("q", required(arguments, "q"));
        String types = typesCsv(arguments.get("types"));
        if (types != null) {
            query += "&" + KyberClient.query("types", types);
        }
        if (present(arguments, "match")) {
            String match = Json.string(arguments.get("match"));
            if (!SEARCH_MATCH.contains(match)) {
                throw new IllegalArgumentException("match must be name, dxl, or both");
            }
            query += "&" + KyberClient.query("match", match);
        }
        Integer limit = limit(arguments);
        if (limit != null) {
            if (limit > 200) {
                throw new IllegalArgumentException("limit must be at most 200");
            }
            query += "&limit=" + limit;
        }
        return kyber.get("/api/kyber-v1/search?" + query);
    }

    private String listFields(Map<String, Object> arguments) {
        String type = structureType(arguments, FIELD_TYPES, "form or subform");
        String query = KyberClient.query("nsfPath", nsf(arguments))
                + "&" + KyberClient.query("type", type)
                + "&" + KyberClient.query("name", required(arguments, "name"));
        return kyber.get("/api/kyber-v1/fields?" + query);
    }

    private String listColumns(Map<String, Object> arguments) {
        String type = structureType(arguments, COLUMN_TYPES, "view or folder");
        String query = KyberClient.query("nsfPath", nsf(arguments))
                + "&" + KyberClient.query("type", type)
                + "&" + KyberClient.query("name", required(arguments, "name"));
        return kyber.get("/api/kyber-v1/columns?" + query);
    }

    private String getDesignSummary(Map<String, Object> arguments) {
        boolean byUnid = present(arguments, "unid");
        boolean byNoteId = present(arguments, "noteId");
        String query = KyberClient.query("nsfPath", nsf(arguments));
        if (byUnid || byNoteId) {
            if (byUnid && byNoteId) {
                throw new IllegalArgumentException("pass unid or noteId, not both");
            }
            if (present(arguments, "type") || present(arguments, "name")) {
                throw new IllegalArgumentException("unid or noteId summary does not take type or name");
            }
            if (byUnid) {
                query += "&" + KyberClient.query("unid", required(arguments, "unid"));
            } else {
                query += "&" + KyberClient.query("noteId", required(arguments, "noteId"));
            }
        } else {
            DesignKind kind = resolve(required(arguments, "type"));
            if ("launchsettings".equals(kind.path)) {
                if (present(arguments, "name")) {
                    throw new IllegalArgumentException(kind.path + " has no element name");
                }
                return page(readLaunchSettings(nsf(arguments), Boolean.TRUE.equals(arguments.get("includeDxl"))), arguments);
            }
            query += "&" + KyberClient.query("type", kyberType(kind.path));
            if (kind.singleton) {
                if (present(arguments, "name")) {
                    throw new IllegalArgumentException(kind.path + " has no element name");
                }
            } else {
                query += "&" + KyberClient.query("name", required(arguments, "name"));
            }
        }
        if (Boolean.TRUE.equals(arguments.get("includeDxl"))) {
            query += "&includeDxl=true";
        }
        return page(kyber.get("/api/kyber-v1/summary?" + query), arguments);
    }

    private String diffDesign(Map<String, Object> arguments) {
        String nsf = nsf(arguments);
        boolean hasDxl = present(arguments, "dxl");
        boolean hasNested = arguments.get("left") instanceof Map<?, ?>
                || arguments.get("right") instanceof Map<?, ?>;
        if (hasDxl || hasNested) {
            Map<String, Object> body = new LinkedHashMap<>();
            if (hasNested) {
                if (arguments.get("left") instanceof Map<?, ?> left) {
                    body.put("left", normalizeDiffSide(Json.object(left)));
                }
                if (arguments.get("right") instanceof Map<?, ?> right) {
                    body.put("right", normalizeDiffSide(Json.object(right)));
                }
            } else {
                DesignKind kind = resolve(required(arguments, "type"));
                body.put("type", kyberType(kind.path));
                body.put("name", required(arguments, "name"));
                body.put("dxl", required(arguments, "dxl"));
                if (present(arguments, "toName")) {
                    body.put("toName", Json.string(arguments.get("toName")));
                }
                if (present(arguments, "toType")) {
                    body.put("toType", kyberType(Json.string(arguments.get("toType"))));
                }
            }
            return client().exchange(
                    "POST",
                    "/api/kyber-v1/diff?" + KyberClient.query("nsfPath", nsf),
                    Json.write(body),
                    JSON);
        }
        DesignKind kind = resolve(required(arguments, "type"));
        String query = KyberClient.query("nsfPath", nsf)
                + "&" + KyberClient.query("type", kyberType(kind.path))
                + "&" + KyberClient.query("name", required(arguments, "name"))
                + "&" + KyberClient.query("toName", required(arguments, "toName"));
        if (present(arguments, "toType")) {
            query += "&" + KyberClient.query("toType", kyberType(Json.string(arguments.get("toType"))));
        }
        return kyber.get("/api/kyber-v1/diff?" + query);
    }

    private String listAgentsSchedule(Map<String, Object> arguments) {
        String query = KyberClient.query("nsfPath", nsf(arguments));
        if (present(arguments, "trigger")) {
            query += "&" + KyberClient.query("trigger", Json.string(arguments.get("trigger")));
        }
        if (Boolean.TRUE.equals(arguments.get("scheduledOnly"))) {
            query += "&scheduledOnly=true";
        }
        return kyber.get("/api/kyber-v1/schedules?" + query);
    }

    private String compareInventories(Map<String, Object> arguments) {
        String leftNsf = nsf(arguments);
        String rightRaw = required(arguments, "toNsfPath");
        String rightNsf = allowlisted(rightRaw);
        if (leftNsf.equalsIgnoreCase(rightNsf)) {
            throw new IllegalArgumentException("toNsfPath must name a different allowlisted NSF");
        }
        reportProgress("Inventory " + leftNsf, 0, 2);
        InventorySnapshot left = inventorySnapshot(leftNsf);
        reportProgress("Inventory " + rightNsf, 1, 2);
        InventorySnapshot right = inventorySnapshot(rightNsf);
        List<Object> onlyLeft = new ArrayList<>();
        List<Object> onlyRight = new ArrayList<>();
        List<Object> changed = new ArrayList<>();
        List<Object> same = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> entry : left.rows.entrySet()) {
            Map<String, Object> other = right.rows.get(entry.getKey());
            if (other == null) {
                onlyLeft.add(entry.getValue());
                continue;
            }
            if (sameDesign(left.dxl.get(entry.getKey()), right.dxl.get(entry.getKey()))) {
                same.add(entry.getValue());
            } else {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("type", entry.getValue().get("type"));
                if (entry.getValue().containsKey("name")) {
                    row.put("name", entry.getValue().get("name"));
                }
                row.put("left", entry.getValue());
                row.put("right", other);
                changed.add(row);
            }
        }
        for (Map.Entry<String, Map<String, Object>> entry : right.rows.entrySet()) {
            if (!left.rows.containsKey(entry.getKey())) {
                onlyRight.add(entry.getValue());
            }
        }
        reportProgress("Finished compare_inventories", 2, 2);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("nsfPath", leftNsf);
        result.put("toNsfPath", rightNsf);
        result.put("onlyInLeft", onlyLeft);
        result.put("onlyInRight", onlyRight);
        result.put("changed", changed);
        result.put("sameCount", same.size());
        return Json.write(result);
    }

    /**
     * Match inventory rows on type and name. UNID stays identity metadata. Design is the same
     * when normalized DXL matches after identity, timestamps, and signer data are stripped.
     */
    private InventorySnapshot inventorySnapshot(String nsf) {
        String body = kyber.get("/api/kyber-v1/export?" + KyberClient.query("nsfPath", nsf));
        Map<String, Object> document = Json.object(Json.parse(body));
        Object raw = document.get("elements");
        if (!(raw instanceof List<?> elements)) {
            throw new IllegalArgumentException("Kyber export has no elements");
        }
        List<Object> inventory = new ArrayList<>();
        Map<String, String> dxlByKey = new LinkedHashMap<>();
        for (Object item : elements) {
            if (!(item instanceof Map<?, ?>)) {
                continue;
            }
            Map<String, Object> element = Json.object(item);
            Map<String, Object> entry = inventoryRow(element);
            if (entry.isEmpty()) {
                continue;
            }
            inventory.add(entry);
            String dxl = Json.string(element.get("dxl"));
            if (dxl != null && !dxl.isBlank()) {
                dxlByKey.put(inventoryKey(entry), dxl);
            }
        }
        recoverSkippedFromTypedReads(nsf, inventory, document.get("skipped"));
        fillMissingUnids(nsf, inventory);
        Map<String, Map<String, Object>> rows = new LinkedHashMap<>();
        for (Object item : inventory) {
            Map<String, Object> entry = Json.object(item);
            String key = inventoryKey(entry);
            if (key == null) {
                continue;
            }
            rows.put(key, entry);
            if (!dxlByKey.containsKey(key)) {
                String dxl = readDesignDxl(nsf, entry);
                if (dxl != null && !dxl.isBlank()) {
                    dxlByKey.put(key, dxl);
                }
            }
        }
        return new InventorySnapshot(rows, dxlByKey);
    }

    private static Map<String, Object> inventoryRow(Map<String, Object> element) {
        Map<String, Object> entry = new LinkedHashMap<>();
        String type = Json.string(element.get("type"));
        if (type != null && !type.isBlank()) {
            entry.put("type", type);
        }
        String name = Json.string(element.get("name"));
        if (name != null && !name.isBlank()) {
            entry.put("name", name);
        }
        String noteId = Json.string(element.get("noteId"));
        if (noteId == null) {
            noteId = Json.string(element.get("noteid"));
        }
        if (noteId != null && !noteId.isBlank()) {
            entry.put("noteId", noteId);
        }
        String unid = Json.string(element.get("unid"));
        if (unid != null && !unid.isBlank()) {
            entry.put("unid", unid);
        }
        return entry;
    }

    private static String inventoryKey(Map<String, Object> element) {
        String type = Json.string(element.get("type"));
        if (type == null || type.isBlank()) {
            return null;
        }
        String name = Json.string(element.get("name"));
        return AldhaniConfig.lower(type) + "\0" + (name == null ? "" : AldhaniConfig.lower(name));
    }

    private String readDesignDxl(String nsf, Map<String, Object> row) {
        String type = Json.string(row.get("type"));
        if (type == null || type.isBlank()) {
            return null;
        }
        try {
            Map<String, Object> arguments = new LinkedHashMap<>();
            arguments.put("nsfPath", nsf);
            arguments.put("type", type);
            String name = Json.string(row.get("name"));
            if (name != null && !name.isBlank()) {
                arguments.put("name", name);
            }
            Map<String, Object> note = Json.object(Json.parse(getDesign(arguments)));
            String dxl = Json.string(note.get("dxl"));
            return dxl == null || dxl.isBlank() ? null : dxl;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static boolean sameDesign(String leftDxl, String rightDxl) {
        if (leftDxl == null || leftDxl.isBlank() || rightDxl == null || rightDxl.isBlank()) {
            return leftDxl == null || leftDxl.isBlank()
                    ? rightDxl == null || rightDxl.isBlank()
                    : false;
        }
        return normalizeDesignDxl(leftDxl).equals(normalizeDesignDxl(rightDxl));
    }

    private static String normalizeDesignDxl(String dxl) {
        String text = XML_DECL.matcher(dxl).replaceAll("");
        text = DOCTYPE.matcher(text).replaceAll("");
        text = peelVolatileAttrs(text);
        for (String tag : VOLATILE_DXL_TAGS) {
            text = Pattern.compile("(?is)<" + tag + "\\b[^>]*>.*?</" + tag + ">").matcher(text).replaceAll("");
            text = Pattern.compile("(?is)<" + tag + "\\b[^>]*/\\s*>").matcher(text).replaceAll("");
        }
        text = VOLATILE_ITEM.matcher(text).replaceAll("");
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        text = text.replaceAll(">\\s+<", "><");
        return text.trim();
    }

    private static String peelVolatileAttrs(String dxl) {
        Matcher tags = DXL_TAG.matcher(dxl);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (tags.find()) {
            out.append(dxl, last, tags.start());
            out.append(peelTag(tags.group()));
            last = tags.end();
        }
        out.append(dxl, last, dxl.length());
        return out.toString();
    }

    private static String peelTag(String tag) {
        Matcher attrs = QUOTED_ATTR.matcher(tag);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (attrs.find()) {
            String name = attrs.group(1);
            if (VOLATILE_DXL_ATTRS.contains(AldhaniConfig.lower(name))) {
                out.append(tag, last, attrs.start());
                last = attrs.end();
            }
        }
        out.append(tag, last, tag.length());
        return out.toString();
    }

    private record InventorySnapshot(
            Map<String, Map<String, Object>> rows,
            Map<String, String> dxl) {
    }

    /**
     * Full design import. The NSF must already be allowlisted. A missing allowlisted file may be
     * created by Kyber. A name that is not allowlisted is refused.
     */
    private String importDesign(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        String nsf = writableNsf(arguments);
        List<Object> elements = importElements(arguments);
        refuseAclImportWithoutAclWrites(elements);
        String query = KyberClient.query("nsfPath", nsf);
        String title = Json.string(arguments.get("dbTitle"));
        if (title != null && !title.isBlank()) {
            query += "&" + KyberClient.query("dbTitle", title.trim());
        }
        if (arguments.containsKey("compile")) {
            query += "&" + KyberClient.query("compile", compileFlag(arguments.get("compile")));
        }
        if (present(arguments, "encryption")) {
            query += "&" + KyberClient.query("encryption", Json.string(arguments.get("encryption")));
        }
        return finish(nsf, writer.exchange(
                "PUT",
                "/api/kyber-v1/import?" + query,
                Json.write(Map.of("elements", elements)),
                JSON));
    }

    private static String compileFlag(Object raw) {
        if (raw instanceof Boolean flag) {
            return flag ? "true" : "false";
        }
        String text = Json.string(raw);
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("compile must be true or false");
        }
        String normalized = text.trim().toLowerCase(java.util.Locale.ROOT);
        if ("true".equals(normalized) || "false".equals(normalized)) {
            return normalized;
        }
        throw new IllegalArgumentException("compile must be true or false");
    }

    private static List<Object> importElements(Map<String, Object> arguments) {
        Object raw = arguments.get("elements");
        if (raw == null) {
            String document = dxl(arguments, false);
            if (document != null && !document.isBlank()) {
                Object parsed = Json.parse(document);
                if (!(parsed instanceof Map<?, ?>)) {
                    throw new IllegalArgumentException("dxl must be an export document with elements");
                }
                raw = Json.object(parsed).get("elements");
            }
        } else if (present(arguments, "dxl") || arguments.get("dxlParts") instanceof List<?>) {
            throw new IllegalArgumentException("pass elements or dxl, not both");
        }
        if (!(raw instanceof List<?> source) || source.isEmpty()) {
            throw new IllegalArgumentException("elements is required");
        }
        List<Object> normalized = new ArrayList<>();
        for (Object item : source) {
            if (!(item instanceof Map<?, ?>)) {
                throw new IllegalArgumentException("each element must be an object");
            }
            Map<String, Object> element = Json.object(item);
            String type = Json.string(element.get("type"));
            if (type == null || type.isBlank()) {
                throw new IllegalArgumentException("each element needs a type");
            }
            boolean deleting = Boolean.TRUE.equals(element.get("delete"));
            Map<String, Object> copy = new LinkedHashMap<>();
            copy.put("type", kyberType(type));
            if (element.containsKey("name")) {
                copy.put("name", element.get("name"));
            }
            String piece = dxl(element, !deleting);
            if (piece != null) {
                copy.put("dxl", piece);
            }
            if (element.containsKey("delete")) {
                copy.put("delete", element.get("delete"));
            }
            if (element.containsKey("clone")) {
                copy.put("clone", element.get("clone"));
            }
            normalized.add(copy);
        }
        return normalized;
    }

    /** Full import can replace the ACL. That still needs {@code allowAclWrite}. */
    private void refuseAclImportWithoutAclWrites(List<Object> elements) {
        if (config.allowAclWrite) {
            return;
        }
        for (Object item : elements) {
            Map<String, Object> element = Json.object(item);
            String type = Json.string(element.get("type"));
            if (type != null && "acl".equals(AldhaniConfig.lower(type))) {
                throw new IllegalArgumentException("acl cannot be replaced through Aldhani");
            }
        }
    }

    private String importDesignElement(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        DesignKind kind = resolve(required(arguments, "type"));
        if ("acl".equals(kind.path)) {
            return replaceAcl(arguments);
        }
        if (kind.singleton && !UPDATABLE_NOTES.contains(kind.path) && !CREATABLE_NOTES.contains(kind.path)) {
            throw new IllegalArgumentException(kind.path + " cannot be upserted through Aldhani");
        }
        String nsf = writableNsf(arguments);
        String dxl = dxl(arguments, true);
        rejectKind(arguments);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", kyberType(kind.path));
        body.put("dxl", dxl);
        if (kind.singleton) {
            if (present(arguments, "name")) {
                throw new IllegalArgumentException(kind.path + " has no element name");
            }
        } else if (present(arguments, "name")) {
            body.put("name", Json.string(arguments.get("name")));
        }
        String query = KyberClient.query("nsfPath", nsf)
                + "&" + KyberClient.query("type", kyberType(kind.path));
        if (present(arguments, "name") && !kind.singleton) {
            query += "&" + KyberClient.query("name", Json.string(arguments.get("name")));
        }
        return finish(nsf, writer.exchange(
                "PUT",
                "/api/kyber-v1/upsert?" + query,
                Json.write(body),
                JSON));
    }

    private static String structureType(Map<String, Object> arguments, Set<String> allowed, String label) {
        String type = kyberType(required(arguments, "type"));
        if (!allowed.contains(type)) {
            throw new IllegalArgumentException("type must be " + label);
        }
        return type;
    }

    private static Map<String, Object> normalizeDiffSide(Map<String, Object> side) {
        Map<String, Object> copy = new LinkedHashMap<>(side);
        if (present(copy, "type")) {
            copy.put("type", kyberType(Json.string(copy.get("type"))));
        }
        return copy;
    }

    private String listTemplates(Map<String, Object> arguments) {
        DesignKind kind = resolve(required(arguments, "type"));
        if (kind.singleton) {
            throw new IllegalArgumentException(kind.path + " has no templates");
        }
        String query = KyberClient.query("type", kyberType(kind.path));
        if (KINDED.contains(kind.path)) {
            if (present(arguments, "kind")) {
                query += "&" + KyberClient.query("kind", Json.string(arguments.get("kind")));
            }
        } else if (present(arguments, "kind")) {
            throw new IllegalArgumentException(kind.path + " has no kind");
        }
        if (present(arguments, "nsfPath")) {
            query += "&" + KyberClient.query("nsfPath", nsf(arguments));
        }
        return kyber.get("/api/kyber-v1/templates?" + query);
    }

    private String previewStarter(Map<String, Object> arguments) {
        DesignKind kind = resolve(required(arguments, "type"));
        if (kind.singleton) {
            throw new IllegalArgumentException(kind.path + " has no starter preview");
        }
        String query = KyberClient.query("type", kyberType(kind.path));
        if (present(arguments, "name")) {
            query += "&" + KyberClient.query("name", Json.string(arguments.get("name")));
        }
        if (KINDED.contains(kind.path)) {
            if (present(arguments, "kind")) {
                query += "&" + KyberClient.query("kind", Json.string(arguments.get("kind")));
            }
        } else if (present(arguments, "kind")) {
            throw new IllegalArgumentException(kind.path + " has no kind");
        }
        if (present(arguments, "template")) {
            query += "&" + KyberClient.query("template", Json.string(arguments.get("template")));
        }
        if (present(arguments, "nsfPath")) {
            query += "&" + KyberClient.query("nsfPath", nsf(arguments));
        }
        return client().exchange("POST", "/api/kyber-v1/defaults/preview?" + query, "", JSON);
    }

    private String getContent(Map<String, Object> arguments) {
        String type = contentType(arguments);
        String query = KyberClient.query("nsfPath", nsf(arguments)) + "&" + KyberClient.query("type", type);
        if ("dbicon".equals(type)) {
            if (present(arguments, "name")) {
                throw new IllegalArgumentException("dbicon has no element name");
            }
        } else {
            query += "&" + KyberClient.query("name", required(arguments, "name"));
        }
        return page(kyber.get("/api/kyber-v1/content?" + query), arguments);
    }

    private String updateContent(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        String type = contentType(arguments);
        String nsf = writableNsf(arguments);
        String contentBase64 = required(arguments, "contentBase64");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("contentBase64", contentBase64);
        if (present(arguments, "contentType")) {
            body.put("contentType", Json.string(arguments.get("contentType")));
        }
        String query = KyberClient.query("nsfPath", nsf) + "&" + KyberClient.query("type", type);
        if ("dbicon".equals(type)) {
            if (present(arguments, "name")) {
                throw new IllegalArgumentException("dbicon has no element name");
            }
        } else {
            query += "&" + KyberClient.query("name", required(arguments, "name"));
        }
        return finish(nsf, writer.exchange(
                "PUT",
                "/api/kyber-v1/content?" + query,
                Json.write(body),
                JSON));
    }

    private String recompileLotusScript(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        String nsf = writableNsf(arguments);
        return finish(nsf, writer.exchange(
                "POST",
                "/api/kyber-v1/compile?" + KyberClient.query("nsfPath", nsf),
                null,
                null));
    }

    private String copyDesign(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        DesignKind kind = resolve(required(arguments, "type"));
        if (kind.singleton) {
            throw new IllegalArgumentException(kind.path + " cannot be copied");
        }
        String nsf = nsf(arguments);
        String query = KyberClient.query("nsfPath", nsf)
                + "&" + KyberClient.query("type", kyberType(kind.path))
                + "&" + KyberClient.query("name", required(arguments, "name"))
                + "&" + KyberClient.query("toName", required(arguments, "toName"));
        String dest = nsf;
        if (present(arguments, "toNsfPath")) {
            dest = allowlisted(Json.string(arguments.get("toNsfPath")));
            query += "&" + KyberClient.query("toNsfPath", dest);
        }
        requireWritable(dest);
        return finish(dest, writer.exchange("POST", "/api/kyber-v1/copy?" + query, null, null));
    }

    private String renameDesign(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        DesignKind kind = resolve(required(arguments, "type"));
        if (kind.singleton) {
            throw new IllegalArgumentException(kind.path + " cannot be renamed");
        }
        String nsf = writableNsf(arguments);
        String query = KyberClient.query("nsfPath", nsf)
                + "&" + KyberClient.query("type", kyberType(kind.path))
                + "&" + KyberClient.query("name", required(arguments, "name"))
                + "&" + KyberClient.query("newName", required(arguments, "newName"));
        return finish(nsf, writer.exchange("POST", "/api/kyber-v1/rename?" + query, null, null));
    }

    private String patchDesign(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        DesignKind kind = resolve(required(arguments, "type"));
        if (kind.singleton) {
            throw new IllegalArgumentException(kind.path + " cannot be patched");
        }
        boolean hasComment = arguments.containsKey("comment");
        boolean hasAlias = arguments.containsKey("alias");
        if (!hasComment && !hasAlias) {
            throw new IllegalArgumentException("comment or alias is required");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        if (hasComment) {
            String comment = Json.string(arguments.get("comment"));
            if (comment == null) {
                throw new IllegalArgumentException("comment must be text");
            }
            body.put("comment", comment);
        }
        if (hasAlias) {
            String alias = Json.string(arguments.get("alias"));
            if (alias == null) {
                throw new IllegalArgumentException("alias must be text");
            }
            body.put("alias", alias);
        }
        String nsf = writableNsf(arguments);
        String query = KyberClient.query("nsfPath", nsf)
                + "&" + KyberClient.query("type", kyberType(kind.path))
                + "&" + KyberClient.query("name", required(arguments, "name"));
        return finish(nsf, writer.exchange(
                "PATCH",
                "/api/kyber-v1/patch?" + query,
                Json.write(body),
                JSON));
    }

    private String exportDesign(Map<String, Object> arguments) {
        String nsf = nsf(arguments);
        reportProgress("Exporting " + nsf, 0, 1);
        String body = page(kyber.get("/api/kyber-v1/export?" + KyberClient.query("nsfPath", nsf)), arguments);
        reportProgress("Finished export_design", 1, 1);
        return body;
    }

    private String inventoryDesign(Map<String, Object> arguments) {
        String nsf = nsf(arguments);
        reportProgress("Inventory " + nsf, 0, 1);
        String body = kyber.get("/api/kyber-v1/export?" + KyberClient.query("nsfPath", nsf));
        Map<String, Object> document = Json.object(Json.parse(body));
        Object raw = document.get("elements");
        if (!(raw instanceof List<?> elements)) {
            throw new IllegalArgumentException("Kyber export has no elements");
        }
        List<Object> inventory = new ArrayList<>();
        for (Object item : elements) {
            Map<String, Object> element = Json.object(item);
            Map<String, Object> entry = new LinkedHashMap<>();
            String type = Json.string(element.get("type"));
            if (type != null && !type.isBlank()) {
                entry.put("type", type);
            }
            String name = Json.string(element.get("name"));
            if (name != null && !name.isBlank()) {
                entry.put("name", name);
            }
            String noteId = Json.string(element.get("noteId"));
            if (noteId == null) {
                noteId = Json.string(element.get("noteid"));
            }
            if (noteId != null && !noteId.isBlank()) {
                entry.put("noteId", noteId);
            }
            String unid = Json.string(element.get("unid"));
            if (unid != null && !unid.isBlank()) {
                entry.put("unid", unid);
            }
            inventory.add(entry);
        }
        List<Object> skipped = recoverSkippedFromTypedReads(nsf, inventory, document.get("skipped"));
        fillMissingUnids(nsf, inventory);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("nsfPath", nsf);
        Object replicaId = document.get("replicaId");
        if (replicaId == null) {
            replicaId = document.get("replicaid");
        }
        if (replicaId != null) {
            result.put("replicaId", replicaId);
        }
        result.put("elementCount", inventory.size());
        result.put("elements", inventory);
        if (!skipped.isEmpty()) {
            result.put("skipped", skipped.size());
            List<Object> details = new ArrayList<>();
            int limit = Math.min(skipped.size(), SKIPPED_DETAIL_LIMIT);
            for (int i = 0; i < limit; i++) {
                details.add(skipped.get(i));
            }
            if (!details.isEmpty()) {
                result.put("skippedElements", details);
            }
        }
        reportProgress("Finished inventory_design", 1, 1);
        return Json.write(result);
    }

    /**
     * Kyber exports launch settings from the workspace icon note and has no {@code /launchsettings}
     * collection. Read the same DXL {@code export_design} already returns.
     */
    private String readLaunchSettings(String nsf, boolean includeDxl) {
        Map<String, Object> element = launchSettingsElement(nsf);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", "launchsettings");
        String noteId = noteIdOf(element);
        if (noteId != null) {
            result.put("noteId", noteId);
        }
        String unid = Json.string(element.get("unid"));
        if (unid != null && !unid.isBlank()) {
            result.put("unid", unid);
        }
        if (includeDxl) {
            String dxl = Json.string(element.get("dxl"));
            if (dxl == null || dxl.isBlank()) {
                throw new IllegalArgumentException("launchsettings export has no DXL");
            }
            result.put("dxl", dxl);
        }
        return Json.write(result);
    }

    private Map<String, Object> launchSettingsElement(String nsf) {
        String body = kyber.get("/api/kyber-v1/export?" + KyberClient.query("nsfPath", nsf));
        Map<String, Object> document = Json.object(Json.parse(body));
        Object raw = document.get("elements");
        if (!(raw instanceof List<?> elements)) {
            throw new IllegalArgumentException("Kyber export has no elements");
        }
        for (Object item : elements) {
            if (!(item instanceof Map<?, ?>)) {
                continue;
            }
            Map<String, Object> element = Json.object(item);
            String type = Json.string(element.get("type"));
            if (type != null && "launchsettings".equals(AldhaniConfig.lower(type))) {
                return element;
            }
        }
        throw new IllegalArgumentException("launchsettings not found");
    }

    /**
     * Kyber export can skip a style sheet or shared column that typed GET still reads. Add those
     * notes from {@code list_design}, or from {@code get_design} when the list row is missing.
     * Notes that typed reads also cannot return stay in {@code skipped}.
     */
    private List<Object> recoverSkippedFromTypedReads(String nsf, List<Object> inventory, Object skippedRaw) {
        List<Object> remaining = new ArrayList<>();
        if (!(skippedRaw instanceof List<?> skipped) || skipped.isEmpty()) {
            return remaining;
        }
        Set<String> present = new LinkedHashSet<>();
        for (Object item : inventory) {
            if (item instanceof Map<?, ?>) {
                String key = inventoryKey(Json.object(item));
                if (key != null) {
                    present.add(key);
                }
            }
        }
        Map<String, List<Map<String, Object>>> pending = new LinkedHashMap<>();
        for (Object item : skipped) {
            if (!(item instanceof Map<?, ?>)) {
                continue;
            }
            Map<String, Object> source = Json.object(item);
            Map<String, Object> row = skippedRow(source);
            String type = Json.string(row.get("type"));
            String name = Json.string(row.get("name"));
            if (type == null || type.isBlank()) {
                if (!row.isEmpty()) {
                    remaining.add(row);
                }
                continue;
            }
            String key = AldhaniConfig.lower(type) + "\0" + (name == null ? "" : AldhaniConfig.lower(name));
            if (present.contains(key)) {
                continue;
            }
            pending.computeIfAbsent(AldhaniConfig.lower(type), ignored -> new ArrayList<>()).add(row);
        }
        String query = KyberClient.query("nsfPath", nsf);
        for (Map.Entry<String, List<Map<String, Object>>> group : pending.entrySet()) {
            DesignKind kind;
            try {
                kind = resolve(group.getKey());
            } catch (IllegalArgumentException ignored) {
                remaining.addAll(group.getValue());
                continue;
            }
            if ("launchsettings".equals(kind.path)) {
                remaining.addAll(group.getValue());
                continue;
            }
            Map<String, Map<String, Object>> listed = Map.of();
            if (!kind.singleton) {
                listed = listedByName(safeGet("/api/kyber-v1/" + kind.path + "?" + query));
            }
            for (Map<String, Object> skip : group.getValue()) {
                Map<String, Object> recovered = recoverSkippedNote(nsf, kind, skip, listed);
                if (recovered == null) {
                    remaining.add(skip);
                    continue;
                }
                String key = inventoryKey(recovered);
                if (key != null && present.add(key)) {
                    inventory.add(recovered);
                }
            }
        }
        return remaining;
    }

    private Map<String, Object> recoverSkippedNote(
            String nsf,
            DesignKind kind,
            Map<String, Object> skip,
            Map<String, Map<String, Object>> listed) {
        String name = Json.string(skip.get("name"));
        Map<String, Object> source = null;
        if (!kind.singleton && name != null && !name.isBlank()) {
            source = listed.get(AldhaniConfig.lower(name));
        }
        if (source == null) {
            source = readTypedNote(nsf, kind, name);
        }
        if (source == null) {
            return null;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("type", kind.singleton ? kind.path : kyberType(kind.path));
        String recoveredName = Json.string(source.get("name"));
        if (recoveredName == null || recoveredName.isBlank()) {
            recoveredName = name;
        }
        if (recoveredName != null && !recoveredName.isBlank()) {
            row.put("name", recoveredName);
        }
        copyIdentity(row, source);
        return row;
    }

    private Map<String, Map<String, Object>> listedByName(String body) {
        Map<String, Map<String, Object>> byName = new LinkedHashMap<>();
        if (body == null) {
            return byName;
        }
        Object parsed;
        try {
            parsed = Json.parse(body);
        } catch (IllegalArgumentException ex) {
            return byName;
        }
        if (!(parsed instanceof Map<?, ?>)) {
            return byName;
        }
        Object raw = Json.object(parsed).get("elements");
        if (!(raw instanceof List<?> elements)) {
            return byName;
        }
        for (Object item : elements) {
            if (!(item instanceof Map<?, ?>)) {
                continue;
            }
            Map<String, Object> element = Json.object(item);
            String name = Json.string(element.get("name"));
            if (name != null && !name.isBlank()) {
                byName.putIfAbsent(AldhaniConfig.lower(name), element);
            }
        }
        return byName;
    }

    private Map<String, Object> readTypedNote(String nsf, DesignKind kind, String name) {
        try {
            Map<String, Object> arguments = new LinkedHashMap<>();
            arguments.put("nsfPath", nsf);
            arguments.put("type", kind.path);
            if (!kind.singleton) {
                if (name == null || name.isBlank()) {
                    return null;
                }
                arguments.put("name", name);
            }
            return Json.object(Json.parse(getDesign(arguments)));
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private String safeGet(String pathAndQuery) {
        try {
            return kyber.get(pathAndQuery);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Map<String, Object> skippedRow(Map<String, Object> source) {
        Map<String, Object> row = new LinkedHashMap<>();
        String type = Json.string(source.get("type"));
        if (type != null && !type.isBlank()) {
            row.put("type", type);
        }
        String name = Json.string(source.get("name"));
        if (name != null && !name.isBlank()) {
            row.put("name", name);
        }
        String message = Json.string(source.get("message"));
        if (message == null) {
            message = Json.string(source.get("error"));
        }
        if (message != null && !message.isBlank()) {
            row.put("message", message);
        }
        return row;
    }

    /**
     * Kyber export copies {@code unid} from DXL {@code noteinfo}. Some Java, XPages, and resource
     * notes omit that attribute, while {@code list_design} still reads the live UNID. Fill those
     * inventory rows from the typed list, or from {@code get_design} for a database note.
     */
    private void fillMissingUnids(String nsf, List<Object> inventory) {
        Map<String, List<Map<String, Object>>> missing = new LinkedHashMap<>();
        for (Object item : inventory) {
            if (!(item instanceof Map<?, ?>)) {
                continue;
            }
            Map<String, Object> row = Json.object(item);
            String unid = Json.string(row.get("unid"));
            if (unid != null && !unid.isBlank()) {
                continue;
            }
            String type = Json.string(row.get("type"));
            if (type == null || type.isBlank()) {
                continue;
            }
            missing.computeIfAbsent(AldhaniConfig.lower(type), key -> new ArrayList<>()).add(row);
        }
        if (missing.isEmpty()) {
            return;
        }
        String query = KyberClient.query("nsfPath", nsf);
        for (Map.Entry<String, List<Map<String, Object>>> group : missing.entrySet()) {
            DesignKind kind;
            try {
                kind = resolve(group.getKey());
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            try {
                if ("launchsettings".equals(kind.path)) {
                    continue;
                }
                if (kind.singleton) {
                    fillFromNote(group.getValue(), kyber.get("/api/kyber-v1/" + kind.path + "?" + query));
                } else {
                    fillFromList(group.getValue(), kyber.get("/api/kyber-v1/" + kind.path + "?" + query));
                }
            } catch (RuntimeException ignored) {
                // Keep the export row when the typed list or get cannot be read.
            }
        }
    }

    private static void fillFromList(List<Map<String, Object>> rows, String body) {
        Object parsed;
        try {
            parsed = Json.parse(body);
        } catch (IllegalArgumentException ex) {
            return;
        }
        if (!(parsed instanceof Map<?, ?>)) {
            return;
        }
        Object raw = Json.object(parsed).get("elements");
        if (!(raw instanceof List<?> elements)) {
            return;
        }
        Map<String, Map<String, Object>> byName = new LinkedHashMap<>();
        Map<String, Map<String, Object>> byNoteId = new LinkedHashMap<>();
        for (Object item : elements) {
            if (!(item instanceof Map<?, ?>)) {
                continue;
            }
            Map<String, Object> element = Json.object(item);
            String name = Json.string(element.get("name"));
            if (name != null && !name.isBlank()) {
                byName.putIfAbsent(AldhaniConfig.lower(name), element);
            }
            String noteId = noteIdOf(element);
            if (noteId != null) {
                byNoteId.putIfAbsent(AldhaniConfig.lower(noteId), element);
            }
        }
        for (Map<String, Object> row : rows) {
            Map<String, Object> match = null;
            String name = Json.string(row.get("name"));
            if (name != null && !name.isBlank()) {
                match = byName.get(AldhaniConfig.lower(name));
            }
            if (match == null) {
                String noteId = noteIdOf(row);
                if (noteId != null) {
                    match = byNoteId.get(AldhaniConfig.lower(noteId));
                }
            }
            copyIdentity(row, match);
        }
    }

    private static void fillFromNote(List<Map<String, Object>> rows, String body) {
        Object parsed;
        try {
            parsed = Json.parse(body);
        } catch (IllegalArgumentException ex) {
            return;
        }
        if (!(parsed instanceof Map<?, ?>)) {
            return;
        }
        Map<String, Object> note = Json.object(parsed);
        for (Map<String, Object> row : rows) {
            copyIdentity(row, note);
        }
    }

    private static void copyIdentity(Map<String, Object> row, Map<String, Object> source) {
        if (source == null) {
            return;
        }
        String unid = Json.string(source.get("unid"));
        if (unid != null && !unid.isBlank()) {
            row.put("unid", unid);
        }
        if (noteIdOf(row) == null) {
            String noteId = noteIdOf(source);
            if (noteId != null) {
                row.put("noteId", noteId);
            }
        }
    }

    private static String noteIdOf(Map<String, Object> row) {
        String noteId = Json.string(row.get("noteId"));
        if (noteId == null) {
            noteId = Json.string(row.get("noteid"));
        }
        if (noteId == null || noteId.isBlank()) {
            return null;
        }
        return noteId;
    }

    private String createDatabase(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        String nsf = creatableNsf(arguments);
        boolean alreadyAllowed = config.allows(nsf);
        String query = KyberClient.query("nsfPath", nsf);
        String title = Json.string(arguments.get("dbTitle"));
        if (title != null && !title.isBlank()) {
            query += "&" + KyberClient.query("dbTitle", title.trim());
        }
        String body = writer.exchange(
                "POST",
                "/api/kyber-v1/database?" + query,
                null,
                null);
        grantIfCreated(nsf, alreadyAllowed, body);
        return finish(nsf, body);
    }

    private String createDatabaseFromTemplate(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        String nsf = creatableNsf(arguments);
        boolean alreadyAllowed = config.allows(nsf);
        String template = AldhaniConfig.normalizeNsf(required(arguments, "templateNsfPath"));
        String query = KyberClient.query("nsfPath", nsf)
                + "&" + KyberClient.query("templateNsfPath", template);
        String title = Json.string(arguments.get("dbTitle"));
        if (title != null && !title.isBlank()) {
            query += "&" + KyberClient.query("dbTitle", title.trim());
        }
        if (present(arguments, "encryption")) {
            query += "&" + KyberClient.query("encryption", Json.string(arguments.get("encryption")));
        }
        String body = writer.exchange(
                "POST",
                "/api/kyber-v1/database/fromTemplate?" + query,
                null,
                null);
        grantIfCreated(nsf, alreadyAllowed, body);
        return finish(nsf, body);
    }

    /**
     * {@code allowWrite} is the create gate. A new name must still be path-safe. An existing
     * allowlisted NSF still has to be writable. A name that is not allowlisted is accepted only
     * for create; later calls can use it after Kyber reports that the file was created.
     */
    private String creatableNsf(Map<String, Object> arguments) {
        if (!config.allowWrite) {
            throw new IllegalArgumentException("NSF is not writable through Aldhani");
        }
        String given = Json.string(arguments.get("nsfPath"));
        String path = (given == null || given.isBlank()) ? config.onlyNsf() : given;
        if (path == null) {
            throw new IllegalArgumentException(
                    "nsfPath is required when more than one database is allowlisted ("
                            + String.join(", ", config.allowedNsf) + ")");
        }
        String normalized = AldhaniConfig.normalizeNsf(path);
        if (config.allows(normalized)) {
            return requireWritable(normalized);
        }
        return normalized;
    }

    private void grantIfCreated(String nsf, boolean alreadyAllowed, String body) {
        if (alreadyAllowed) {
            return;
        }
        if (!createdNew(body)) {
            throw new IllegalArgumentException(
                    "NSF already exists and is not in the Aldhani allowlist: " + nsf);
        }
        config.grantCreated(nsf);
        ActiveConfig.shared().rememberCreated(nsf);
    }

    private static boolean createdNew(String body) {
        if (body == null || body.isBlank()) {
            return false;
        }
        try {
            Object parsed = Json.parse(body);
            if (!(parsed instanceof Map<?, ?>)) {
                return false;
            }
            Map<String, Object> json = Json.object(parsed);
            if (Boolean.FALSE.equals(json.get("success"))) {
                return false;
            }
            Object created = json.get("created");
            if (created instanceof Boolean flag) {
                return flag;
            }
            return Boolean.TRUE.equals(json.get("success"));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Deletes one allowlisted KyberEnabled NSF. {@code allowDatabaseDelete} is the extra gate
     * because the call is destructive. The path stays allowlisted, so a later call fails the
     * same way a missing file does today.
     */
    private String deleteDatabase(Map<String, Object> arguments) {
        KyberExchange writer = databaseDeleteWriter();
        String nsf = writableNsf(arguments);
        return finish(nsf, writer.exchange(
                "DELETE",
                "/api/kyber-v1/database?" + KyberClient.query("nsfPath", nsf),
                null,
                null));
    }

    private KyberExchange databaseDeleteWriter() {
        writer();
        if (!config.allowDatabaseDelete) {
            throw new IllegalArgumentException("Aldhani database delete is off");
        }
        return client();
    }

    private String setDbTitle(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        String nsf = writableNsf(arguments);
        String title = required(arguments, "dbTitle").trim();
        return finish(nsf, writer.exchange(
                "PUT",
                "/api/kyber-v1/database?" + KyberClient.query("nsfPath", nsf)
                        + "&" + KyberClient.query("dbTitle", title),
                null,
                null));
    }

    private String setKyberEnabled(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        String nsf = writableNsf(arguments);
        boolean enabled = enabledFlag(arguments);
        return writer.exchange(
                "PUT",
                "/api/kyber-v1/database/category?" + KyberClient.query("nsfPath", nsf)
                        + "&enabled=" + enabled,
                null,
                null);
    }

    private String inheritDesign(Map<String, Object> arguments) {
        KyberExchange writer = writer();
        String nsf = writableNsf(arguments);
        String query = KyberClient.query("nsfPath", nsf);
        if (present(arguments, "templateServer")) {
            query += "&" + KyberClient.query("templateServer", Json.string(arguments.get("templateServer")));
        }
        return finish(nsf, writer.exchange(
                "POST",
                "/api/kyber-v1/database/inherit?" + query,
                null,
                null));
    }

    private static boolean enabledFlag(Map<String, Object> arguments) {
        Object raw = arguments.get("enabled");
        if (raw instanceof Boolean value) {
            return value;
        }
        String text = Json.string(raw);
        if (text != null) {
            if ("true".equalsIgnoreCase(text) || "1".equals(text) || "yes".equalsIgnoreCase(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text) || "0".equals(text) || "no".equalsIgnoreCase(text)) {
                return false;
            }
        }
        throw new IllegalArgumentException("enabled must be true or false");
    }

    /** A requested part is one slice of the raw Kyber body. Omit part and a large body is summarized instead. */
    static String page(String text, Map<String, Object> arguments) {
        Integer part = part(arguments);
        if (part == null) {
            return text == null ? "" : text;
        }
        String body = text == null ? "" : text;
        int pages = Math.max(1, (body.length() + PAGE - 1) / PAGE);
        if (part >= pages) {
            throw new IllegalArgumentException("part is out of range");
        }
        int start = part * PAGE;
        int end = Math.min(body.length(), start + PAGE);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("part", part);
        result.put("parts", pages);
        result.put("totalChars", body.length());
        result.put("text", body.substring(start, end));
        return Json.write(result);
    }

    private static Integer part(Map<String, Object> arguments) {
        Object value = arguments.get("part");
        if (value == null) {
            return null;
        }
        if (!(value instanceof Number number) || number.longValue() < 0 || number.doubleValue() != number.longValue()) {
            throw new IllegalArgumentException("part must be a non-negative integer");
        }
        if (number.longValue() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("part is out of range");
        }
        return (int) number.longValue();
    }

    private static void alias(String plural, String singular) {
        COLLECTIONS.put(plural, plural);
        if (!plural.equals(singular)) {
            COLLECTIONS.put(singular, plural);
        }
    }

    private static DesignKind resolve(String type) {
        String key = AldhaniConfig.lower(type);
        if (SINGLETONS.contains(key)) {
            return new DesignKind(key, true);
        }
        String collection = COLLECTIONS.get(key);
        if (collection == null) {
            throw new IllegalArgumentException("Unknown Kyber design type " + type);
        }
        return new DesignKind(collection, false);
    }

    private static boolean present(Map<String, Object> arguments, String key) {
        String value = Json.string(arguments.get(key));
        return value != null && !value.isBlank();
    }

    private String nsf(Map<String, Object> arguments) {
        String given = Json.string(arguments.get("nsfPath"));
        String path = (given == null || given.isBlank()) ? config.onlyNsf() : given;
        if (path == null) {
            throw new IllegalArgumentException(
                    "nsfPath is required when more than one database is allowlisted ("
                            + String.join(", ", config.allowedNsf) + ")");
        }
        return allowlisted(path);
    }

    /** Optional progress sink: message, completed steps, total steps. */
    static final ThreadLocal<Progress> PROGRESS = new ThreadLocal<>();

    record Progress(java.util.function.Consumer<ProgressUpdate> sink) {
        void report(String message, int completed, int total) {
            if (sink != null) {
                sink.accept(new ProgressUpdate(message, completed, total));
            }
        }
    }

    record ProgressUpdate(String message, int completed, int total) {
    }

    private void reportProgress(String message, int completed, int total) {
        Progress progress = PROGRESS.get();
        if (progress != null) {
            progress.report(message, completed, total);
        }
    }

    private String writableNsf(Map<String, Object> arguments) {
        return requireWritable(nsf(arguments));
    }

    private String requireWritable(String nsf) {
        if (!config.writes(nsf)) {
            throw new IllegalArgumentException("NSF is not writable through Aldhani: " + nsf);
        }
        return nsf;
    }

    private String requireAclWritable(String nsf) {
        if (!config.writesAcl(nsf)) {
            throw new IllegalArgumentException("NSF is not ACL-writable through Aldhani: " + nsf);
        }
        return nsf;
    }

    private String allowlisted(String path) {
        String normalized = AldhaniConfig.normalizeNsf(path);
        if (!config.allows(normalized)) {
            throw new IllegalArgumentException("NSF is not in the Aldhani allowlist: " + normalized);
        }
        return normalized;
    }

    /** Path-unsafe titles (parentheses) use Kyber {@code /named/{type}?name=}. */
    private static String elementUrl(DesignKind kind, String name, String nsf) {
        String query = KyberClient.query("nsfPath", nsf);
        if (needsNamedRoute(name)) {
            return "/api/kyber-v1/named/" + KyberClient.pathSegment(kyberType(kind.path))
                    + "?" + query + "&" + KyberClient.query("name", name);
        }
        return "/api/kyber-v1/" + kind.path + "/" + KyberClient.pathSegment(name) + "?" + query;
    }

    private static boolean needsNamedRoute(String name) {
        return name.indexOf('(') >= 0 || name.indexOf(')') >= 0;
    }

    private static String typesCsv(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof List<?> list) {
            if (list.isEmpty()) {
                return null;
            }
            List<String> parts = new ArrayList<>();
            for (Object item : list) {
                String type = Json.string(item);
                if (type == null || type.isBlank()) {
                    throw new IllegalArgumentException("types entries must be text");
                }
                parts.add(kyberType(type));
            }
            return String.join(",", parts);
        }
        String text = Json.string(raw);
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }

    private static String required(Map<String, Object> arguments, String key) {
        String value = Json.string(arguments.get(key));
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(key + " is required");
        }
        return value;
    }

    static String clip(String text) {
        if (text == null) {
            return "";
        }
        if (text.length() <= MAX_CHARS) {
            return text;
        }
        Object parsed;
        try {
            parsed = Json.parse(text);
        } catch (IllegalArgumentException ex) {
            return summary(text.length(), null);
        }
        if (!(parsed instanceof Map<?, ?>)) {
            return summary(text.length(), null);
        }
        Map<String, Object> source = Json.object(parsed);
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            copy.put(entry.getKey(), stripDxl(entry.getValue()));
        }
        copy.put("truncated", true);
        copy.put("chars", text.length());
        String written = Json.write(copy);
        if (written.length() <= MAX_CHARS) {
            return written;
        }
        return summary(text.length(), source);
    }

    boolean writesEnabled() {
        return config.allowWrite;
    }

    boolean aclWritesEnabled() {
        return config.allowWrite && config.allowAclWrite;
    }

    boolean databaseDeletesEnabled() {
        return config.allowWrite && config.allowDatabaseDelete;
    }

    boolean agentRunsEnabled() {
        return config.allowWrite && config.allowAgentRun;
    }

    Set<String> names() {
        Set<String> names = new LinkedHashSet<>(config.allowWrite ? WRITE_NAMES : READ_NAMES);
        names.addAll(DocumentTools.READ_NAMES);
        if (config.allowWrite) {
            names.addAll(DocumentTools.WRITE_NAMES);
        }
        if (config.allowWrite && config.allowAclWrite) {
            names.addAll(ACL_WRITE_NAMES);
        }
        if (config.allowWrite && config.allowDatabaseDelete) {
            names.addAll(DATABASE_DELETE_NAMES);
        }
        if (config.allowWrite && config.allowAgentRun) {
            names.addAll(DocumentTools.AGENT_NAMES);
        }
        return Set.copyOf(names);
    }

    private static String applyLimit(String body, int limit) {
        Object parsed;
        try {
            parsed = Json.parse(body);
        } catch (IllegalArgumentException ex) {
            return body;
        }
        if (!(parsed instanceof Map<?, ?>)) {
            return body;
        }
        Map<String, Object> source = Json.object(parsed);
        Object raw = source.get("elements");
        if (!(raw instanceof List<?> elements) || elements.size() <= limit) {
            return body;
        }
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof List<?> list && list.size() == elements.size()) {
                copy.put(entry.getKey(), new ArrayList<>(list.subList(0, limit)));
            } else {
                copy.put(entry.getKey(), value);
            }
        }
        copy.put("truncated", true);
        copy.put("returned", limit);
        copy.put("total", elements.size());
        return Json.write(copy);
    }

    private static Integer limit(Map<String, Object> arguments) {
        Object raw = arguments.get("limit");
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number number) {
            double exact = number.doubleValue();
            int value = number.intValue();
            if (exact == value && value >= 1) {
                return value;
            }
        }
        throw new IllegalArgumentException("limit must be a whole number of at least 1");
    }

    private static String dxl(Map<String, Object> arguments, boolean requiredDxl) {
        Object partsRaw = arguments.get("dxlParts");
        boolean hasParts = partsRaw instanceof List<?>;
        Object raw = arguments.get("dxl");
        if (hasParts && raw != null) {
            throw new IllegalArgumentException("pass dxl or dxlParts, not both");
        }
        if (hasParts) {
            List<?> parts = (List<?>) partsRaw;
            if (parts.isEmpty()) {
                throw new IllegalArgumentException("dxlParts must not be empty");
            }
            StringBuilder joined = new StringBuilder();
            for (Object part : parts) {
                String text = Json.string(part);
                if (text == null) {
                    throw new IllegalArgumentException("dxlParts entries must be text");
                }
                joined.append(text);
            }
            String text = joined.toString();
            if (requiredDxl && text.isBlank()) {
                throw new IllegalArgumentException("dxl is required");
            }
            return text.isEmpty() ? null : text;
        }
        if (raw == null) {
            if (requiredDxl) {
                throw new IllegalArgumentException("dxl is required (or pass dxlParts for a large body)");
            }
            return null;
        }
        String text = Json.string(raw);
        if (text == null) {
            throw new IllegalArgumentException("dxl must be text");
        }
        if (requiredDxl && text.isBlank()) {
            throw new IllegalArgumentException("dxl is required");
        }
        return text;
    }

    private static void rejectKind(Map<String, Object> arguments) {
        if (present(arguments, "kind")) {
            throw new IllegalArgumentException(
                    "kind is only used when creating an agent, script library, or Java source");
        }
    }

    private static String kyberType(String type) {
        DesignKind kind = resolve(type);
        if (kind.singleton
                || "sharedactions".equals(kind.path)
                || "wiringproperties".equals(kind.path)) {
            return kind.path;
        }
        for (Map.Entry<String, String> entry : COLLECTIONS.entrySet()) {
            if (entry.getValue().equals(kind.path) && !entry.getKey().equals(kind.path)) {
                return entry.getKey();
            }
        }
        return kind.path;
    }

    private static Object stripDxl(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if ("dxl".equals(entry.getKey())) {
                    continue;
                }
                copy.put(String.valueOf(entry.getKey()), stripDxl(entry.getValue()));
            }
            return copy;
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>();
            for (Object item : list) {
                copy.add(stripDxl(item));
            }
            return copy;
        }
        return value;
    }

    private static String summary(int chars, Map<String, Object> source) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("truncated", true);
        out.put("chars", chars);
        if (source != null) {
            for (String key : List.of("type", "name", "unid", "noteId", "nsfPath")) {
                Object value = source.get(key);
                if (value != null) {
                    out.put(key, value);
                }
            }
        }
        return Json.write(out);
    }

    record ToolResult(String text, boolean error) {
    }

    private record DesignKind(String path, boolean singleton) {
    }
}
