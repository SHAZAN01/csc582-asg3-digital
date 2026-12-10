package de.neemann.digital.lang;

/**
 * Stub used only by the test harness. The real Lang class (Digital a4789afc) loads
 * translations with XStream, which I don't include. Lang is only used for message
 * text, so returning the key doesn't change any computed value.
 */
public final class Lang {
    private Lang() {
    }

    /**
     * @param key    the key
     * @param params ignored
     * @return the key itself
     */
    public static String get(String key, Object... params) {
        return key;
    }

    /**
     * @param key    the key
     * @param params ignored
     * @return null
     */
    public static String getNull(String key, Object... params) {
        return null;
    }
}
