package spiritpond.ui;

import java.awt.CardLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.KeyStroke;

import spiritpond.api.PuzzleClient;
import spiritpond.api.SoulClient;
import spiritpond.audio.MusicManager;
import spiritpond.audio.SoundEffects;
import spiritpond.auth.UserManager;
import spiritpond.auth.CookieJar;
import spiritpond.logic.BattleEngine;
import spiritpond.logic.GameEngine;

import java.net.HttpCookie;

/**
 * The main window. It owns the shared objects (users, API client, engines, music)
 * and switches between the screens. currentUser is the simple session.
 */
public class AppWindow extends JFrame {
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);

    private final UserManager users = new UserManager();
    private final PuzzleClient client = new PuzzleClient();
    private final GameEngine engine = new GameEngine();
    private final BattleEngine battleEngine = new BattleEngine();
    private final MusicManager music = new MusicManager();
    private final SoundEffects sfx = new SoundEffects();
    private final CookieJar cookies = new CookieJar();
    private final SoulClient souls = new SoulClient();

    private final StartPanel startPanel;
    private final LoginPanel loginPanel;
    private final RegisterPanel registerPanel;
    private final BattlePanel battlePanel;
    private final GamePanel gamePanel;
    private final ResultPanel resultPanel;
    private String sessionToken;

    private String currentUser;

    public AppWindow() {
        super("Guardian of the Sacred Pond");
        startPanel = new StartPanel(this);
        loginPanel = new LoginPanel(this);
        registerPanel = new RegisterPanel(this);
        battlePanel = new BattlePanel(this);
        gamePanel = new GamePanel(this);
        resultPanel = new ResultPanel(this);

        root.add(startPanel, "start");
        root.add(loginPanel, "login");
        root.add(registerPanel, "register");
        root.add(battlePanel, "battle");
        root.add(gamePanel, "game");
        root.add(resultPanel, "result");
        add(root);

        // EVENT: F2 turns the music on or off on every screen
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "mute");
        getRootPane().getActionMap().put("mute", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
            	sfx.setMuted(music.toggleMute());
            }
        });

        setSize(1024, 640);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        showStart();
    }

    public void showStart() {
        battlePanel.stop();
        music.leaveFight();      // if a fight was running, this brings the game music back
        music.playGame();
        currentUser = null;
        cards.show(root, "start");
    }

    public void showLogin() {
        battlePanel.stop();
        music.leaveFight();
        music.playGame();
        currentUser = null;
        loginPanel.clear();
        cards.show(root, "login");
    }

    public void showRegister() {
        registerPanel.clear();
        cards.show(root, "register");
    }

    /** Called by the login and register screens once the player is accepted. */
    public void onLoggedIn(String name) {
        currentUser = name;
        startBattle();   // every visit to the temple starts with the Ougir battle
    }

    public void startBattle() {
        music.enterFight();           // pauses the game music, starts fight + wave music
        battlePanel.startBattle();
        cards.show(root, "battle");
    }

    public void startCounting() {
        battlePanel.stop();
        music.leaveFight();           // the game music continues where it paused
        music.playGame();
        gamePanel.startNewGame();
        cards.show(root, "game");
    }

    public void showResult() {
        resultPanel.refresh();
        cards.show(root, "result");
    }
    
    /** "Enter the Temple": a valid cookie signs the player in without a password. */
    public void enterTemple() {
        String token = cookies.readToken();
        String name = token == null ? null : users.validateSession(token);
        if (name != null) {
            sessionToken = token;
            System.out.println("Signed in with a valid cookie: " + name);
            onLoggedIn(name);
        } else {
            cookies.clear();
            showLogin();
        }
    }

    /** After a correct password: create a session and hand the client a cookie. */
    public void signIn(String name, boolean remember) {
        sessionToken = users.createSession(name, remember ? 7 : 1);
        HttpCookie cookie = cookies.create(sessionToken, remember, 7);
        cookies.store(cookie);
        System.out.println("Set-Cookie: " + cookies.describe(cookie));
        onLoggedIn(name);
    }

    /** Logout: delete the session in the database and throw the cookie away. */
    public void logout() {
        if (sessionToken != null) {
            users.endSession(sessionToken);
            sessionToken = null;
        }
        cookies.clear();
        showLogin();
    }

    public UserManager getUsers() { return users; }
    public PuzzleClient getClient() { return client; }
    public GameEngine getEngine() { return engine; }
    public BattleEngine getBattleEngine() { return battleEngine; }
    public MusicManager getMusic() { return music; }
    public String getCurrentUser() { return currentUser; }
    public SoundEffects getSfx() { return sfx; }
    public SoulClient getSouls() { return souls; }
}