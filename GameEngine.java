package spiritpond.logic;

/**
 * The rules of the counting game: lives, score, streak bonus, win and lose.
 * It has no Swing code and no network code, so it is easy to test and change
 * (low coupling, high cohesion).
 */

public class GameEngine {
	public enum Result {CORRECT, WRONG }
	public static final int MAX_LIVES = 3;
	public static final int TOTAL_GATHERINGS = 5;
	public static final int BASE_POINTS = 10;
	public static final int STREAK_BONUS =5; 
	
	private int lives;
	private int  score;
	private int rescued; // gatherings guided to the lives
	private int streak; // correct answers in a row
	private int lastPoints;// points from the last correct answer
	private int fishCount; // the correct answer from the current picture
	
	public GameEngine() {
		reset();
	}
	
	/** Starts a fresh game. */
	public void reset() {
		lives = MAX_LIVES;
		score = 0;
		rescued = 0;
		streak = 0;
		lastPoints = 0;
	}
	
	/** Called when a new picture arrives, with the correct fish count from the API */
	public void setFishCount(int fishCount) {
		this.fishCount = fishCount;
	}
	
	/** Compares the player's number with the correct fish count. */
	public Result checkAnswer(int answer) {
		if (answer == fishCount) {
			lastPoints = BASE_POINTS + (streak >= 2 ? STREAK_BONUS : 0);
			score += lastPoints;
			streak++;
			rescued++;
			return Result.CORRECT;
		}
		lives--;
		streak = 0;
		return Result.WRONG;
	}
	
	public boolean isWon() { return rescued >= TOTAL_GATHERINGS;}
	public boolean isLost( ) {return lives <= 0;}
	public boolean isGameOver() {return isWon() || isLost();}
	
	public int getLives() {return lives;}
	public int getScore() {return score;}
	public int getRescued() {return rescued;}
	public int getLastPoints() { return lastPoints;}
	
}
	
	
	

