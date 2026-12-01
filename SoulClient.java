package spiritpond.api;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A second web service: the Random User API. After a correct fish count, one "soul" is released
 * and the game asks the service for a name and a country for it.
 * Example call: https://randomuser.me/api/?inc=name,location
 * The people are generated test data, not real people, and no picture is used.
 * The game never depends on this: if the service is slow or offline, the story still works.
 */
public class SoulClient {
    private static final String URL = "https://randomuser.me/api/?inc=name,location";
    private static final String USER_AGENT = "GuardianOfTheSacredPond/1.0 (university student project)";

    private static final Pattern FIRST = field("first");
    private static final Pattern LAST = field("last");
    private static final Pattern COUNTRY = field("country");

    private static Pattern field(String key) {
        return Pattern.compile("\"" + key + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    }

    /** Asks the service for one soul. */
    public Soul fetchSoul() throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new java.net.URL(URL).openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("User-Agent", USER_AGENT);
        connection.setRequestProperty("Accept", "application/json");
        connection.setConnectTimeout(4000);
        connection.setReadTimeout(4000);
        if (connection.getResponseCode() != 200) {
            throw new IOException("Random User answered with code " + connection.getResponseCode());
        }
        StringBuilder json = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                json.append(line);
            }
        }
        return parse(json.toString());
    }

    /** Reads the first name, last name and country out of the JSON reply. */
    static Soul parse(String json) throws IOException {
        if (json.contains("\"error\"")) {
            throw new IOException("The service reported an error");
        }
        Matcher first = FIRST.matcher(json);
        Matcher last = LAST.matcher(json);
        Matcher country = COUNTRY.matcher(json);
        if (!first.find() || !last.find() || !country.find()) {
            throw new IOException("Unexpected reply from Random User");
        }
        return new Soul(unescape(first.group(1)) + " " + unescape(last.group(1)), unescape(country.group(1)));
    }

    /** Turns JSON escapes such as \" and \u00e9 back into normal characters. */
    static String unescape(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) {
                out.append(c);
                continue;
            }
            char next = s.charAt(++i);
            if (next == 'u' && i + 4 < s.length()) {
                out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                i += 4;
            } else {
                out.append(next);
            }
        }
        return out.toString();
    }
}