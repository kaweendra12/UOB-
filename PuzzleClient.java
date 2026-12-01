package spiritpond.api;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

/** Talks to the Fish API over HTTP. The only class that knows about HTTP and JSON. */
public class PuzzleClient {
    private static final String API_URL =
            "http://marcconrad.com/uob/fish/api.php?out=json&base64=no";

    /** Asks the API for one new round: picture link, fish count and chest count. */
    public Puzzle fetchPuzzle() throws IOException {
        String json = httpGet(API_URL);
        String link = readField(json, "question").replace("\\/", "/");
        int fish = Integer.parseInt(readField(json, "fish"));
        int chest = Integer.parseInt(readField(json, "chest"));
        return new Puzzle(link, fish, chest);
    }

    /** Downloads the picture from the link returned by the API. */
    public BufferedImage fetchImage(String imageUrl) throws IOException {
        BufferedImage image = ImageIO.read(new URL(imageUrl));
        if (image == null) {
            throw new IOException("The image could not be read");
        }
        return image;
    }

    /** Sends an HTTP GET request, following redirects, and returns the response text. */
    private String httpGet(String address) throws IOException {
        String current = address;
        for (int attempt = 0; attempt < 5; attempt++) {
            HttpURLConnection connection = (HttpURLConnection) new URL(current).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setInstanceFollowRedirects(false);

            int code = connection.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String location = connection.getHeaderField("Location");
                if (location == null) {
                    throw new IOException("Redirect without a Location header");
                }
                current = new URL(new URL(current), location).toString();
                continue; // ask again at the new address
            }
            if (code != 200) {
                throw new IOException("Server answered with code " + code);
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder text = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    text.append(line);
                }
                return text.toString();
            }
        }
        throw new IOException("Too many redirects");
    }

    /** Finds the value of one field in the JSON text, for example "fish" : 7 */
    private String readField(String json, String key) throws IOException {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"?([^\",}\\s]+)\"?").matcher(json);
        if (m.find()) {
            return m.group(1).trim();
        }
        throw new IOException("Field '" + key + "' not found in: " + json);
    }
}