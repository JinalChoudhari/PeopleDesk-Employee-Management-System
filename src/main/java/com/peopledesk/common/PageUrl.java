package com.peopledesk.common;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Builds "/path?a=1&b=2&" so a pager can simply append "page=N". Blank values are skipped. */
public final class PageUrl {
    private PageUrl() {}

    public static String build(String path, Object... keyValuePairs) {
        StringBuilder sb = new StringBuilder(path).append('?');
        for (int i = 0; i + 1 < keyValuePairs.length; i += 2) {
            Object value = keyValuePairs[i + 1];
            if (value == null || value.toString().isBlank()) continue;
            sb.append(keyValuePairs[i]).append('=')
              .append(URLEncoder.encode(value.toString(), StandardCharsets.UTF_8)).append('&');
        }
        return sb.toString();
    }
}
