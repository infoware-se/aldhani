package se.infoware.domino.aldhani;

import com.code_intelligence.jazzer.api.FuzzedDataProvider;

/**
 * Jazzer target for {@link Json}. Scorecard looks for this Jazzer import outside {@code
 * src/test}. Parse failures stay expected. A successful parse must write and parse again.
 */
public final class JsonFuzzer {
    private static final int MAX_CHARS = 65536;

    private JsonFuzzer() {}

    public static void fuzzerTestOneInput(FuzzedDataProvider data) {
        String text = data.consumeRemainingAsString();
        if (text.length() > MAX_CHARS) {
            return;
        }
        Object parsed;
        try {
            parsed = Json.parse(text);
        } catch (RuntimeException parseFailed) {
            return;
        }
        try {
            Json.parse(Json.write(parsed));
        } catch (RuntimeException roundTripFailed) {
            throw new RuntimeException("Json round trip failed", roundTripFailed);
        }
    }
}
