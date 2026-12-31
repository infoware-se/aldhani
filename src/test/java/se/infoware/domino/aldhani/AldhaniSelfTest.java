package se.infoware.domino.aldhani;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public final class AldhaniSelfTest {
    public static void main(String[] args) throws Exception {
        jsonRoundTrip();
        rejectsBrokenJson();
        rejectsUnsafePaths();
        listsOnlyTheSandbox();
        refusesDatabasesOutsideTheAllowlist();
        readsTheKyberCatalog();
        keepsAShortListAndAWholeElement();
        writesStayOffUntilAsked();
        writesThroughKyberWhenAllowed();
        comparesInventoriesByDesignNotUnid();
        gatesAclWritesUntilAsked();
        wrapsKyberHelpers();
        grantsWritesPerNsf();
        namesAllowlistedPathsWhenNsfIsMissing();
        remembersSessionNsf();
        readsTypesAndInventoryResources();
        speaksMcp();
        speaksTheCurrentProtocol();
        readsANestedDatabaseResource();
        keepsTheLastGoodConfig();
        rejectsAnOversizedPart();
        cancelsARunningCall();
        issuesAnOauthBearer();
        checksTheMcpServlet();
        placesDesignInPackageExplorer();
        syncsExportedDesign();
        inventoriesDesignWithoutDxl();
        fillsInventoryUnidFromListDesign();
        readsLaunchSettingsFromExport();
        fillsInventoryFromTypedReadsWhenExportSkips();
        createsAnAllowlistedDatabase();
        createsANewNsfAndKeepsDesigning();
        deletesAnAllowlistedDatabaseWhenAsked();
        importsAFullDesignIntoAnAllowlistedNsf();
        replacesTheAclWhenAclWritesAreOn();
        documentsRoundTripThroughDrapi();
        runsAnAllowlistedAgentWhenAsked();
        evaluatesAFormulaThroughDrapi();
        readsAndWritesDocumentAttachments();
        bulkDocumentsThroughDrapi();
        System.out.println("aldhani self-test ok");
    }

    private static void jsonRoundTrip() {
        String raw = "{\"a\":\"q\\\"u\\n\",\"n\":2,\"ok\":true,\"z\":null,\"list\":[\"å\"]}";
        Map<String, Object> parsed = Json.object(Json.parse(raw));
        expect("q\"u\n", parsed.get("a"));
        expect(2L, parsed.get("n"));
        expect(Boolean.TRUE, parsed.get("ok"));
        expect(null, parsed.get("z"));
        String written = Json.write(parsed);
        expect(parsed, Json.parse(written));
        String nested = "[".repeat(65) + "]".repeat(65);
        try {
            Json.parse(nested);
            throw new AssertionError("deep JSON must be rejected");
        } catch (IllegalArgumentException expected) {
            expect("JSON is nested too deeply", expected.getMessage());
        }
        try {
            Json.parse("1e999");
            throw new AssertionError("non-finite JSON number must be rejected");
        } catch (IllegalArgumentException expected) {
            expect("Number is out of range", expected.getMessage());
        }
    }

    private static void rejectsBrokenJson() {
        rejectsJson("\"\\uZZZZ\"", "Bad unicode escape");
        rejectsJson("1e", "Bad number");
        rejectsJson("{\"a\":1} trailing", "Trailing data in JSON");
        rejectsJson("\"unclosed", "Unclosed string");
        McpProtocol protocol = new McpProtocol(new DesignTools(sample(), path -> {
            throw new AssertionError(path);
        }));
        McpProtocol.HttpReply parseError = protocol.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\",\"params\":{\"x\":\"\\uZZZZ\"}}");
        expect(400, parseError.status());
        expect(-32700, ((Number) Json.object(Json.object(Json.parse(parseError.body())).get("error")).get("code")).intValue());
    }

    private static void rejectsJson(String raw, String message) {
        try {
            Json.parse(raw);
            throw new AssertionError("accepted " + raw);
        } catch (IllegalArgumentException expected) {
            expect(message, expected.getMessage());
        }
    }

    private static void rejectsUnsafePaths() {
        AldhaniConfig config = sample();
        for (String path : List.of("../kyber.nsf", "/aldhanitest.nsf", "C:/Domino/Data/aldhanitest.nsf")) {
            try {
                config.allows(path);
                throw new AssertionError("accepted " + path);
            } catch (IllegalArgumentException expected) {
                // The path must not be normalized into the allowlist.
            }
        }
        expect(true, config.allows("AldhaniTest.nsf"));
    }

    private static void listsOnlyTheSandbox() {
        DesignTools tools = new DesignTools(sample(), path -> {
            if (!path.startsWith("/api/kyber-v1/databases")) {
                throw new AssertionError(path);
            }
            return """
                    {"databases":[
                      {"nsfPath":"kybertest.nsf","dbTitle":"Kyber"},
                      {"nsfPath":"aldhanitest.nsf","dbTitle":"Aldhani"}
                    ],"more":true}""";
        });
        DesignTools.ToolResult result = tools.call("list_databases", Map.of());
        expect(false, result.error());
        Map<String, Object> json = Json.object(Json.parse(result.text()));
        List<?> databases = (List<?>) json.get("databases");
        expect(1, databases.size());
        expect("aldhanitest.nsf", Json.string(Json.object(databases.get(0)).get("nsfPath")));
        expect(List.of(), json.get("missing"));
        expect(Boolean.TRUE, json.get("more"));
    }

    private static void refusesDatabasesOutsideTheAllowlist() {
        List<String> calls = new ArrayList<>();
        DesignTools tools = new DesignTools(sample(), path -> {
            calls.add(path);
            return "{}";
        });
        DesignTools.ToolResult result = tools.call("get_design", Map.of(
                "type", "form",
                "name", "Main",
                "nsfPath", "kybertest.nsf"));
        expect(true, result.error());
        expect(0, calls.size());
    }

    private static void readsTheKyberCatalog() {
        List<String> calls = new ArrayList<>();
        DesignTools tools = new DesignTools(sample(), path -> {
            calls.add(path);
            return "{}";
        });
        expect(false, tools.call("list_design", Map.of("type", "page")).error());
        expect("/api/kyber-v1/pages?nsfPath=aldhanitest.nsf", calls.get(calls.size() - 1));
        expect(false, tools.call("get_design", Map.of("type", "acl")).error());
        expect("/api/kyber-v1/acl?nsfPath=aldhanitest.nsf", calls.get(calls.size() - 1));
        expect(false, tools.call("list_acl_entries", Map.of()).error());
        expect("/api/kyber-v1/acl/entries?nsfPath=aldhanitest.nsf", calls.get(calls.size() - 1));
        expect(false, tools.call("list_acl_roles", Map.of()).error());
        expect("/api/kyber-v1/acl/roles?nsfPath=aldhanitest.nsf", calls.get(calls.size() - 1));
        expect(true, tools.call("get_design", Map.of("type", "acl", "name", "Main")).error());
        int before = calls.size();
        expect(true, tools.call("list_design", Map.of("type", "defaults")).error());
        expect(true, tools.call("get_design", Map.of("type", "defaults", "name", "form")).error());
        expect(true, tools.call("get_design", Map.of("type", "form")).error());
        expect(true, tools.call("list_design", Map.of("type", "widget")).error());
        expect(before, calls.size());
        expect(31, DesignTools.collections().size());
        expect(8, DesignTools.singletons().size());
        expect(true, DesignTools.singletons().contains("launchsettings"));
        expect(false, sample().allowWrite);
    }

    private static void keepsAShortListAndAWholeElement() {
        RecordingKyber kyber = new RecordingKyber();
        kyber.reply = """
                {"Forms":["A","B","C"],"elements":[{"name":"A"},{"name":"B"},{"name":"C"}]}""";
        DesignTools tools = new DesignTools(sample(), kyber);
        DesignTools.ToolResult limited = tools.call("list_design", Map.of("type", "form", "limit", 1));
        expect(false, limited.error());
        Map<String, Object> json = Json.object(Json.parse(limited.text()));
        expect(List.of("A"), json.get("Forms"));
        expect(1, ((List<?>) json.get("elements")).size());
        expect(Boolean.TRUE, json.get("truncated"));
        expect(1, ((Number) json.get("returned")).intValue());
        expect(3, ((Number) json.get("total")).intValue());
        expect(true, tools.call("list_design", Map.of("type", "form", "limit", 0)).error());

        String dxl = "y".repeat(DesignTools.MAX_CHARS);
        String body = "{\"name\":\"Main\",\"unid\":\"AABBCCDDEEFF00112233445566778899\",\"dxl\":\"" + dxl + "\"}";
        Map<String, Object> clipped = Json.object(Json.parse(DesignTools.clip(body)));
        expect(Boolean.TRUE, clipped.get("truncated"));
        expect(null, clipped.get("dxl"));
        expect("Main", clipped.get("name"));
        expect("AABBCCDDEEFF00112233445566778899", clipped.get("unid"));
        expect(Long.valueOf(body.length()), ((Number) clipped.get("chars")).longValue());

        String raw = "z".repeat(DesignTools.MAX_CHARS + 8);
        String summary = DesignTools.clip(raw);
        expect(false, summary.contains("zzzz"));
        expect(Boolean.TRUE, Json.object(Json.parse(summary)).get("truncated"));
        expect("{}", DesignTools.clip("{}"));

        String paged = DesignTools.page("x".repeat(DesignTools.PAGE + 3), Map.of("part", 1));
        Map<String, Object> page = Json.object(Json.parse(paged));
        expect(1, ((Number) page.get("part")).intValue());
        expect(2, ((Number) page.get("parts")).intValue());
        expect("xxx", page.get("text"));
    }

    private static void writesStayOffUntilAsked() {
        RecordingKyber kyber = new RecordingKyber();
        DesignTools tools = new DesignTools(sample(), kyber);
        expect(false, tools.writesEnabled());
        expect(false, tools.aclWritesEnabled());
        expect(32, tools.names().size());
        DesignTools.ToolResult refused = tools.call("create_design", Map.of("type", "form", "name", "Main"));
        expect(true, refused.error());
        expect(0, kyber.calls.size());
        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        expect(32, definitions.size());
        expect(Boolean.TRUE, Json.object(Json.object(definitions.get(1)).get("annotations")).get("readOnlyHint"));
        McpProtocol.HttpReply call = protocol.handle("""
                {"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"create_design","arguments":{"type":"form","name":"Main"}}}""");
        expect(Boolean.TRUE, Json.object(Json.object(Json.parse(call.body())).get("result")).get("isError"));
        expect(0, kyber.calls.size());
    }

    private static void writesThroughKyberWhenAllowed() {
        RecordingKyber kyber = new RecordingKyber();
        kyber.reply = "{\"ok\":true}";
        DesignTools tools = new DesignTools(writable(), kyber);
        expect(true, tools.writesEnabled());
        expect(false, tools.aclWritesEnabled());
        expect(58, tools.names().size());

        expect(false, tools.call("create_design", Map.of("type", "form", "name", "Main")).error());
        expect("POST /api/kyber-v1/forms?nsfPath=aldhanitest.nsf&name=Main", kyber.calls.get(kyber.calls.size() - 1));
        expect("", kyber.body);
        expect("text/xml; charset=utf-8", kyber.contentType);

        expect(false, tools.call("create_design", Map.of(
                "type", "form", "name", "FromTpl", "template", "SmokeForm")).error());
        expect(true, kyber.calls.get(kyber.calls.size() - 1).contains("template=SmokeForm"));
        expect(true, tools.call("create_design", Map.of(
                "type", "form", "name", "Bad", "template", "X", "dxl", "<form/>")).error());

        expect(false, tools.call("create_design", Map.of(
                "type", "agent", "name", "Nightly", "kind", "java", "dxl", "<agent/>")).error());
        expect(true, kyber.calls.get(kyber.calls.size() - 1).contains("kind=java"));
        expect("<agent/>", kyber.body);

        expect(false, tools.call("update_design", Map.of("type", "form", "name", "Main", "dxl", "<form/>")).error());
        expect("PUT /api/kyber-v1/forms/Main?nsfPath=aldhanitest.nsf", kyber.calls.get(kyber.calls.size() - 1));
        expect("<form/>", kyber.body);

        int before = kyber.calls.size();
        expect(true, tools.call("update_design", Map.of("type", "acl", "dxl", "<acl/>")).error());
        expect(true, tools.call("create_design", Map.of("type", "applicationproperties")).error());
        expect(true, tools.call("delete_design", Map.of("type", "dbicon")).error());
        expect(before, kyber.calls.size());

        expect(false, tools.call("update_design", Map.of("type", "dbicon", "dxl", "<imageresource/>")).error());
        expect("PUT /api/kyber-v1/dbicon?nsfPath=aldhanitest.nsf", kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("delete_design", Map.of("type", "form", "name", "Main")).error());
        expect("DELETE /api/kyber-v1/forms/Main?nsfPath=aldhanitest.nsf", kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("validate_design", Map.of("elements", List.of(
                Map.of("type", "forms", "name", "Main", "dxl", "<form/>"),
                Map.of("type", "sharedaction", "name", "Save", "dxl", "<sharedactions/>")))).error());
        expect("POST /api/kyber-v1/validate?nsfPath=aldhanitest.nsf", kyber.calls.get(kyber.calls.size() - 1));
        expect("application/json; charset=utf-8", kyber.contentType);
        expect(true, kyber.body.contains("\"type\":\"form\""));
        expect(true, kyber.body.contains("\"type\":\"sharedactions\""));

        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        expect(58, definitions.size());
        Map<String, Object> delete = null;
        Map<String, Object> validate = null;
        for (Object raw : definitions) {
            Map<String, Object> tool = Json.object(raw);
            if ("delete_design".equals(tool.get("name"))) {
                delete = tool;
            }
            if ("validate_design".equals(tool.get("name"))) {
                validate = tool;
            }
        }
        expect(true, delete != null);
        expect(Boolean.TRUE, Json.object(delete.get("annotations")).get("destructiveHint"));
        expect(true, validate != null);
        expect(Boolean.TRUE, Json.object(validate.get("annotations")).get("readOnlyHint"));
        expect(true, tools.call("set_acl_entry", Map.of("name", "Alice", "level", "reader")).error());
        expect(0L, kyber.calls.stream().filter(call -> call.contains("/acl/")).count());
    }

    private static void gatesAclWritesUntilAsked() {
        RecordingKyber kyber = new RecordingKyber();
        kyber.reply = "{\"ok\":true}";
        DesignTools tools = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf"],
                  "allowWrite": true,
                  "allowAclWrite": true
                }"""), kyber);
        expect(true, tools.aclWritesEnabled());
        expect(63, tools.names().size());

        expect(false, tools.call("set_acl_entry", Map.of(
                "name", "Alice", "level", "editor", "flags", List.of("person"), "roles", List.of("[App]"))).error());
        expect("PUT /api/kyber-v1/acl/entries/Alice?nsfPath=aldhanitest.nsf",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"level\":\"editor\""));
        expect("application/json; charset=utf-8", kyber.contentType);

        expect(false, tools.call("create_acl_role", Map.of("name", "[App]")).error());
        expect("PUT /api/kyber-v1/acl/roles/%5BApp%5D?nsfPath=aldhanitest.nsf",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("delete_acl_entry", Map.of("name", "Alice")).error());
        expect("DELETE /api/kyber-v1/acl/entries/Alice?nsfPath=aldhanitest.nsf",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("delete_acl_role", Map.of("name", "[App]")).error());
        expect("DELETE /api/kyber-v1/acl/roles/%5BApp%5D?nsfPath=aldhanitest.nsf",
                kyber.calls.get(kyber.calls.size() - 1));

        try {
            AldhaniConfig.parse("""
                    {
                      "kyberBaseUrl": "https://domino.example",
                      "kyberUser": "reader",
                      "kyberPassword": "secret",
                      "bearerToken": "token",
                      "allowedNsf": ["aldhanitest.nsf"],
                      "allowAclWrite": true
                    }""");
            throw new AssertionError("allowAclWrite without allowWrite");
        } catch (IllegalArgumentException expected) {
            expect(true, expected.getMessage().contains("allowAclWrite requires allowWrite"));
        }

        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        expect(63, definitions.size());
    }

    private static void replacesTheAclWhenAclWritesAreOn() {
        RecordingKyber off = new RecordingKyber();
        DesignTools writesOnly = new DesignTools(writable(), off);
        expect(true, writesOnly.call("replace_acl", Map.of("dxl", "<acl/>")).error());
        expect(true, writesOnly.call("update_design", Map.of("type", "acl", "dxl", "<acl/>")).error());
        expect(true, writesOnly.call("import_design_element", Map.of("type", "acl", "dxl", "<acl/>")).error());
        expect(0, off.calls.size());

        RecordingKyber kyber = new RecordingKyber();
        kyber.reply = "{\"ok\":true}";
        DesignTools tools = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf", "readonly.nsf"],
                  "allowWrite": true,
                  "allowAclWrite": true,
                  "writeNsf": ["aldhanitest.nsf"]
                }"""), kyber);
        String acl = "<acl><aclentry name='-Default-' level='reader'/><aclentry name='LocalDomainServers' level='manager'/></acl>";
        expect(false, tools.call("replace_acl", Map.of("nsfPath", "aldhanitest.nsf", "dxl", acl)).error());
        expect("PUT /api/kyber-v1/acl?nsfPath=aldhanitest.nsf", kyber.calls.get(kyber.calls.size() - 1));
        expect(acl, kyber.body);
        expect("text/xml; charset=utf-8", kyber.contentType);

        expect(false, tools.call("replace_acl", Map.of(
                "nsfPath", "aldhanitest.nsf",
                "dxlParts", List.of("<acl>", "<aclentry name='-Default-' level='reader'/></acl>"))).error());
        expect("<acl><aclentry name='-Default-' level='reader'/></acl>", kyber.body);

        expect(false, tools.call("update_design", Map.of(
                "type", "acl", "nsfPath", "aldhanitest.nsf", "dxl", acl)).error());
        expect("PUT /api/kyber-v1/acl?nsfPath=aldhanitest.nsf", kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("import_design_element", Map.of(
                "type", "acl", "nsfPath", "aldhanitest.nsf", "dxl", acl)).error());
        expect("PUT /api/kyber-v1/acl?nsfPath=aldhanitest.nsf", kyber.calls.get(kyber.calls.size() - 1));

        int before = kyber.calls.size();
        expect(true, tools.call("replace_acl", Map.of("nsfPath", "readonly.nsf", "dxl", acl)).error());
        expect(true, tools.call("replace_acl", Map.of("nsfPath", "secret.nsf", "dxl", acl)).error());
        expect(true, tools.call("replace_acl", Map.of("nsfPath", "../escape.nsf", "dxl", acl)).error());
        expect(true, tools.call("delete_design", Map.of("type", "acl")).error());
        expect(before, kyber.calls.size());

        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        Map<String, Object> replace = null;
        for (Object raw : definitions) {
            Map<String, Object> tool = Json.object(raw);
            if ("replace_acl".equals(tool.get("name"))) {
                replace = tool;
            }
        }
        expect(true, replace != null);
        expect(Boolean.TRUE, Json.object(replace.get("annotations")).get("destructiveHint"));
    }

    private static void documentsRoundTripThroughDrapi() {
        DocumentKyber closed = new DocumentKyber();
        DesignTools reads = new DesignTools(sample(), closed);
        expect(true, reads.names().contains("list_scopes"));
        expect(true, reads.names().contains("get_document"));
        expect(false, reads.names().contains("create_document"));
        expect(false, reads.names().contains("enable_rest"));
        expect(true, reads.call("create_document", Map.of(
                "document", Map.of("Form", "Memo", "Subject", "Hello"))).error());
        expect(0, closed.calls.size());

        expect(false, reads.call("get_schema", Map.of()).error());
        expect("GET /api/setup-v1/schemas?nsfPath=aldhanitest.nsf", closed.calls.get(closed.calls.size() - 1));

        String unid = "0123456789ABCDEF0123456789ABCDEF";
        expect(false, reads.call("get_document", Map.of("unid", unid)).error());
        expect("GET /api/v1/document/" + unid + "?dataSource=aldhanitest",
                closed.calls.get(closed.calls.size() - 1));
        expect(false, reads.call("list_documents", Map.of("view", "All")).error());
        expect("GET /api/v1/lists/All?dataSource=aldhanitest", closed.calls.get(closed.calls.size() - 1));
        expect(false, reads.call("query_documents", Map.of("query", "Form = 'Memo'")).error());
        expect(true, closed.calls.get(closed.calls.size() - 1).startsWith("POST /api/v1/query?dataSource=aldhanitest"));
        expect(true, closed.body.contains("\"query\":\"Form = 'Memo'\""));
        expect(true, closed.body.contains("\"mode\":\"default\""));

        DocumentKyber empty = new DocumentKyber();
        empty.schemaReply = "[]";
        DesignTools missing = new DesignTools(sample(), empty);
        DesignTools.ToolResult noSchema = missing.call("get_document", Map.of("unid", unid));
        expect(true, noSchema.error());
        expect(true, noSchema.text().contains("enable_rest"));
        expect(1, empty.calls.size());

        DocumentKyber kyber = new DocumentKyber();
        DesignTools tools = new DesignTools(writable(), kyber);
        expect(true, tools.names().contains("create_document"));
        expect(false, tools.call("enable_rest", Map.of()).error());
        expect("POST /api/setup-v1/admin/scope?createSchema=true", kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"nsfPath\":\"aldhanitest.nsf\""));
        expect(true, kyber.body.contains("\"apiName\":\"aldhanitest\""));
        expect("application/json; charset=utf-8", kyber.contentType);

        expect(false, tools.call("create_document", Map.of(
                "document", Map.of("Form", "Memo", "Subject", "Hello"))).error());
        expect("POST /api/v1/document?dataSource=aldhanitest", kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"Form\":\"Memo\""));
        expect(false, kyber.calls.get(kyber.calls.size() - 1).contains("aldhanitest.nsf"));

        expect(false, tools.call("update_document", Map.of(
                "unid", unid, "document", Map.of("Subject", "Updated"))).error());
        expect(true, kyber.calls.get(kyber.calls.size() - 1).startsWith(
                "PATCH /api/v1/document/" + unid + "?dataSource=aldhanitest"));
        expect(true, kyber.body.contains("\"Subject\":\"Updated\""));

        expect(false, tools.call("get_document", Map.of("unid", unid)).error());
        expect("GET /api/v1/document/" + unid + "?dataSource=aldhanitest",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("delete_document", Map.of("unid", unid)).error());
        expect("DELETE /api/v1/document/" + unid + "?dataSource=aldhanitest",
                kyber.calls.get(kyber.calls.size() - 1));

        int before = kyber.calls.size();
        expect(true, tools.call("create_document", Map.of(
                "nsfPath", "secret.nsf",
                "document", Map.of("Form", "Memo"))).error());
        expect(true, tools.call("create_document", Map.of(
                "nsfPath", "../escape.nsf",
                "document", Map.of("Form", "Memo"))).error());
        expect(true, tools.call("get_document", Map.of(
                "nsfPath", "secret.nsf", "unid", unid)).error());
        expect(true, tools.call("create_document", Map.of(
                "document", Map.of("Subject", "NoForm"))).error());
        expect(true, tools.call("get_document", Map.of("unid", "AA")).error());
        expect(before, kyber.calls.size());

        DocumentKyber gatedKyber = new DocumentKyber();
        DesignTools gated = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf", "readonly.nsf"],
                  "allowWrite": true,
                  "writeNsf": ["aldhanitest.nsf"]
                }"""), gatedKyber);
        expect(true, gated.call("create_document", Map.of(
                "nsfPath", "readonly.nsf",
                "document", Map.of("Form", "Memo"))).error());
        expect(0, gatedKyber.calls.size());
        String scopes = gated.call("list_scopes", Map.of()).text();
        expect(true, scopes.contains("aldhanitest.nsf"));
        expect(true, scopes.contains("readonly.nsf"));
        expect(false, scopes.contains("secret.nsf"));

        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        Map<String, Object> delete = null;
        Map<String, Object> query = null;
        for (Object raw : definitions) {
            Map<String, Object> tool = Json.object(raw);
            if ("delete_document".equals(tool.get("name"))) {
                delete = tool;
            }
            if ("query_documents".equals(tool.get("name"))) {
                query = tool;
            }
        }
        expect(true, delete != null);
        expect(Boolean.TRUE, Json.object(delete.get("annotations")).get("destructiveHint"));
        expect(true, query != null);
        expect(Boolean.TRUE, Json.object(query.get("annotations")).get("readOnlyHint"));
    }

    private static void wrapsKyberHelpers() {
        RecordingKyber kyber = new RecordingKyber();
        kyber.reply = "{\"ok\":true}";
        DesignTools tools = new DesignTools(writable(), kyber);

        expect(false, tools.call("search_design", Map.of(
                "q", "Smoke", "types", List.of("form", "view"), "match", "both", "limit", 10)).error());
        expect("GET /api/kyber-v1/search?nsfPath=aldhanitest.nsf&q=Smoke&types=form%2Cview&match=both&limit=10",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("get_design", Map.of(
                "unid", "AABBCCDDEEFF00112233445566778899", "includeDxl", false)).error());
        expect("GET /api/kyber-v1/lookup?nsfPath=aldhanitest.nsf&unid=AABBCCDDEEFF00112233445566778899&includeDxl=false",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(true, tools.call("get_design", Map.of(
                "unid", "AABBCCDDEEFF00112233445566778899", "type", "form")).error());
        expect(true, tools.call("get_design", Map.of(
                "unid", "AA", "noteId", "1")).error());

        expect(false, tools.call("list_templates", Map.of("type", "form")).error());
        expect("GET /api/kyber-v1/templates?type=form", kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("preview_starter", Map.of(
                "type", "form", "name", "Main", "template", "SmokeForm")).error());
        expect("POST /api/kyber-v1/defaults/preview?type=form&name=Main&template=SmokeForm",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("get_content", Map.of("type", "images", "name", "logo.gif")).error());
        expect("GET /api/kyber-v1/content?nsfPath=aldhanitest.nsf&type=image&name=logo.gif",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("get_content", Map.of("type", "dbicon")).error());
        expect("GET /api/kyber-v1/content?nsfPath=aldhanitest.nsf&type=dbicon",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("copy_design", Map.of(
                "type", "form", "name", "Main", "toName", "MainCopy")).error());
        expect("POST /api/kyber-v1/copy?nsfPath=aldhanitest.nsf&type=form&name=Main&toName=MainCopy",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("rename_design", Map.of(
                "type", "form", "name", "Main", "newName", "Main2")).error());
        expect("POST /api/kyber-v1/rename?nsfPath=aldhanitest.nsf&type=form&name=Main&newName=Main2",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("patch_design", Map.of(
                "type", "form", "name", "Main", "comment", "probe", "alias", "main")).error());
        expect("PATCH /api/kyber-v1/patch?nsfPath=aldhanitest.nsf&type=form&name=Main",
                kyber.calls.get(kyber.calls.size() - 1));
        expect("application/json; charset=utf-8", kyber.contentType);
        expect(true, kyber.body.contains("\"comment\":\"probe\""));
        expect(true, kyber.body.contains("\"alias\":\"main\""));
        expect(true, tools.call("patch_design", Map.of("type", "form", "name", "Main")).error());
        expect(true, tools.call("copy_design", Map.of(
                "type", "acl", "name", "x", "toName", "y")).error());

        expect(false, tools.call("update_content", Map.of(
                "type", "dbicon", "contentBase64", "AAAA", "contentType", "image/png")).error());
        expect("PUT /api/kyber-v1/content?nsfPath=aldhanitest.nsf&type=dbicon",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"contentBase64\":\"AAAA\""));

        expect(false, tools.call("recompile_lotusscript", Map.of()).error());
        expect("POST /api/kyber-v1/compile?nsfPath=aldhanitest.nsf",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("set_db_title", Map.of("dbTitle", "Sandbox")).error());
        expect("PUT /api/kyber-v1/database?nsfPath=aldhanitest.nsf&dbTitle=Sandbox",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("set_kyber_enabled", Map.of("enabled", true)).error());
        expect("PUT /api/kyber-v1/database/category?nsfPath=aldhanitest.nsf&enabled=true",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("create_database_from_template", Map.of(
                "templateNsfPath", "mail/template.ntf", "dbTitle", "Copy")).error());
        expect("POST /api/kyber-v1/database/fromTemplate?nsfPath=aldhanitest.nsf&templateNsfPath=mail%2Ftemplate.ntf&dbTitle=Copy",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("inherit_design", Map.of("templateServer", "Hub/Org")).error());
        expect("POST /api/kyber-v1/database/inherit?nsfPath=aldhanitest.nsf&templateServer=Hub%2FOrg",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("list_design", Map.of("type", "designnote")).error());
        expect("GET /api/kyber-v1/designnotes?nsfPath=aldhanitest.nsf",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("create_design", Map.of(
                "type", "designnote", "name", "Extra", "dxl", "<note/>")).error());
        expect("POST /api/kyber-v1/designnotes?nsfPath=aldhanitest.nsf&name=Extra",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("get_design", Map.of("type", "form", "name", "Main (copy)")).error());
        expect("GET /api/kyber-v1/named/form?nsfPath=aldhanitest.nsf&name=Main%20%28copy%29",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("update_design", Map.of(
                "type", "form", "name", "Main (copy)", "dxl", "<form/>")).error());
        expect("PUT /api/kyber-v1/named/form?nsfPath=aldhanitest.nsf&name=Main%20%28copy%29",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("list_fields", Map.of("type", "forms", "name", "Main")).error());
        expect("GET /api/kyber-v1/fields?nsfPath=aldhanitest.nsf&type=form&name=Main",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(true, tools.call("list_fields", Map.of("type", "view", "name", "All")).error());
        expect(false, tools.call("list_columns", Map.of("type", "folder", "name", "Inbox")).error());
        expect("GET /api/kyber-v1/columns?nsfPath=aldhanitest.nsf&type=folder&name=Inbox",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("get_design_summary", Map.of("type", "form", "name", "Main")).error());
        expect("GET /api/kyber-v1/summary?nsfPath=aldhanitest.nsf&type=form&name=Main",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("get_design_summary", Map.of(
                "unid", "AABBCCDDEEFF00112233445566778899", "includeDxl", true)).error());
        expect("GET /api/kyber-v1/summary?nsfPath=aldhanitest.nsf&unid=AABBCCDDEEFF00112233445566778899&includeDxl=true",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("diff_design", Map.of(
                "type", "form", "name", "Main", "toName", "Main2")).error());
        expect("GET /api/kyber-v1/diff?nsfPath=aldhanitest.nsf&type=form&name=Main&toName=Main2",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("diff_design", Map.of(
                "type", "form", "name", "Main", "dxl", "<form name='Main'/>")).error());
        expect("POST /api/kyber-v1/diff?nsfPath=aldhanitest.nsf",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"dxl\""));

        expect(false, tools.call("list_agents_schedule", Map.of(
                "trigger", "schedule", "scheduledOnly", true)).error());
        expect("GET /api/kyber-v1/schedules?nsfPath=aldhanitest.nsf&trigger=schedule&scheduledOnly=true",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(false, tools.call("import_design_element", Map.of(
                "type", "form", "name", "Main", "dxl", "<form name='Main'/>")).error());
        expect("PUT /api/kyber-v1/upsert?nsfPath=aldhanitest.nsf&type=form&name=Main",
                kyber.calls.get(kyber.calls.size() - 1));
        expect("application/json; charset=utf-8", kyber.contentType);
        expect(true, kyber.body.contains("\"dxl\""));
        expect(true, tools.call("import_design_element", Map.of(
                "type", "acl", "dxl", "<acl/>")).error());

        expect(false, tools.call("update_design", Map.of(
                "type", "form", "name", "Main", "dxlParts", List.of("<form", " name='Main'/>"))).error());
        expect("PUT /api/kyber-v1/forms/Main?nsfPath=aldhanitest.nsf",
                kyber.calls.get(kyber.calls.size() - 1));
        expect("<form name='Main'/>", kyber.body);
        expect(true, tools.call("update_design", Map.of(
                "type", "form", "name", "Main", "dxl", "<form/>", "dxlParts", List.of("<form/>"))).error());

        DesignTools dualTools = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf", "app.nsf"]
                }"""), path -> {
            if (path.contains("nsfPath=app.nsf")) {
                return """
                        {"nsfPath":"app.nsf","elements":[
                          {"type":"form","name":"Main","unid":"CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC","dxl":"<form name='Main'/>"},
                          {"type":"view","name":"OnlyRight","unid":"DDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDD","dxl":"<view name='OnlyRight'/>"}
                        ]}""";
            }
            return """
                    {"nsfPath":"aldhanitest.nsf","elements":[
                      {"type":"form","name":"Main","unid":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA","dxl":"<form name='Main'/>"},
                      {"type":"form","name":"OnlyLeft","unid":"BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB","dxl":"<form name='OnlyLeft'/>"}
                    ]}""";
        });
        DesignTools.ToolResult compared = dualTools.call("compare_inventories", Map.of(
                "nsfPath", "aldhanitest.nsf", "toNsfPath", "app.nsf"));
        expect(false, compared.error());
        Map<String, Object> diff = Json.object(Json.parse(compared.text()));
        expect(1, ((List<?>) diff.get("onlyInLeft")).size());
        expect(1, ((List<?>) diff.get("onlyInRight")).size());
        expect(0, ((List<?>) diff.get("changed")).size());
        expect(1, ((Number) diff.get("sameCount")).intValue());
    }

    private static void comparesInventoriesByDesignNotUnid() {
        DesignTools tools = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf", "app.nsf"]
                }"""), path -> {
            if (path.contains("nsfPath=app.nsf")) {
                return """
                        {"nsfPath":"app.nsf","elements":[
                          {"type":"form","name":"Main","unid":"CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC",
                           "dxl":"<form name='Main' replicaid='RIGHT'><noteinfo unid='CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC'/><body>Hello</body></form>"},
                          {"type":"acl","unid":"DDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDD",
                           "dxl":"<acl><noteinfo unid='DDDDDDDDDDDDDDDDDDDDDDDDDDDDDDDD'/><aclentry name='-Default-' level='reader'/></acl>"},
                          {"type":"form","name":"Edited","unid":"EEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEE",
                           "dxl":"<form name='Edited'><body>Right</body></form>"}
                        ]}""";
            }
            return """
                    {"nsfPath":"aldhanitest.nsf","elements":[
                      {"type":"form","name":"Main","unid":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
                       "dxl":"<form name='Main' replicaid='LEFT'><noteinfo unid='AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA'/><body>Hello</body></form>"},
                      {"type":"acl","unid":"BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB",
                       "dxl":"<acl><noteinfo unid='BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB'/><aclentry name='-Default-' level='reader'/></acl>"},
                      {"type":"form","name":"Edited","unid":"FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF",
                       "dxl":"<form name='Edited'><body>Left</body></form>"}
                    ]}""";
        });
        DesignTools.ToolResult compared = tools.call("compare_inventories", Map.of(
                "nsfPath", "aldhanitest.nsf", "toNsfPath", "app.nsf"));
        expect(false, compared.error());
        Map<String, Object> diff = Json.object(Json.parse(compared.text()));
        expect(0, ((List<?>) diff.get("onlyInLeft")).size());
        expect(0, ((List<?>) diff.get("onlyInRight")).size());
        expect(1, ((List<?>) diff.get("changed")).size());
        expect("Edited", Json.object(((List<?>) diff.get("changed")).get(0)).get("name"));
        expect(2, ((Number) diff.get("sameCount")).intValue());
        expect(false, compared.text().contains("<form"));
        expect(false, compared.text().contains("<acl"));
    }

    private static void grantsWritesPerNsf() {
        RecordingKyber kyber = new RecordingKyber();
        kyber.reply = "{\"ok\":true}";
        DesignTools tools = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf", "app.nsf"],
                  "allowWrite": true,
                  "writeNsf": ["aldhanitest.nsf"]
                }"""), kyber);
        expect(false, tools.call("create_design", Map.of(
                "type", "form", "name", "Main", "nsfPath", "aldhanitest.nsf")).error());
        expect(true, tools.call("create_design", Map.of(
                "type", "form", "name", "Main", "nsfPath", "app.nsf")).error());
        expect(0L, kyber.calls.stream().filter(call -> call.contains("app.nsf")).count());
    }

    private static void namesAllowlistedPathsWhenNsfIsMissing() {
        DesignTools tools = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf", "app.nsf"]
                }"""), path -> {
            throw new AssertionError(path);
        });
        DesignTools.ToolResult result = tools.call("list_design", Map.of("type", "form"));
        expect(true, result.error());
        expect(true, result.text().contains("aldhanitest.nsf"));
        expect(true, result.text().contains("app.nsf"));
    }

    private static void remembersSessionNsf() {
        AldhaniConfig config = AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf", "app.nsf"]
                }""");
        List<String> seen = new ArrayList<>();
        McpProtocol protocol = new McpProtocol(new DesignTools(config, path -> {
            seen.add(path);
            return "{\"Forms\":[\"Main\"]}";
        }));
        McpProtocol.HttpReply missing = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"list_design","arguments":{"type":"form"}}}""", "sess-a");
        expect(Boolean.TRUE, Json.object(Json.object(Json.parse(missing.body())).get("result")).get("isError"));
        McpProtocol.HttpReply first = protocol.handle("""
                {"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"list_design","arguments":{"type":"form","nsfPath":"app.nsf"}}}""", "sess-a");
        expect(Boolean.FALSE, Json.object(Json.object(Json.parse(first.body())).get("result")).get("isError"));
        McpProtocol.HttpReply remembered = protocol.handle("""
                {"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"list_design","arguments":{"type":"form"}}}""", "sess-a");
        expect(Boolean.FALSE, Json.object(Json.object(Json.parse(remembered.body())).get("result")).get("isError"));
        expect(true, seen.get(0).contains("nsfPath=app.nsf"));
        expect(true, seen.get(1).contains("nsfPath=app.nsf"));
        McpProtocol.HttpReply otherSession = protocol.handle("""
                {"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"list_design","arguments":{"type":"form"}}}""", "sess-b");
        expect(Boolean.TRUE, Json.object(Json.object(Json.parse(otherSession.body())).get("result")).get("isError"));
        expect(2, seen.size());
    }

    private static void readsTypesAndInventoryResources() {
        McpProtocol protocol = new McpProtocol(new DesignTools(sample(), path -> {
            if (path.startsWith("/api/kyber-v1/export")) {
                return """
                        {"nsfPath":"aldhanitest.nsf","replicaId":"AABBCCDDEEFF0011","elements":[
                          {"type":"form","name":"Main","noteId":"1","unid":"AABBCCDDEEFF00112233445566778899","dxl":"<form/>"}
                        ]}""";
            }
            throw new AssertionError(path);
        }));
        McpProtocol.HttpReply types = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"resources/read","params":{"uri":"aldhani://types"}}""");
        Map<String, Object> typesBody = Json.object(Json.object(Json.parse(types.body())).get("result"));
        String typesText = Json.string(Json.object(((List<?>) typesBody.get("contents")).get(0)).get("text"));
        Map<String, Object> typed = Json.object(Json.parse(typesText));
        expect(true, ((List<?>) typed.get("collections")).contains("forms"));
        expect(true, ((List<?>) typed.get("singletons")).contains("acl"));
        McpProtocol.HttpReply inventory = protocol.handle("""
                {"jsonrpc":"2.0","id":2,"method":"resources/read","params":{"uri":"aldhani://aldhanitest.nsf/inventory"}}""");
        Map<String, Object> inventoryBody = Json.object(Json.object(Json.parse(inventory.body())).get("result"));
        String inventoryText = Json.string(Json.object(((List<?>) inventoryBody.get("contents")).get(0)).get("text"));
        expect("Main", Json.string(Json.object(((List<?>) Json.object(Json.parse(inventoryText)).get("elements")).get(0)).get("name")));
    }

    private static void speaksMcp() {
        McpProtocol protocol = new McpProtocol(new DesignTools(sample(), path -> {
            expect(true, path.contains("nsfPath=aldhanitest.nsf"));
            expect(true, path.startsWith("/api/kyber-v1/forms"));
            return "{\"Forms\":[\"Main\"]}";
        }));
        McpProtocol.HttpReply init = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18"}}""");
        expect(200, init.status());
        Map<String, Object> initialized = Json.object(Json.object(Json.parse(init.body())).get("result"));
        expect("2025-06-18", initialized.get("protocolVersion"));
        expect(true, Json.string(initialized.get("instructions")).contains("Kyber"));
        McpProtocol.HttpReply notice = protocol.handle("""
                {"jsonrpc":"2.0","method":"notifications/initialized"}""");
        expect(202, notice.status());
        expect(null, notice.body());
        McpProtocol.HttpReply call = protocol.handle("""
                {"jsonrpc":"2.0","id":"a","method":"tools/call","params":{"name":"list_design","arguments":{"type":"form"}}}""");
        Map<String, Object> message = Json.object(Json.parse(call.body()));
        expect("a", message.get("id"));
        Map<String, Object> result = Json.object(message.get("result"));
        expect(Boolean.FALSE, result.get("isError"));
        expect("Main", ((List<?>) Json.object(result.get("structuredContent")).get("Forms")).get(0));
        McpProtocol.HttpReply missing = protocol.handle("""
                {"jsonrpc":"2.0","id":3,"method":"nope"}""");
        Map<String, Object> error = Json.object(Json.object(Json.parse(missing.body())).get("error"));
        expect(-32601, ((Number) error.get("code")).intValue());
        McpProtocol.HttpReply resource = protocol.handle("""
                {"jsonrpc":"2.0","id":4,"method":"resources/read","params":{"uri":"aldhani://aldhanitest.nsf/form/Main"}}""");
        String resourceText = Json.string(Json.object(((List<?>) Json.object(Json.object(Json.parse(resource.body())).get("result")).get("contents")).get(0)).get("text"));
        expect(true, resourceText.contains("Main"));
        McpProtocol.HttpReply completion = protocol.handle("""
                {"jsonrpc":"2.0","id":5,"method":"completion/complete","params":{"argument":{"name":"type","value":"fo"}}}""");
        List<?> values = (List<?>) Json.object(Json.object(Json.object(Json.parse(completion.body())).get("result")).get("completion")).get("values");
        expect(true, values.contains("forms"));
        expect(true, values.contains("folders"));
    }

    private static void speaksTheCurrentProtocol() {
        expect(true, McpProtocol.supports("2025-11-25"));
        expect(true, HttpGuard.protocolHeaderOk(null));
        expect(false, HttpGuard.protocolHeaderOk("1999-01-01"));
        expect(true, HttpGuard.originAllowed(null, "domino.example"));
        expect(true, HttpGuard.originAllowed("https://domino.example", "domino.example"));
        expect(true, HttpGuard.originAllowed("http://localhost", "domino.example"));
        expect(true, HttpGuard.originAllowed("http://127.0.0.1", "domino.example"));
        expect(true, HttpGuard.originAllowed("http://[::1]", "domino.example"));
        expect(false, HttpGuard.originAllowed("https://evil.example", "domino.example"));
        expect(true, HttpGuard.jsonContentType("application/json"));
        expect(true, HttpGuard.jsonContentType("application/json; charset=utf-8"));
        expect(false, HttpGuard.jsonContentType(null));
        expect(false, HttpGuard.jsonContentType("text/plain"));

        McpProtocol protocol = new McpProtocol(new DesignTools(sample(), path -> "{\"databases\":[]}"));
        McpProtocol.HttpReply latest = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-11-25"}}""");
        Map<String, Object> initialized = Json.object(Json.object(Json.parse(latest.body())).get("result"));
        expect("2025-11-25", initialized.get("protocolVersion"));
        expect(true, latest.openSession());
        Map<String, Object> capabilities = Json.object(initialized.get("capabilities"));
        expect(true, capabilities.containsKey("prompts"));
        expect(true, capabilities.containsKey("logging"));
        McpProtocol.HttpReply fallback = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2099-01-01"}}""");
        expect("2025-11-25", Json.object(Json.object(Json.parse(fallback.body())).get("result")).get("protocolVersion"));

        McpProtocol.HttpReply tools = protocol.handle("""
                {"jsonrpc":"2.0","id":2,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(tools.body())).get("result")).get("tools");
        expect(true, Json.object(definitions.get(0)).containsKey("outputSchema"));
        expect(true, Json.object(definitions.get(3)).containsKey("outputSchema"));
        expect("export_design", Json.object(definitions.get(3)).get("name"));
        expect(true, Json.object(definitions.get(4)).containsKey("outputSchema"));
        expect("inventory_design", Json.object(definitions.get(4)).get("name"));
        boolean sawDebug = false;
        boolean sawRepoStatus = false;
        for (Object item : definitions) {
            Map<String, Object> tool = Json.object(item);
            String name = Json.string(tool.get("name"));
            expect(true, tool.containsKey("outputSchema"));
            if ("debug_kyber".equals(name)) {
                sawDebug = true;
            }
            if ("repo_status".equals(name)) {
                sawRepoStatus = true;
            }
        }
        expect(true, sawDebug);
        expect(true, sawRepoStatus);

        McpProtocol.HttpReply prompts = protocol.handle("""
                {"jsonrpc":"2.0","id":3,"method":"prompts/list"}""");
        List<?> promptList = (List<?>) Json.object(Json.object(Json.parse(prompts.body())).get("result")).get("prompts");
        expect("review_design", Json.object(promptList.get(0)).get("name"));
        McpProtocol.HttpReply prompt = protocol.handle("""
                {"jsonrpc":"2.0","id":4,"method":"prompts/get","params":{"name":"explain_design","arguments":{"type":"form","name":"Main"}}}""");
        String text = Json.string(Json.object(Json.object(((List<?>) Json.object(Json.object(Json.parse(prompt.body())).get("result")).get("messages")).get(0)).get("content")).get("text"));
        expect(true, text.contains("Main"));
        McpProtocol.HttpReply badLevel = protocol.handle("""
                {"jsonrpc":"2.0","id":5,"method":"logging/setLevel","params":{"level":"verbose"}}""");
        expect(-32602, ((Number) Json.object(Json.object(Json.parse(badLevel.body())).get("error")).get("code")).intValue());
        protocol.handle("""
                {"jsonrpc":"2.0","id":6,"method":"logging/setLevel","params":{"level":"error"}}""");
        McpProtocol.HttpReply quiet = protocol.handle("""
                {"jsonrpc":"2.0","id":7,"method":"tools/call","params":{"name":"list_databases","arguments":{},"_meta":{"progressToken":"p"}}}""");
        expect(2, quiet.notifications().size());
        expect("notifications/progress", quiet.notifications().get(0).get("method"));
        protocol.handle("""
                {"jsonrpc":"2.0","id":8,"method":"logging/setLevel","params":{"level":"debug"}}""");
        McpProtocol.HttpReply loud = protocol.handle("""
                {"jsonrpc":"2.0","id":9,"method":"tools/call","params":{"name":"list_databases","arguments":{}}}""");
        expect(true, loud.notifications().size() >= 2);
        expect("notifications/message", loud.notifications().get(0).get("method"));
        McpProtocol.HttpReply names = protocol.handle("""
                {"jsonrpc":"2.0","id":10,"method":"completion/complete","params":{"argument":{"name":"nsfPath","value":"ald"}}}""");
        List<?> nsf = (List<?>) Json.object(Json.object(Json.object(Json.parse(names.body())).get("result")).get("completion")).get("values");
        expect(true, nsf.contains("aldhanitest.nsf"));
        McpProtocol.HttpReply cursor = protocol.handle("""
                {"jsonrpc":"2.0","id":11,"method":"prompts/list","params":{"cursor":"more"}}""");
        expect(-32602, ((Number) Json.object(Json.object(Json.parse(cursor.body())).get("error")).get("code")).intValue());
    }

    private static void readsANestedDatabaseResource() {
        AldhaniConfig nested = AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["mail/user.nsf", "mail"]
                }""");
        List<String> calls = new ArrayList<>();
        McpProtocol protocol = new McpProtocol(new DesignTools(nested, path -> {
            calls.add(path);
            if (path.startsWith("/api/kyber-v1/databases")) {
                return "{\"databases\":["
                        + "{\"nsfPath\":\"mail/user.nsf\",\"title\":\"Mail\"},"
                        + "{\"nsfPath\":\"mail\",\"title\":\"Dir\"}]}";
            }
            if (path.startsWith("/api/kyber-v1/acl")) {
                return "{\"type\":\"acl\"}";
            }
            return "{\"elements\":[{\"name\":\"Main\"}]}";
        }));
        McpProtocol.HttpReply element = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"resources/read","params":{"uri":"aldhani://mail/user.nsf/form/Main"}}""");
        expect(true, calls.get(0).startsWith("/api/kyber-v1/forms/Main"));
        expect(true, calls.get(0).contains("nsfPath=mail%2Fuser.nsf"));
        expect(true, resourceText(element).contains("Main"));

        calls.clear();
        McpProtocol.HttpReply database = protocol.handle("""
                {"jsonrpc":"2.0","id":2,"method":"resources/read","params":{"uri":"aldhani://mail/user.nsf"}}""");
        expect(true, calls.get(0).startsWith("/api/kyber-v1/databases"));
        Map<String, Object> scoped = Json.object(Json.parse(resourceText(database)));
        expect(List.of("mail/user.nsf"), scoped.get("allowedNsf"));
        expect(1, ((List<?>) scoped.get("databases")).size());
        expect(List.of(), scoped.get("missing"));

        calls.clear();
        protocol.handle("""
                {"jsonrpc":"2.0","id":3,"method":"resources/read","params":{"uri":"aldhani://mail/user.nsf/acl"}}""");
        expect(true, calls.get(0).startsWith("/api/kyber-v1/acl?"));
    }

    private static void keepsTheLastGoodConfig() throws Exception {
        ConfigReload reload = new ConfigReload();
        ActiveConfig active = new ActiveConfig();
        AldhaniConfig good = sample();
        int[] loads = {0};
        ConfigReload.Outcome first = reload.apply(10L, () -> {
            loads[0]++;
            McpProtocol loaded = new McpProtocol(new DesignTools(good, path -> "{}"));
            active.remember(good);
            return loaded;
        });
        expect(true, first.loaded());
        reload.apply(10L, () -> {
            loads[0]++;
            return new McpProtocol(new DesignTools(sample(), path -> "{}"));
        });
        expect(1, loads[0]);
        ConfigReload.Outcome broken = reload.apply(11L, () -> {
            throw new IllegalArgumentException("allowedNsf must list at least one NSF");
        });
        expect(true, broken.reportFailure());
        expect(first.protocol(), broken.protocol());
        expect("token", broken.protocol().config().bearerToken);
        expect("token", active.open(() -> {
            throw new IllegalArgumentException("allowedNsf must list at least one NSF");
        }).bearerToken);
        ConfigReload.Outcome again = reload.apply(11L, () -> {
            throw new IllegalArgumentException("still broken");
        });
        expect(false, again.reportFailure());
        expect(first.protocol(), again.protocol());
        ConfigReload.Outcome fixed = reload.apply(12L, () -> new McpProtocol(new DesignTools(sample(), path -> "{}")));
        expect(true, fixed.loaded());
        expect(true, fixed.protocol() != first.protocol());
        ActiveConfig empty = new ActiveConfig();
        try {
            empty.open(() -> {
                throw new IllegalArgumentException("broken");
            });
            throw new AssertionError("missing config was kept");
        } catch (IllegalArgumentException expected) {
            expect("broken", expected.getMessage());
        }
    }

    private static void rejectsAnOversizedPart() {
        try {
            DesignTools.page("hello", Map.of("part", 3_000_000_000L));
            throw new AssertionError("huge part was accepted");
        } catch (IllegalArgumentException expected) {
            expect("part is out of range", expected.getMessage());
        }
    }

    private static String resourceText(McpProtocol.HttpReply reply) {
        return Json.string(Json.object(((List<?>) Json.object(Json.object(Json.parse(reply.body())).get("result")).get("contents")).get(0)).get("text"));
    }

    private static void cancelsARunningCall() throws Exception {
        McpProtocol protocol = new McpProtocol(new DesignTools(sample(), path -> {
            try {
                Thread.sleep(30_000);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted");
            }
            return "{}";
        }));
        java.util.concurrent.atomic.AtomicReference<McpProtocol.HttpReply> reply = new java.util.concurrent.atomic.AtomicReference<>();
        Thread worker = new Thread(() -> reply.set(protocol.handle("""
                {"jsonrpc":"2.0","id":9,"method":"tools/call","params":{"name":"list_databases","arguments":{}}}""")));
        worker.start();
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (!protocol.running(9) && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        expect(true, protocol.running(9));
        protocol.handle("""
                {"jsonrpc":"2.0","method":"notifications/cancelled","params":{"requestId":9}}""");
        worker.join(5_000);
        expect(false, worker.isAlive());
        expect(true, reply.get().suppressed());
        expect(null, reply.get().body());
    }

    private static void issuesAnOauthBearer() throws Exception {
        java.security.KeyPairGenerator generator = java.security.KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        java.security.KeyPair keys = generator.generateKeyPair();
        String verifier = "a".repeat(50);
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        String challenge = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        OauthStore store = OauthStore.memory(keys);
        expect(false, OauthStore.httpsOrLoopback("http://evil.example/cb"));
        String ticket = store.parkAuthorize("aldhani", "http://127.0.0.1/cb", challenge, "S256", "s");
        OauthStore.PendingAuthorize pending = store.takePending(ticket);
        expect("http://127.0.0.1/cb", pending.redirect());
        String location = store.authorizationRedirect(
                pending.clientId(), pending.redirect(), pending.challenge(), pending.method(),
                pending.state(), "CN=Reader/O=Org", "token", "token");
        String code = location.substring(location.indexOf("code=") + 5, location.indexOf("&state"));
        expect(true, location.startsWith("http://127.0.0.1/cb?"));
        OauthStore.Access access = store.exchangeCode("aldhani", "http://127.0.0.1/cb", code, verifier,
                "https://domino.example/oauth", "https://domino.example");
        expect(true, store.accessValid(access.accessToken(), "https://domino.example/oauth", "https://domino.example"));
        expect(false, store.accessValid(access.accessToken(), "https://other.example/oauth", "https://domino.example"));
        expect(false, store.accessValid(access.accessToken(), "https://domino.example/oauth", "https://other.example"));
        long now = java.time.Instant.now().getEpochSecond();
        Map<String, Object> claims = Jwt.verify(keys.getPublic(), access.accessToken(), now);
        expect(true, Json.string(claims.get("scope")).contains("aldhani"));
        expect(true, Json.string(claims.get("scope")).contains("Domino.user.all"));
        expect("https://domino.example/oauth", claims.get("iss"));
        Map<String, Object> future = new LinkedHashMap<>();
        future.put("scope", "aldhani");
        future.put("iss", "https://domino.example/oauth");
        future.put("aud", List.of("https://domino.example", "https://domino.example/mcp"));
        future.put("exp", now + 600);
        future.put("nbf", now + 3600);
        expect(false, store.accessValid(Jwt.sign(keys.getPrivate(), "test", future),
                "https://domino.example/oauth", "https://domino.example"));
        Map<String, Object> expired = new LinkedHashMap<>();
        expired.put("scope", "aldhani");
        expired.put("iss", "https://domino.example/oauth");
        expired.put("aud", List.of("https://domino.example", "https://domino.example/mcp"));
        expired.put("exp", now - 10);
        expired.put("nbf", now - 40);
        expect(false, store.accessValid(Jwt.sign(keys.getPrivate(), "test", expired),
                "https://domino.example/oauth", "https://domino.example"));
        try {
            store.parkAuthorize("aldhani", "http://127.0.0.1/cb", challenge, "plain", "s");
            throw new AssertionError("PKCE plain was accepted");
        } catch (IllegalArgumentException expected) {
            expect("code_challenge must be S256", expected.getMessage());
        }
        try {
            store.exchangeCode("aldhani", "http://127.0.0.1/cb", code, verifier, "https://domino.example/oauth", "https://domino.example");
            throw new AssertionError("authorization code was reused");
        } catch (IllegalArgumentException expected) {
            expect("invalid_grant", expected.getMessage());
        }
        Map<String, Object> resource = OauthStore.resource("https://domino.example");
        expect("https://domino.example/mcp", resource.get("resource"));
        expect(List.of("https://domino.example/oauth"), resource.get("authorization_servers"));
        expect(List.of("Aldhani"), resource.get("aldhani_authorization_schemes"));
        expect(AccessCookie.NAME, resource.get("aldhani_access_cookie"));
        Map<String, Object> hints = new LinkedHashMap<>();
        hints.put("access_token", access.accessToken());
        OauthStore.attachClientHints(hints);
        expect("Aldhani", hints.get("aldhani_authorization"));
        expect("X-Aldhani-Token", hints.get("aldhani_header"));
        try {
            store.exchangeCode("aldhani", "http://127.0.0.1/cb", null, verifier,
                    "https://domino.example/oauth", "https://domino.example");
            throw new AssertionError("missing code was accepted");
        } catch (IllegalArgumentException expected) {
            expect("invalid_request", expected.getMessage());
        }
        try {
            store.refresh(null, "https://domino.example/oauth", "https://domino.example");
            throw new AssertionError("missing refresh token was accepted");
        } catch (IllegalArgumentException expected) {
            expect("invalid_request", expected.getMessage());
        }
        try {
            store.authorizationRedirect(null, "http://127.0.0.1/cb", challenge, "S256", "s",
                    "CN=Reader/O=Org", "token", "token");
            throw new AssertionError("missing client_id was accepted");
        } catch (IllegalArgumentException expected) {
            expect("invalid_request", expected.getMessage());
        }
        expect("invalid_grant", OauthStore.errorBody("invalid_grant").get("error"));
        expect("unsupported_grant_type", OauthStore.errorBody("unsupported_grant_type").get("error"));
        expect("invalid_request", OauthStore.errorBody("redirect_uri is not allowed").get("error"));

        OauthStore.Access renewed = store.refresh(access.refreshToken(), "https://domino.example/oauth", "https://domino.example");
        expect(true, store.accessValid(renewed.accessToken(), "https://domino.example/oauth", "https://domino.example"));
        try {
            store.refresh(access.refreshToken(), "https://domino.example/oauth", "https://domino.example");
            throw new AssertionError("refresh token was reused");
        } catch (IllegalArgumentException expected) {
            expect("invalid_grant", expected.getMessage());
        }
        String token = access.accessToken();
        int signature = token.lastIndexOf('.') + 1;
        char current = token.charAt(signature);
        char flipped = current == 'A' ? 'B' : 'A';
        String damaged = token.substring(0, signature) + flipped + token.substring(signature + 1);
        expect(false, damaged.equals(token));
        expect(false, store.accessValid(damaged, "https://domino.example/oauth", "https://domino.example"));

        String registered = store.register(List.of("https://client.example/callback"));
        expect(true, registered.length() > 10);
        try {
            store.register(List.of("http://evil.example/cb"));
            throw new AssertionError("plain http redirect was registered");
        } catch (IllegalArgumentException expected) {
            expect("redirect_uri is not allowed", expected.getMessage());
        }
        try {
            store.authorizationRedirect("aldhani", "https://evil.example/cb", challenge, "S256", "s", "CN=Reader/O=Org", "token", "token");
            throw new AssertionError("built-in client accepted an https redirect");
        } catch (IllegalArgumentException expected) {
            expect("redirect_uri is not allowed", expected.getMessage());
        }
        String cursor = store.authorizationRedirect(
                "aldhani", "cursor://anysphere.cursor-mcp/oauth/callback", challenge, "S256", "s",
                "CN=Reader/O=Org", "token", "token");
        expect(true, cursor.startsWith("cursor://"));
    }

    private static void placesDesignInPackageExplorer() {
        DesignTools tools = new DesignTools(sample(), path -> {
            throw new AssertionError(path);
        });
        DesignTools.ToolResult catalog = tools.call("repo_path", Map.of());
        expect(false, catalog.error());
        Map<String, Object> folders = Json.object(Json.object(Json.parse(catalog.text())).get("folders"));
        expect("Forms", folders.get("form"));
        expect("SharedElements/Outlines", folders.get("outline"));
        expect("SharedElements/Navigators", folders.get("navigator"));
        expect("Framesets", folders.get("frameset"));

        DesignTools.ToolResult note = tools.call("repo_path", Map.of(
                "type", "forms",
                "name", "Note",
                "noteId", "13a",
                "nsfPath", "vibecoding.nsf",
                "replicaId", "C1258E9D005DFB72"));
        expect(false, note.error());
        Map<String, Object> placed = Json.object(Json.parse(note.text()));
        expect("form", placed.get("type"));
        expect("Forms", placed.get("dir"));
        expect("Note-13a.dxl", placed.get("file"));
        expect("domino/vibecoding.nsf-C1258E9D005DFB72/Forms/Note-13a.dxl", placed.get("path"));

        DesignTools.ToolResult javaSource = tools.call("repo_path", Map.of(
                "type", "javasource",
                "name", "com/example/Foo.java",
                "noteId", "1a"));
        expect("Code/Java/com/example/Foo.java-1a.dxl", Json.object(Json.parse(javaSource.text())).get("path"));

        DesignTools.ToolResult web = tools.call("repo_path", Map.of(
                "type", "xpagesresources",
                "name", "WEB-INF/faces-config.xml"));
        expect("WebContent/WEB-INF/faces-config.xml.dxl", Json.object(Json.parse(web.text())).get("path"));

        DesignTools.ToolResult script = tools.call("repo_path", Map.of("type", "databasescript", "noteId", "ab"));
        expect("Code/dbscript.lsdb-ab.dxl", Json.object(Json.parse(script.text())).get("path"));

        expect(true, tools.call("repo_path", Map.of("type", "widget")).error());
        expect(true, tools.call("repo_path", Map.of("type", "form", "nsfPath", "apps/demo.nsf")).error());
        expect(true, tools.call("repo_path", Map.of("type", "form", "nsfPath", "../other.nsf", "replicaId", "C1258E9D005DFB72")).error());
    }

    private static void inventoriesDesignWithoutDxl() {
        DesignTools tools = new DesignTools(sample(), path -> {
            if (path.contains("/export")) {
                return """
                        {"nsfPath":"aldhanitest.nsf","elements":[
                          {"type":"image","name":"$DBIcon","noteId":"136","unid":"AAA","dxl":"<note/>"},
                          {"type":"form","name":"Note","noteId":"13a","unid":"FORMUNIDFORMUNIDFORMUNIDFORMUNID","dxl":"<form/>"}
                        ],"skipped":[{"type":"frameset","name":"Broken","message":"cannot read"}]}""";
            }
            throw new IllegalArgumentException("cannot read");
        });
        DesignTools.ToolResult result = tools.call("inventory_design", Map.of());
        expect(false, result.error());
        Map<String, Object> json = Json.object(Json.parse(result.text()));
        expect("aldhanitest.nsf", json.get("nsfPath"));
        expect(2, ((Number) json.get("elementCount")).intValue());
        List<?> elements = (List<?>) json.get("elements");
        expect(2, elements.size());
        Map<String, Object> icon = Json.object(elements.get(0));
        expect("image", icon.get("type"));
        expect("$DBIcon", icon.get("name"));
        expect("136", icon.get("noteId"));
        expect("AAA", icon.get("unid"));
        expect(false, icon.containsKey("dxl"));
        expect(false, result.text().contains("<form"));
        expect(1, ((Number) json.get("skipped")).intValue());
        List<?> skipped = (List<?>) json.get("skippedElements");
        expect(1, skipped.size());
        expect("frameset", Json.object(skipped.get(0)).get("type"));
        expect("cannot read", Json.object(skipped.get(0)).get("message"));
        DesignTools.ToolResult debug = tools.call("debug_kyber", Map.of());
        expect(false, debug.error());
        expect("https://domino.example", Json.object(Json.parse(debug.text())).get("kyberBaseUrl"));
    }

    private static void fillsInventoryUnidFromListDesign() {
        List<String> calls = new ArrayList<>();
        DesignTools tools = new DesignTools(sample(), path -> {
            calls.add(path);
            if (path.startsWith("/api/kyber-v1/export")) {
                return """
                        {"nsfPath":"aldhanitest.nsf","elements":[
                          {"type":"javasource","name":"ProbeJavaClass.java","noteId":"1a2","dxl":"<javaproject/>"},
                          {"type":"xpagesresource","name":".settings/org.eclipse.core.resources.prefs","noteId":"1b3","dxl":"<fileresource/>"},
                          {"type":"xspproperties","noteId":"1c4","dxl":"<note/>"},
                          {"type":"form","name":"Main","noteId":"13a","unid":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA","dxl":"<form/>"}
                        ]}""";
            }
            if (path.startsWith("/api/kyber-v1/javasources?")) {
                return """
                        {"JavaSources":["ProbeJavaClass.java"],"elements":[
                          {"name":"ProbeJavaClass.java","noteId":"1a2","unid":"112356C08818F770C1258EDE00468A7F"}
                        ]}""";
            }
            if (path.startsWith("/api/kyber-v1/xpagesresources?")) {
                return """
                        {"XPagesResources":[".settings/org.eclipse.core.resources.prefs"],"elements":[
                          {"name":".settings/org.eclipse.core.resources.prefs","noteId":"1b3","unid":"B3EE1382B9FDA473C1258EDE004A1978"}
                        ]}""";
            }
            if (path.startsWith("/api/kyber-v1/xspproperties?")) {
                return """
                        {"type":"xspproperties","noteId":"1c4","unid":"C0FFEEC0FFEEC0FFEEC0FFEEC0FFEE00","dxl":"<note/>"}""";
            }
            throw new AssertionError(path);
        });
        DesignTools.ToolResult result = tools.call("inventory_design", Map.of());
        expect(false, result.error());
        Map<String, Object> json = Json.object(Json.parse(result.text()));
        List<?> elements = (List<?>) json.get("elements");
        expect(4, elements.size());
        expect("112356C08818F770C1258EDE00468A7F", Json.object(elements.get(0)).get("unid"));
        expect("B3EE1382B9FDA473C1258EDE004A1978", Json.object(elements.get(1)).get("unid"));
        expect("C0FFEEC0FFEEC0FFEEC0FFEEC0FFEE00", Json.object(elements.get(2)).get("unid"));
        expect("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA", Json.object(elements.get(3)).get("unid"));
        expect(false, result.text().contains("<javaproject"));
        expect(true, calls.stream().anyMatch(path -> path.startsWith("/api/kyber-v1/javasources?")));
        expect(true, calls.stream().anyMatch(path -> path.startsWith("/api/kyber-v1/xpagesresources?")));
        expect(true, calls.stream().anyMatch(path -> path.startsWith("/api/kyber-v1/xspproperties?")));
        expect(false, calls.stream().anyMatch(path -> path.startsWith("/api/kyber-v1/forms?")));
    }

    private static void fillsInventoryFromTypedReadsWhenExportSkips() {
        List<String> calls = new ArrayList<>();
        DesignTools tools = new DesignTools(sample(), path -> {
            calls.add(path);
            if (path.startsWith("/api/kyber-v1/export")) {
                return """
                        {"nsfPath":"aldhanitest.nsf","elements":[
                          {"type":"form","name":"Main","noteId":"13a","unid":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA","dxl":"<form/>"}
                        ],"skipped":[
                          {"type":"stylesheet","name":"ProbeCss.css","message":"DXL exporter omitted payload (named shell only); source NSF unchanged"},
                          {"type":"sharedcolumn","name":"ProbeSharedColumn","message":"DXL exporter omitted payload (named shell only); source NSF unchanged"},
                          {"type":"frameset","name":"Broken","message":"cannot read"}
                        ]}""";
            }
            if (path.startsWith("/api/kyber-v1/stylesheets?")) {
                return """
                        {"StyleSheets":["ProbeCss.css"],"elements":[
                          {"name":"ProbeCss.css","noteId":"2a1","unid":"11111111111111111111111111111111"}
                        ]}""";
            }
            if (path.startsWith("/api/kyber-v1/sharedcolumns?")) {
                return """
                        {"SharedColumns":["ProbeSharedColumn"],"elements":[
                          {"name":"ProbeSharedColumn","noteId":"2b2","unid":"22222222222222222222222222222222"}
                        ]}""";
            }
            throw new IllegalArgumentException("cannot read");
        });
        DesignTools.ToolResult result = tools.call("inventory_design", Map.of());
        expect(false, result.error());
        Map<String, Object> json = Json.object(Json.parse(result.text()));
        List<?> elements = (List<?>) json.get("elements");
        expect(3, elements.size());
        expect(3, ((Number) json.get("elementCount")).intValue());
        boolean sawStylesheet = false;
        boolean sawSharedColumn = false;
        for (Object item : elements) {
            Map<String, Object> row = Json.object(item);
            if ("stylesheet".equals(row.get("type")) && "ProbeCss.css".equals(row.get("name"))) {
                sawStylesheet = true;
                expect("11111111111111111111111111111111", row.get("unid"));
            }
            if ("sharedcolumn".equals(row.get("type")) && "ProbeSharedColumn".equals(row.get("name"))) {
                sawSharedColumn = true;
                expect("22222222222222222222222222222222", row.get("unid"));
            }
            expect(false, row.containsKey("dxl"));
        }
        expect(true, sawStylesheet);
        expect(true, sawSharedColumn);
        expect(1, ((Number) json.get("skipped")).intValue());
        List<?> skipped = (List<?>) json.get("skippedElements");
        expect(1, skipped.size());
        expect("Broken", Json.object(skipped.get(0)).get("name"));
        expect(true, calls.stream().anyMatch(path -> path.startsWith("/api/kyber-v1/stylesheets?")));
        expect(true, calls.stream().anyMatch(path -> path.startsWith("/api/kyber-v1/sharedcolumns?")));
        expect(false, result.text().contains("<form"));
    }

    private static void readsLaunchSettingsFromExport() {
        String launchDxl = "<database><launchsettings>"
                + "<noteslaunch whenopened='openframeset' frameset='$MainFrameset'/>"
                + "</launchsettings></database>";
        List<String> calls = new ArrayList<>();
        DesignTools tools = new DesignTools(sample(), path -> {
            calls.add(path);
            if (path.startsWith("/api/kyber-v1/export")) {
                return "{\"nsfPath\":\"aldhanitest.nsf\",\"elements\":["
                        + "{\"type\":\"launchsettings\",\"dxl\":\"" + launchDxl + "\"},"
                        + "{\"type\":\"form\",\"name\":\"Main\",\"unid\":\"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA\",\"dxl\":\"<form/>\"}"
                        + "]}";
            }
            throw new AssertionError(path);
        });
        DesignTools.ToolResult got = tools.call("get_design", Map.of("type", "launchsettings"));
        expect(false, got.error());
        Map<String, Object> note = Json.object(Json.parse(got.text()));
        expect("launchsettings", note.get("type"));
        expect(launchDxl, note.get("dxl"));
        expect(true, tools.call("get_design", Map.of("type", "launchsettings", "name", "Launch")).error());
        DesignTools.ToolResult listed = tools.call("list_design", Map.of("type", "launchsettings"));
        expect(true, listed.error());
        expect(true, listed.text().contains("use get_design"));
        DesignTools.ToolResult summary = tools.call("get_design_summary", Map.of("type", "launchsettings"));
        expect(false, summary.error());
        Map<String, Object> compact = Json.object(Json.parse(summary.text()));
        expect("launchsettings", compact.get("type"));
        expect(false, compact.containsKey("dxl"));
        DesignTools.ToolResult withDxl = tools.call("get_design_summary", Map.of(
                "type", "launchsettings", "includeDxl", true));
        expect(false, withDxl.error());
        expect(launchDxl, Json.object(Json.parse(withDxl.text())).get("dxl"));
        expect(true, calls.stream().allMatch(path -> path.startsWith("/api/kyber-v1/export")));
        DesignTools.ToolResult path = tools.call("repo_path", Map.of("type", "launchsettings"));
        expect(false, path.error());
        expect("AppProperties", Json.object(Json.parse(path.text())).get("dir"));
    }

    private static void createsAnAllowlistedDatabase() {
        RecordingKyber kyber = new RecordingKyber();
        kyber.reply = "{\"success\":true,\"created\":true,\"nsfPath\":\"aldhanitest.nsf\",\"dbTitle\":\"Smoke\"}";
        DesignTools tools = new DesignTools(writable(), kyber);
        DesignTools.ToolResult created = tools.call("create_database", Map.of("dbTitle", "Smoke"));
        expect(false, created.error());
        expect("POST /api/kyber-v1/database?nsfPath=aldhanitest.nsf&dbTitle=Smoke",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(null, kyber.body);
        expect(true, new DesignTools(sample(), kyber).call("create_database", Map.of()).error());
    }

    private static void createsANewNsfAndKeepsDesigning() {
        RecordingKyber kyber = new RecordingKyber();
        kyber.reply = "{\"success\":true,\"created\":true,\"nsfPath\":\"aldhani-issue-probe.nsf\"}";
        DesignTools tools = new DesignTools(writable(), kyber);
        DesignTools.ToolResult created = tools.call("create_database", Map.of(
                "nsfPath", "aldhani-issue-probe.nsf", "dbTitle", "Aldhani Issue Probe"));
        expect(false, created.error());
        expect("POST /api/kyber-v1/database?nsfPath=aldhani-issue-probe.nsf&dbTitle=Aldhani%20Issue%20Probe",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(true, tools.allowedNsf().stream().anyMatch(path -> path.equalsIgnoreCase("aldhani-issue-probe.nsf")));
        kyber.reply = "{\"Forms\":[\"Main\"]}";
        DesignTools.ToolResult listed = tools.call("list_design", Map.of(
                "type", "form", "nsfPath", "aldhani-issue-probe.nsf"));
        expect(false, listed.error());
        expect("GET /api/kyber-v1/forms?nsfPath=aldhani-issue-probe.nsf",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(true, tools.call("create_database", Map.of("nsfPath", "../escape.nsf")).error());
        expect(true, tools.call("list_design", Map.of(
                "type", "form", "nsfPath", "never-created.nsf")).error());

        RecordingKyber existing = new RecordingKyber();
        existing.reply = "{\"success\":true,\"created\":false,\"nsfPath\":\"secret.nsf\"}";
        DesignTools gated = new DesignTools(writable(), existing);
        expect(true, gated.call("create_database", Map.of("nsfPath", "secret.nsf")).error());
        expect(false, gated.allowedNsf().stream().anyMatch(path -> path.equalsIgnoreCase("secret.nsf")));
        expect(true, gated.call("list_design", Map.of("type", "form", "nsfPath", "secret.nsf")).error());

        RecordingKyber templated = new RecordingKyber();
        templated.reply = "{\"success\":true,\"created\":true,\"nsfPath\":\"from-template.nsf\"}";
        DesignTools fromTemplate = new DesignTools(writable(), templated);
        expect(false, fromTemplate.call("create_database_from_template", Map.of(
                "nsfPath", "from-template.nsf", "templateNsfPath", "mail/template.ntf")).error());
        expect(true, fromTemplate.allowedNsf().stream().anyMatch(path -> path.equalsIgnoreCase("from-template.nsf")));
    }

    private static void deletesAnAllowlistedDatabaseWhenAsked() {
        RecordingKyber off = new RecordingKyber();
        DesignTools writesOnly = new DesignTools(writable(), off);
        expect(false, writesOnly.databaseDeletesEnabled());
        expect(58, writesOnly.names().size());
        expect(true, writesOnly.call("delete_database", Map.of()).error());
        expect(0, off.calls.size());

        try {
            AldhaniConfig.parse("""
                    {
                      "kyberBaseUrl": "https://domino.example",
                      "kyberUser": "reader",
                      "kyberPassword": "secret",
                      "bearerToken": "token",
                      "allowedNsf": ["aldhanitest.nsf"],
                      "allowDatabaseDelete": true
                    }""");
            throw new AssertionError("allowDatabaseDelete without allowWrite");
        } catch (IllegalArgumentException expected) {
            expect(true, expected.getMessage().contains("allowDatabaseDelete requires allowWrite"));
        }

        MissingAfterDeleteKyber kyber = new MissingAfterDeleteKyber();
        DesignTools tools = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf", "throwaway.nsf"],
                  "allowWrite": true,
                  "allowDatabaseDelete": true
                }"""), kyber);
        expect(true, tools.databaseDeletesEnabled());
        expect(59, tools.names().size());
        expect(false, tools.call("delete_database", Map.of("nsfPath", "throwaway.nsf")).error());
        expect("DELETE /api/kyber-v1/database?nsfPath=throwaway.nsf", kyber.calls.get(kyber.calls.size() - 1));
        expect(true, tools.allowedNsf().stream().anyMatch(path -> path.equalsIgnoreCase("throwaway.nsf")));
        DesignTools.ToolResult later = tools.call("list_design", Map.of(
                "type", "form", "nsfPath", "throwaway.nsf"));
        expect(true, later.error());
        expect(true, later.text().contains("Kyber returned HTTP 404"));
        expect(true, tools.call("delete_database", Map.of("nsfPath", "../escape.nsf")).error());
        expect(true, tools.call("delete_database", Map.of("nsfPath", "secret.nsf")).error());

        DesignTools gated = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf", "throwaway.nsf"],
                  "allowWrite": true,
                  "allowDatabaseDelete": true,
                  "writeNsf": ["aldhanitest.nsf"]
                }"""), new RecordingKyber());
        expect(true, gated.call("delete_database", Map.of("nsfPath", "throwaway.nsf")).error());

        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        expect(59, definitions.size());
        Map<String, Object> delete = null;
        for (Object raw : definitions) {
            Map<String, Object> tool = Json.object(raw);
            if ("delete_database".equals(tool.get("name"))) {
                delete = tool;
            }
        }
        expect(true, delete != null);
        expect(Boolean.TRUE, Json.object(delete.get("annotations")).get("destructiveHint"));
    }

    private static void importsAFullDesignIntoAnAllowlistedNsf() {
        RecordingKyber kyber = new RecordingKyber();
        kyber.reply = "{\"success\":true,\"imported\":1,\"nsfPath\":\"aldhanitest.nsf\"}";
        DesignTools tools = new DesignTools(writable(), kyber);
        expect(false, tools.call("import_design", Map.of(
                "elements", List.of(Map.of(
                        "type", "form",
                        "name", "Main",
                        "dxlParts", List.of("<form", " name='Main'/>"))),
                "compile", false,
                "dbTitle", "Imported",
                "encryption", "none")).error());
        expect("PUT /api/kyber-v1/import?nsfPath=aldhanitest.nsf&dbTitle=Imported&compile=false&encryption=none",
                kyber.calls.get(kyber.calls.size() - 1));
        expect("application/json; charset=utf-8", kyber.contentType);
        expect(true, kyber.body.contains("\"dxl\":\"<form name='Main'/>\""));

        expect(false, tools.call("import_design", Map.of(
                "dxlParts", List.of(
                        "{\"elements\":[{\"type\":\"form\",\"name\":\"Main\",",
                        "\"dxl\":\"<form name='Main'/>\"}]}"))).error());
        expect("PUT /api/kyber-v1/import?nsfPath=aldhanitest.nsf",
                kyber.calls.get(kyber.calls.size() - 1));

        expect(true, tools.call("import_design", Map.of(
                "nsfPath", "secret.nsf",
                "elements", List.of(Map.of("type", "form", "name", "Main", "dxl", "<form/>")))).error());
        expect(true, tools.call("import_design", Map.of(
                "nsfPath", "../escape.nsf",
                "elements", List.of(Map.of("type", "form", "name", "Main", "dxl", "<form/>")))).error());
        expect(true, new DesignTools(sample(), kyber).call("import_design", Map.of(
                "elements", List.of(Map.of("type", "form", "name", "Main", "dxl", "<form/>")))).error());
        expect(true, tools.call("import_design", Map.of(
                "elements", List.of(Map.of("type", "acl", "dxl", "<acl/>")))).error());

        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        Map<String, Object> imported = null;
        for (Object raw : definitions) {
            Map<String, Object> tool = Json.object(raw);
            if ("import_design".equals(tool.get("name"))) {
                imported = tool;
            }
        }
        expect(true, imported != null);
        expect(Boolean.TRUE, Json.object(imported.get("annotations")).get("destructiveHint"));
    }

    private static void syncsExportedDesign() throws Exception {
        DesignTools plain = new DesignTools(sample(), path -> {
            throw new AssertionError(path);
        });
        expect(true, plain.call("sync_repo", Map.of()).error());

        Path temp = Files.createTempDirectory("aldhani-repo");
        try {
            String raw = """
                    {
                      "kyberBaseUrl": "https://domino.example",
                      "kyberUser": "reader",
                      "kyberPassword": "secret",
                      "bearerToken": "token",
                      "allowedNsf": ["aldhanitest.nsf", "workshop.nsf"],
                      "allowWrite": true,
                      "repoRoot": "%s",
                      "repoNsf": ["aldhanitest.nsf"]
                    }
                    """.formatted(temp.toString().replace("\\", "\\\\"));
            AldhaniConfig config = AldhaniConfig.parse(raw);
            ExportKyber kyber = new ExportKyber();
            kyber.export = exportOf("Note", "13a", "form", "<form name='Note' replicaid='C1258E990043A21E'/>");
            DesignTools tools = new DesignTools(config, kyber);
            DesignTools.ToolResult created = tools.call("create_design", Map.of(
                    "type", "form", "name", "Probe", "nsfPath", "aldhanitest.nsf", "dxl", "<form/>"));
            expect(false, created.error());
            Map<String, Object> sync = Json.object(Json.object(Json.parse(created.text())).get("repoSync"));
            expect(2, ((Number) sync.get("written")).intValue());
            Path tree = temp.resolve("domino").resolve("aldhanitest.nsf-C1258E990043A21E");
            expect(true, Files.exists(tree.resolve("Forms").resolve("Note-13a.dxl")));
            expect(true, Files.exists(tree.resolve("Resources").resolve("Images").resolve("$DBIcon-136.dxl")));

            DesignTools.ToolResult status = tools.call("repo_status", Map.of());
            expect(false, status.error());
            Map<String, Object> statusJson = Json.object(Json.parse(status.text()));
            expect(temp.toAbsolutePath().normalize().toString(), statusJson.get("repoRoot"));
            List<?> statusDbs = (List<?>) statusJson.get("databases");
            expect(1, statusDbs.size());
            expect("aldhanitest.nsf", Json.object(statusDbs.get(0)).get("nsfPath"));
            expect(2, ((Number) Json.object(statusDbs.get(0)).get("elementCount")).intValue());

            kyber.export = exportOf(null, null, null, null);
            DesignTools.ToolResult deleted = tools.call("delete_design", Map.of(
                    "type", "form", "name", "Note", "nsfPath", "aldhanitest.nsf"));
            expect(false, deleted.error());
            expect(false, Files.exists(tree.resolve("Forms").resolve("Note-13a.dxl")));
            expect(true, Files.exists(tree.resolve("Resources").resolve("Images").resolve("$DBIcon-136.dxl")));

            DesignTools.ToolResult again = tools.call("sync_repo", Map.of("nsfPath", "aldhanitest.nsf"));
            expect(false, again.error());
            expect(false, Files.exists(tree.resolve("Forms").resolve("Note-13a.dxl")));
            expect(true, Files.exists(tree.resolve("Resources").resolve("Images").resolve("$DBIcon-136.dxl")));
            expect(true, tools.call("sync_repo", Map.of("nsfPath", "workshop.nsf")).error());
            expect(true, plain.call("repo_status", Map.of()).error());
        } finally {
            deleteTemp(temp);
        }
    }

    private static String exportOf(String formName, String formNote, String ignoredType, String ignoredDxl) {
        String form = formName == null ? "" : """
                ,{"type":"form","name":"%s","noteId":"%s","dxl":"<form name='%s' replicaid='C1258E990043A21E'/>"}
                """.formatted(formName, formNote, formName);
        return """
                {"nsfPath":"aldhanitest.nsf","elements":[
                  {"type":"image","name":"$DBIcon","noteId":"136","dxl":"<note name='$DBIcon' replicaid='C1258E990043A21E'/>"}%s
                ]}
                """.formatted(form);
    }

    private static void deleteTemp(Path root) throws Exception {
        if (!Files.exists(root)) {
            return;
        }
        try (var walk = Files.walk(root)) {
            for (Path path : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static final class ExportKyber implements KyberExchange {
        String export = "{}";

        public String get(String pathAndQuery) {
            if (!pathAndQuery.contains("/export")) {
                throw new AssertionError(pathAndQuery);
            }
            return export;
        }

        public String exchange(String method, String pathAndQuery, String body, String contentType) {
            return "{\"ok\":true,\"name\":\"Probe\"}";
        }
    }

    private static AldhaniConfig sample() {
        return AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf"]
                }""");
    }

    private static AldhaniConfig writable() {
        return AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf"],
                  "allowWrite": true
                }""");
    }

    private static void runsAnAllowlistedAgentWhenAsked() {
        DocumentKyber off = new DocumentKyber();
        DesignTools writesOnly = new DesignTools(writable(), off);
        expect(false, writesOnly.agentRunsEnabled());
        expect(false, writesOnly.names().contains("run_agent"));
        expect(true, writesOnly.call("run_agent", Map.of("name", "SmokeAgent")).error());
        expect(0, off.calls.size());

        try {
            AldhaniConfig.parse("""
                    {
                      "kyberBaseUrl": "https://domino.example",
                      "kyberUser": "reader",
                      "kyberPassword": "secret",
                      "bearerToken": "token",
                      "allowedNsf": ["aldhanitest.nsf"],
                      "allowAgentRun": true
                    }""");
            throw new AssertionError("allowAgentRun without allowWrite");
        } catch (IllegalArgumentException expected) {
            expect(true, expected.getMessage().contains("allowAgentRun requires allowWrite"));
        }

        DocumentKyber kyber = new DocumentKyber();
        DesignTools tools = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf"],
                  "allowWrite": true,
                  "allowAgentRun": true
                }"""), kyber);
        expect(true, tools.agentRunsEnabled());
        expect(true, tools.names().contains("run_agent"));
        expect(true, tools.names().contains("run_agent_with_context"));
        expect(60, tools.names().size());

        expect(false, tools.call("run_agent", Map.of(
                "name", "SmokeAgent",
                "payload", Map.of("Subject", "Hello"))).error());
        expect("POST /api/v1/run/agent?dataSource=aldhanitest", kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"agentName\":\"SmokeAgent\""));
        expect(true, kyber.body.contains("\"Subject\":\"Hello\""));

        String unid = "0123456789ABCDEF0123456789ABCDEF";
        expect(false, tools.call("run_agent_with_context", Map.of(
                "name", "SmokeAgent",
                "unid", unid)).error());
        expect("POST /api/v1/run/agentWithContext?dataSource=aldhanitest",
                kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"unids\":[\"" + unid + "\"]"));

        int before = kyber.calls.size();
        expect(true, tools.call("run_agent", Map.of("name", "SmokeAgent", "nsfPath", "secret.nsf")).error());
        expect(true, tools.call("run_agent", Map.of("name", "SmokeAgent", "nsfPath", "../escape.nsf")).error());
        expect(true, tools.call("run_agent_with_context", Map.of("name", "SmokeAgent")).error());
        expect(true, tools.call("run_agent", Map.of("name", "SmokeAgent", "payload", "text")).error());
        expect(before, kyber.calls.size());

        DocumentKyber empty = new DocumentKyber();
        empty.schemaReply = "[]";
        DesignTools missing = new DesignTools(AldhaniConfig.parse("""
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf"],
                  "allowWrite": true,
                  "allowAgentRun": true
                }"""), empty);
        DesignTools.ToolResult noSchema = missing.call("run_agent", Map.of("name", "SmokeAgent"));
        expect(true, noSchema.error());
        expect(true, noSchema.text().contains("enable_rest"));

        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        Map<String, Object> run = null;
        for (Object raw : definitions) {
            Map<String, Object> tool = Json.object(raw);
            if ("run_agent".equals(tool.get("name"))) {
                run = tool;
            }
        }
        expect(true, run != null);
        expect(Boolean.FALSE, Json.object(run.get("annotations")).get("readOnlyHint"));
    }

    private static void evaluatesAFormulaThroughDrapi() {
        DocumentKyber kyber = new DocumentKyber();
        DesignTools reads = new DesignTools(sample(), kyber);
        expect(true, reads.names().contains("run_formula"));
        expect(true, reads.names().contains("query_formula"));
        expect(false, reads.call("run_formula", Map.of("formula", "@Text(@Now)")).error());
        expect("POST /api/v1/run/formula?dataSource=aldhanitest", kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"formula\":\"@Text(@Now)\""));
        expect(true, kyber.body.contains("\"save\":false"));
        expect(true, kyber.body.contains("\"type\":\"domino\""));

        String unid = "0123456789ABCDEF0123456789ABCDEF";
        expect(false, reads.call("run_formula", Map.of(
                "formula", "Subject",
                "unid", unid)).error());
        expect(true, kyber.body.contains("\"unid\":\"" + unid + "\""));
        expect(false, reads.call("query_formula", Map.of("formula", "Form = 'Memo'", "count", 5)).error());
        expect(true, kyber.calls.get(kyber.calls.size() - 1).startsWith(
                "POST /api/v1/queryformula?dataSource=aldhanitest"));
        expect(true, kyber.calls.get(kyber.calls.size() - 1).contains("count=5"));
        expect(true, kyber.body.contains("\"query\":\"Form = 'Memo'\""));

        int before = kyber.calls.size();
        expect(true, reads.call("run_formula", Map.of(
                "formula", "Subject",
                "unid", unid,
                "query", "@All")).error());
        expect(true, reads.call("run_formula", Map.of(
                "formula", "Subject",
                "save", true)).error());
        expect(true, reads.call("run_formula", Map.of(
                "formula", "Subject",
                "nsfPath", "secret.nsf")).error());
        expect(true, reads.call("query_formula", Map.of()).error());
        expect(before, kyber.calls.size());

        DocumentKyber writer = new DocumentKyber();
        DesignTools tools = new DesignTools(writable(), writer);
        expect(false, tools.call("run_formula", Map.of(
                "formula", "Subject",
                "unid", unid,
                "save", true)).error());
        expect(true, writer.body.contains("\"save\":true"));

        McpProtocol protocol = new McpProtocol(reads);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        Map<String, Object> run = null;
        for (Object raw : definitions) {
            Map<String, Object> tool = Json.object(raw);
            if ("run_formula".equals(tool.get("name"))) {
                run = tool;
            }
        }
        expect(true, run != null);
        expect(Boolean.TRUE, Json.object(run.get("annotations")).get("readOnlyHint"));
    }

    private static void readsAndWritesDocumentAttachments() {
        DocumentKyber closed = new DocumentKyber();
        DesignTools reads = new DesignTools(sample(), closed);
        expect(true, reads.names().contains("list_attachments"));
        expect(true, reads.names().contains("get_attachment"));
        expect(true, reads.names().contains("get_richtext"));
        expect(false, reads.names().contains("add_attachment"));
        expect(true, reads.call("add_attachment", Map.of(
                "unid", "0123456789ABCDEF0123456789ABCDEF",
                "name", "note.txt",
                "contentBase64", "aGVsbG8=")).error());

        String unid = "0123456789ABCDEF0123456789ABCDEF";
        expect(false, reads.call("list_attachments", Map.of("unid", unid)).error());
        expect("GET /api/v1/attachmentnames/" + unid + "?dataSource=aldhanitest",
                closed.calls.get(closed.calls.size() - 1));
        DesignTools.ToolResult file = reads.call("get_attachment", Map.of("unid", unid, "name", "note.txt"));
        expect(false, file.error());
        expect(true, file.text().contains("\"contentBase64\":\"aGVsbG8=\""));
        expect("GET /api/v1/attachments/" + unid + "/note.txt?dataSource=aldhanitest",
                closed.calls.get(closed.calls.size() - 1));
        DesignTools.ToolResult rich = reads.call("get_richtext", Map.of("unid", unid));
        expect(false, rich.error());
        expect(true, rich.text().contains("Hello body"));
        expect("GET /api/v1/richtext/html/" + unid + "?dataSource=aldhanitest",
                closed.calls.get(closed.calls.size() - 1));

        DocumentKyber kyber = new DocumentKyber();
        DesignTools tools = new DesignTools(writable(), kyber);
        expect(true, tools.names().contains("add_attachment"));
        expect(false, tools.call("add_attachment", Map.of(
                "unid", unid,
                "name", "note.txt",
                "contentBase64", "aGVsbG8=",
                "contentType", "text/plain")).error());
        expect("POST /api/v1/attachments/" + unid + "?dataSource=aldhanitest",
                kyber.calls.get(kyber.calls.size() - 1));
        expect("note.txt", kyber.fileName);
        expect("hello", new String(kyber.fileBytes, StandardCharsets.UTF_8));
        expect(false, tools.call("delete_attachment", Map.of("unid", unid, "name", "note.txt")).error());
        expect("DELETE /api/v1/attachments/" + unid + "/note.txt?dataSource=aldhanitest",
                kyber.calls.get(kyber.calls.size() - 1));

        int before = kyber.calls.size();
        expect(true, tools.call("get_attachment", Map.of(
                "unid", unid, "name", "../secret.txt")).error());
        expect(true, tools.call("add_attachment", Map.of(
                "unid", unid, "name", "note.txt", "contentBase64", "aGVsbG8=",
                "nsfPath", "secret.nsf")).error());
        expect(true, tools.call("get_richtext", Map.of(
                "unid", unid, "richTextAs", "pdf")).error());
        expect(before, kyber.calls.size());

        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        Map<String, Object> delete = null;
        for (Object raw : definitions) {
            Map<String, Object> tool = Json.object(raw);
            if ("delete_attachment".equals(tool.get("name"))) {
                delete = tool;
            }
        }
        expect(true, delete != null);
        expect(Boolean.TRUE, Json.object(delete.get("annotations")).get("destructiveHint"));
    }

    private static void bulkDocumentsThroughDrapi() {
        DocumentKyber closed = new DocumentKyber();
        DesignTools reads = new DesignTools(sample(), closed);
        expect(true, reads.names().contains("bulk_get_documents"));
        expect(false, reads.names().contains("bulk_create_documents"));
        String unid = "0123456789ABCDEF0123456789ABCDEF";
        expect(true, reads.call("bulk_create_documents", Map.of(
                "documents", List.of(Map.of("Form", "Memo", "Subject", "Hello")))).error());
        expect(false, reads.call("bulk_get_documents", Map.of("unids", List.of(unid))).error());
        expect("POST /api/v1/bulk/unid?dataSource=aldhanitest", closed.calls.get(closed.calls.size() - 1));
        expect(true, closed.body.contains(unid));

        DocumentKyber kyber = new DocumentKyber();
        DesignTools tools = new DesignTools(writable(), kyber);
        expect(true, tools.names().contains("bulk_create_documents"));
        expect(false, tools.call("bulk_create_documents", Map.of(
                "documents", List.of(
                        Map.of("Form", "Memo", "Subject", "One"),
                        Map.of("Form", "Memo", "Subject", "Two")))).error());
        expect("POST /api/v1/bulk/create?dataSource=aldhanitest", kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"Subject\":\"One\""));
        expect(false, tools.call("bulk_update_documents", Map.of(
                "query", "Form = 'Memo'",
                "replaceItems", Map.of("Subject", "Updated"))).error());
        expect("PATCH /api/v1/bulk/update?dataSource=aldhanitest", kyber.calls.get(kyber.calls.size() - 1));
        expect(true, kyber.body.contains("\"query\":\"Form = 'Memo'\""));
        expect(false, tools.call("bulk_folder_documents", Map.of(
                "action", "add",
                "folderName", "Inbox",
                "unids", List.of(unid))).error());
        expect("POST /api/v1/bulk/folder?dataSource=aldhanitest", kyber.calls.get(kyber.calls.size() - 1));
        expect(false, tools.call("bulk_delete_documents", Map.of("unids", List.of(unid))).error());
        expect("POST /api/v1/bulk/delete?dataSource=aldhanitest", kyber.calls.get(kyber.calls.size() - 1));

        int before = kyber.calls.size();
        expect(true, tools.call("bulk_create_documents", Map.of(
                "documents", List.of(Map.of("Subject", "NoForm")))).error());
        expect(true, tools.call("bulk_delete_documents", Map.of("unids", List.of("AA"))).error());
        expect(true, tools.call("bulk_folder_documents", Map.of(
                "action", "move", "folderName", "Inbox", "unids", List.of(unid))).error());
        expect(true, tools.call("bulk_create_documents", Map.of(
                "nsfPath", "secret.nsf",
                "documents", List.of(Map.of("Form", "Memo")))).error());
        expect(before, kyber.calls.size());

        McpProtocol protocol = new McpProtocol(tools);
        McpProtocol.HttpReply listed = protocol.handle("""
                {"jsonrpc":"2.0","id":1,"method":"tools/list"}""");
        List<?> definitions = (List<?>) Json.object(Json.object(Json.parse(listed.body())).get("result")).get("tools");
        Map<String, Object> delete = null;
        for (Object raw : definitions) {
            Map<String, Object> tool = Json.object(raw);
            if ("bulk_delete_documents".equals(tool.get("name"))) {
                delete = tool;
            }
        }
        expect(true, delete != null);
        expect(Boolean.TRUE, Json.object(delete.get("annotations")).get("destructiveHint"));
    }

    private static final class MissingAfterDeleteKyber implements KyberExchange {
        final List<String> calls = new ArrayList<>();
        boolean deleted;

        public String get(String pathAndQuery) {
            calls.add("GET " + pathAndQuery);
            if (deleted && pathAndQuery.contains("throwaway.nsf")) {
                throw new KyberException(404, "Database not found");
            }
            return "{\"Forms\":[]}";
        }

        public String exchange(String method, String pathAndQuery, String body, String contentType) {
            calls.add(method + " " + pathAndQuery);
            if ("DELETE".equals(method) && pathAndQuery.contains("/database?")) {
                deleted = true;
                return "{\"success\":true,\"nsfPath\":\"throwaway.nsf\"}";
            }
            return "{\"ok\":true}";
        }
    }

    private static final class DocumentKyber implements KyberExchange {
        final List<String> calls = new ArrayList<>();
        String body;
        String contentType;
        String schemaReply = "[{\"schemaName\":\"aldhanitest\"}]";
        String documentReply = "{\"@unid\":\"0123456789ABCDEF0123456789ABCDEF\",\"Form\":\"Memo\",\"Subject\":\"Hello\"}";
        String fileName;
        byte[] fileBytes = new byte[0];

        public String get(String pathAndQuery) {
            calls.add("GET " + pathAndQuery);
            if (pathAndQuery.startsWith("/api/setup-v1/schemas")) {
                return schemaReply;
            }
            return documentReply;
        }

        public byte[] getBytes(String pathAndQuery) {
            calls.add("GET " + pathAndQuery);
            if (pathAndQuery.contains("/richtext/")) {
                return "Hello body".getBytes(StandardCharsets.UTF_8);
            }
            return "hello".getBytes(StandardCharsets.UTF_8);
        }

        public String exchange(String method, String pathAndQuery, String body, String contentType) {
            calls.add(method + " " + pathAndQuery);
            this.body = body;
            this.contentType = contentType;
            if (pathAndQuery.startsWith("/api/setup-v1/")) {
                return "{\"ok\":true}";
            }
            return documentReply;
        }

        public String postMultipart(String pathAndQuery, String fileName, String contentType, byte[] data) {
            calls.add("POST " + pathAndQuery);
            this.fileName = fileName;
            this.fileBytes = data;
            this.contentType = contentType;
            return "{\"status\":\"upload complete\"}";
        }
    }

    private static void checksTheMcpServlet() throws Exception {
        Path config = Files.createTempFile("aldhani-servlet-", ".json");
        Files.writeString(config, """
                {
                  "kyberBaseUrl": "https://domino.example",
                  "kyberUser": "reader",
                  "kyberPassword": "secret",
                  "bearerToken": "token",
                  "allowedNsf": ["aldhanitest.nsf"],
                  "publicBaseUrl": "https://domino.example"
                }""");
        String previous = System.getProperty("aldhani.config");
        System.setProperty("aldhani.config", config.toString());
        try {
            TestMcpServlet servlet = new TestMcpServlet();
            servlet.init();
            FakeHttp get = new FakeHttp("GET", null, Map.of());
            servlet.get(get.request, get.response);
            expect(405, get.status);

            FakeHttp missingType = new FakeHttp("POST", "{}", Map.of("Accept", "application/json"));
            servlet.post(missingType.request, missingType.response);
            expect(415, missingType.status);

            FakeHttp anonymous = new FakeHttp("POST", "{}", Map.of(
                    "Accept", "application/json",
                    "Content-Type", "application/json"));
            servlet.post(anonymous.request, anonymous.response);
            expect(401, anonymous.status);
            expect(true, anonymous.header("WWW-Authenticate").contains("Aldhani"));

            FakeHttp ping = new FakeHttp("POST",
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}",
                    Map.of(
                            "Accept", "application/json",
                            "Content-Type", "application/json; charset=utf-8",
                            "Authorization", "Aldhani token"));
            servlet.post(ping.request, ping.response);
            ping.capture();
            expect(200, ping.status);
            expect(true, ping.body.contains("\"result\""));

            FakeHttp huge = new FakeHttp("POST", "x".repeat(1_000_001), Map.of(
                    "Accept", "application/json",
                    "Content-Type", "application/json",
                    "Authorization", "Aldhani token"));
            servlet.post(huge.request, huge.response);
            expect(413, huge.status);
        } finally {
            if (previous == null) {
                System.clearProperty("aldhani.config");
            } else {
                System.setProperty("aldhani.config", previous);
            }
            Files.deleteIfExists(config);
            Files.deleteIfExists(config.resolveSibling("aldhani-oauth.pem"));
        }
    }

    private static final class TestMcpServlet extends McpServlet {
        void get(HttpServletRequest request, HttpServletResponse response) throws Exception {
            doGet(request, response);
        }

        void post(HttpServletRequest request, HttpServletResponse response) throws Exception {
            doPost(request, response);
        }
    }

    private static final class FakeHttp {
        final Map<String, String> headers = new LinkedHashMap<>();
        final StringWriter bodyWriter = new StringWriter();
        final HttpServletRequest request;
        final HttpServletResponse response;
        int status = 200;
        String body = "";

        FakeHttp(String method, String requestBody, Map<String, String> requestHeaders) {
            headers.putAll(requestHeaders);
            String payload = requestBody == null ? "" : requestBody;
            request = (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class<?>[] {HttpServletRequest.class},
                    (proxy, invoked, args) -> switch (invoked.getName()) {
                        case "getMethod" -> method;
                        case "getHeader" -> headers.get(String.valueOf(args[0]));
                        case "getServerName" -> "domino.example";
                        case "getServerPort" -> 443;
                        case "getScheme" -> "https";
                        case "isSecure" -> true;
                        case "getContentType" -> headers.get("Content-Type");
                        case "getReader" -> new BufferedReader(new StringReader(payload));
                        case "setCharacterEncoding" -> null;
                        case "getCookies" -> null;
                        default -> defaultValue(invoked.getReturnType());
                    });
            response = (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[] {HttpServletResponse.class},
                    (proxy, invoked, args) -> {
                        switch (invoked.getName()) {
                            case "setStatus" -> status = (Integer) args[0];
                            case "sendError" -> status = (Integer) args[0];
                            case "setHeader" -> headers.put(String.valueOf(args[0]), String.valueOf(args[1]));
                            case "addHeader" -> {
                                String name = String.valueOf(args[0]);
                                String value = String.valueOf(args[1]);
                                String existing = headers.get(name);
                                headers.put(name, existing == null ? value : existing + ", " + value);
                            }
                            case "setCharacterEncoding", "setContentType" -> {
                            }
                            case "getWriter" -> {
                                return new PrintWriter(bodyWriter, true);
                            }
                            default -> {
                                return defaultValue(invoked.getReturnType());
                            }
                        }
                        return defaultValue(invoked.getReturnType());
                    });
        }

        String header(String name) {
            String value = headers.get(name);
            return value == null ? "" : value;
        }

        void capture() {
            body = bodyWriter.toString();
        }
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        return 0;
    }

    private static final class RecordingKyber implements KyberExchange {
        final List<String> calls = new ArrayList<>();
        String body;
        String contentType;
        String reply = "{}";

        public String get(String pathAndQuery) {
            calls.add("GET " + pathAndQuery);
            return reply;
        }

        public String exchange(String method, String pathAndQuery, String body, String contentType) {
            calls.add(method + " " + pathAndQuery);
            this.body = body;
            this.contentType = contentType;
            return reply;
        }
    }

    private static void expect(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
