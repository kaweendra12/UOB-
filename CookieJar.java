package spiritpond.auth;

import java.io.IOException;
import java.net.HttpCookie;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Virtual identity, client side: the cookie jar. It keeps the session cookie the way a browser would.
 *  - Persistent cookie ("Keep me signed in"): saved in the file cookies.txt with an expiry time,
 *    so it survives closing the game.
 *  - Session cookie: kept only in memory, so it disappears when the game closes.
 * The cookie holds only a random token. Who it belongs to is stored in the database.
 */
public class CookieJar {
    public static final String COOKIE_NAME = "SPG_SESSION";
    private static final Path FILE = Paths.get("cookies.txt");

    private HttpCookie sessionOnly;   // the in-memory (session) cookie

    /** Builds the cookie. days is used only for a persistent cookie. */
    public HttpCookie create(String token, boolean persistent, int days) {
        HttpCookie cookie = new HttpCookie(COOKIE_NAME, token);
        cookie.setPath("/");
        cookie.setHttpOnly(true);                                  // the game's own code is the only reader
        cookie.setMaxAge(persistent ? days * 24L * 3600L : -1);    // -1 means "until the program closes"
        return cookie;
    }

    /** Stores the cookie: in the file if it is persistent, otherwise in memory. */
    public void store(HttpCookie cookie) {
        clear();
        if (cookie.getMaxAge() > 0) {
            long expires = System.currentTimeMillis() / 1000 + cookie.getMaxAge();
            try {
                Files.write(FILE, List.of(cookie.getName() + ";" + cookie.getValue() + ";" + expires),
                        StandardCharsets.UTF_8);
            } catch (IOException e) {
                System.err.println("Could not save the cookie: " + e.getMessage());
            }
        } else {
            sessionOnly = cookie;
        }
    }

    /** Returns the token the cookie jar holds, or null if there is none or it has expired. */
    public String readToken() {
        if (sessionOnly != null) {
            return sessionOnly.getValue();
        }
        try {
            if (!Files.exists(FILE)) {
                return null;
            }
            List<String> lines = Files.readAllLines(FILE, StandardCharsets.UTF_8);
            if (lines.isEmpty()) {
                return null;
            }
            String[] parts = lines.get(0).split(";");
            if (parts.length != 3 || !COOKIE_NAME.equals(parts[0])) {
                return null;
            }
            if (Long.parseLong(parts[2]) <= System.currentTimeMillis() / 1000) {
                clear();                      // expired cookies are thrown away
                return null;
            }
            return parts[1];
        } catch (IOException | NumberFormatException e) {
            return null;
        }
    }

    /** Deletes the cookie (logout). */
    public void clear() {
        sessionOnly = null;
        try {
            Files.deleteIfExists(FILE);
        } catch (IOException e) {
            System.err.println("Could not delete the cookie file: " + e.getMessage());
        }
    }

    /** The cookie written like a Set-Cookie header, for the console and for explaining it. */
    public String describe(HttpCookie cookie) {
        StringBuilder text = new StringBuilder(cookie.getName() + "=" + cookie.getValue());
        text.append("; Path=").append(cookie.getPath());
        if (cookie.getMaxAge() > 0) {
            text.append("; Max-Age=").append(cookie.getMaxAge());
        }
        if (cookie.isHttpOnly()) {
            text.append("; HttpOnly");
        }
        return text.toString();
    }
}