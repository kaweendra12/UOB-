package spiritpond.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Virtual identity, server side: accounts, passwords, sessions, scores and the guardian rank.
 * Everything is stored in an SQLite database file (users.db) through JDBC.
 *
 * Passwords are never stored. Each gets a random salt and is hashed with PBKDF2.
 * Sessions work like web sessions: after login a random token is created and given to the
 * client as a cookie (see CookieJar). The database keeps only a HASH of the token plus an
 * expiry time. Next time the client shows the cookie, the token is hashed and looked up.
 * All SQL uses prepared statements (the ? marks), which prevents SQL injection.
 * Needs the sqlite-jdbc library (see CREDITS).
 */
public class UserManager {
    private static final String DB_URL = "jdbc:sqlite:users.db";

    private final Connection db;

    public UserManager() {
        this.db = open();
    }

    private static Connection open() {
        try {
            Connection connection = DriverManager.getConnection(DB_URL);
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE IF NOT EXISTS users ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "name_key TEXT NOT NULL UNIQUE, "
                        + "display_name TEXT NOT NULL, "
                        + "salt TEXT NOT NULL, "
                        + "hash TEXT NOT NULL, "
                        + "best_score INTEGER NOT NULL DEFAULT 0, "
                        + "is_guardian INTEGER NOT NULL DEFAULT 0)");
                statement.execute("CREATE TABLE IF NOT EXISTS sessions ("
                        + "token_hash TEXT PRIMARY KEY, "
                        + "name_key TEXT NOT NULL, "
                        + "expires_at INTEGER NOT NULL)");
            }
            return connection;
        } catch (SQLException e) {
            throw new IllegalStateException("Could not open the user database: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------ accounts

    /** Returns null if registration worked, otherwise a message for the player. */
    public String register(String name, String password) {
        name = name.trim();
        if (name.isEmpty() || name.length() > 30) {
            return "Please choose a valid guardian name";
        }
        if (password.length() < 4) {
            return "The secret word needs at least 4 characters";
        }
        if (exists(name)) {
            return "That guardian name is already taken";
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String sql = "INSERT INTO users (name_key, display_name, salt, hash) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setString(1, name.toLowerCase());
            statement.setString(2, name);
            statement.setString(3, Base64.getEncoder().encodeToString(salt));
            statement.setString(4, Base64.getEncoder().encodeToString(hash(password, salt)));
            statement.executeUpdate();
            return null;
        } catch (SQLException e) {
            return "Could not save the account: " + e.getMessage();
        }
    }

    /** True if the name exists and the password matches the saved hash. */
    public boolean login(String name, String password) {
        String sql = "SELECT salt, hash FROM users WHERE name_key = ?";
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setString(1, name.trim().toLowerCase());
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) {
                    return false;
                }
                byte[] salt = Base64.getDecoder().decode(row.getString("salt"));
                byte[] expected = Base64.getDecoder().decode(row.getString("hash"));
                return MessageDigest.isEqual(expected, hash(password, salt));
            }
        } catch (SQLException e) {
            System.err.println("Login failed: " + e.getMessage());
            return false;
        }
    }

    // ------------------------------------------------------------------ sessions (cookies)

    /** Creates a session for a logged-in player and returns the secret token for the cookie. */
    public String createSession(String name, int days) {
        long now = System.currentTimeMillis() / 1000;
        byte[] raw = new byte[32];
        new SecureRandom().nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        try (PreparedStatement cleanup = db.prepareStatement("DELETE FROM sessions WHERE expires_at < ?")) {
            cleanup.setLong(1, now);
            cleanup.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Could not clean old sessions: " + e.getMessage());
        }
        String sql = "INSERT INTO sessions (token_hash, name_key, expires_at) VALUES (?, ?, ?)";
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setString(1, hashToken(token));
            statement.setString(2, name.trim().toLowerCase());
            statement.setLong(3, now + days * 24L * 3600L);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create the session: " + e.getMessage(), e);
        }
        return token;
    }

    /** Returns the player's name if the token belongs to a session that has not expired, otherwise null. */
    public String validateSession(String token) {
        String sql = "SELECT u.display_name FROM sessions s JOIN users u ON u.name_key = s.name_key "
                + "WHERE s.token_hash = ? AND s.expires_at > ?";
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setString(1, hashToken(token));
            statement.setLong(2, System.currentTimeMillis() / 1000);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? row.getString("display_name") : null;
            }
        } catch (SQLException e) {
            System.err.println("Could not check the session: " + e.getMessage());
            return null;
        }
    }

    /** Logout: the session is deleted, so the cookie becomes useless. */
    public void endSession(String token) {
        try (PreparedStatement statement = db.prepareStatement("DELETE FROM sessions WHERE token_hash = ?")) {
            statement.setString(1, hashToken(token));
            statement.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Could not end the session: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ scores and rank

    /** Saves the score only if it beats the player's best. */
    public void recordScore(String name, int score) {
        String sql = "UPDATE users SET best_score = ? WHERE name_key = ? AND best_score < ?";
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setInt(1, score);
            statement.setString(2, name.trim().toLowerCase());
            statement.setInt(3, score);
            statement.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Could not save the score: " + e.getMessage());
        }
    }

    public int getBestScore(String name) {
        String sql = "SELECT best_score FROM users WHERE name_key = ?";
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setString(1, name.trim().toLowerCase());
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? row.getInt("best_score") : 0;
            }
        } catch (SQLException e) {
            System.err.println("Could not read the score: " + e.getMessage());
            return 0;
        }
    }

    /** True if this player has already become a Sacred Pond Guardian. */
    public boolean isGuardian(String name) {
        String sql = "SELECT is_guardian FROM users WHERE name_key = ?";
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setString(1, name.trim().toLowerCase());
            try (ResultSet row = statement.executeQuery()) {
                return row.next() && row.getInt("is_guardian") == 1;
            }
        } catch (SQLException e) {
            System.err.println("Could not read the rank: " + e.getMessage());
            return false;
        }
    }

    /** Called after the player wins the Ougir battle. */
    public void makeGuardian(String name) {
        String sql = "UPDATE users SET is_guardian = 1 WHERE name_key = ?";
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setString(1, name.trim().toLowerCase());
            statement.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Could not save the rank: " + e.getMessage());
        }
    }

    /** The best players as text lines, highest score first. */
    public List<String> getTopScores(int count) {
        List<String> lines = new ArrayList<>();
        String sql = "SELECT display_name, best_score FROM users "
                + "ORDER BY best_score DESC, display_name LIMIT ?";
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setInt(1, count);
            try (ResultSet rows = statement.executeQuery()) {
                int rank = 1;
                while (rows.next()) {
                    lines.add(rank + ".  " + rows.getString("display_name") + "  -  " + rows.getInt("best_score"));
                    rank++;
                }
            }
        } catch (SQLException e) {
            System.err.println("Could not read the leaderboard: " + e.getMessage());
        }
        return lines;
    }

    // ------------------------------------------------------------------ helpers

    private boolean exists(String name) {
        try (PreparedStatement statement = db.prepareStatement("SELECT 1 FROM users WHERE name_key = ?")) {
            statement.setString(1, name.toLowerCase());
            try (ResultSet row = statement.executeQuery()) {
                return row.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    /** Slow hash for passwords (people choose weak ones, so guessing must be expensive). */
    private byte[] hash(String password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 65536, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Password hashing failed", e);
        }
    }

    /** Quick hash for session tokens (they are long random values, so a fast hash is enough). */
    private static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Token hashing failed", e);
        }
    }
}
