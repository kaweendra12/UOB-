package spiritpond.logic;

/**
 * The rules of the Ougir battle: lanes, guardian position, waves, Ougir types and pond health.
 * It has no Swing code and no timers. The screen reads the keys and runs the clock,
 * and calls the methods here, so the rules can be tested in the Console.
 */
public class BattleEngine {

    /** The kinds of Ougir: hits needed, pond damage if it escapes, and how much of the normal time it gets. */
    public enum OugirType {
        NORMAL(1, 1, 1.0),
        FAST(1, 1, 0.6),
        TOUGH(2, 2, 1.0);

        private final int hits;
        private final int damage;
        private final double lifeFactor;

        OugirType(int hits, int damage, double lifeFactor) {
            this.hits = hits;
            this.damage = damage;
            this.lifeFactor = lifeFactor;
        }

        public int getHits() { return hits; }
        public int getDamage() { return damage; }
        public double getLifeFactor() { return lifeFactor; }
    }

    public enum AttackResult { MISS, HIT, DEFEATED }

    public static final int LANES = 5;
    public static final int MAX_POND_HEALTH = 5;

    // the Ougirs of each wave, in the order they appear
    private static final OugirType[][] WAVE_TYPES = {
        { OugirType.NORMAL, OugirType.NORMAL, OugirType.NORMAL },
        { OugirType.NORMAL, OugirType.NORMAL, OugirType.FAST, OugirType.NORMAL },
        { OugirType.NORMAL, OugirType.FAST, OugirType.TOUGH, OugirType.FAST, OugirType.TOUGH }
    };
    public static final int TOTAL_WAVES = WAVE_TYPES.length;

    private int pondHealth;
    private int wave;                  // 0 = battle not started yet
    private int toSpawn;               // Ougirs of this wave that have not appeared yet
    private OugirType[] typeInLane;    // null = no Ougir in that lane
    private int[] hitsLeft;
    private int guardianLane;
    private int defeatedTotal;

    public BattleEngine() {
        reset();
    }

    /** Starts a fresh battle. */
    public void reset() {
        pondHealth = MAX_POND_HEALTH;
        wave = 0;
        toSpawn = 0;
        typeInLane = new OugirType[LANES];
        hitsLeft = new int[LANES];
        guardianLane = LANES / 2;
        defeatedTotal = 0;
    }

    /** Starts the next wave. Returns false if it cannot start. */
    public boolean startNextWave() {
        if (isLost() || wave >= TOTAL_WAVES || getOugirsLeft() > 0) {
            return false;
        }
        wave++;
        toSpawn = WAVE_TYPES[wave - 1].length;
        return true;
    }

    /** The next Ougir of the wave rises in a lane. Its type comes from the wave plan. */
    public boolean spawnOugir(int lane) {
        if (isLost() || toSpawn <= 0 || lane < 0 || lane >= LANES || typeInLane[lane] != null) {
            return false;
        }
        OugirType[] plan = WAVE_TYPES[wave - 1];
        OugirType type = plan[plan.length - toSpawn];
        typeInLane[lane] = type;
        hitsLeft[lane] = type.getHits();
        toSpawn--;
        return true;
    }

    public void moveLeft() {
        if (guardianLane > 0) {
            guardianLane--;
        }
    }

    public void moveRight() {
        if (guardianLane < LANES - 1) {
            guardianLane++;
        }
    }

    /** The guardian attacks the Ougir in his lane. */
    public AttackResult attack() {
        if (isLost() || typeInLane[guardianLane] == null) {
            return AttackResult.MISS;
        }
        hitsLeft[guardianLane]--;
        if (hitsLeft[guardianLane] > 0) {
            return AttackResult.HIT;
        }
        typeInLane[guardianLane] = null;
        defeatedTotal++;
        return AttackResult.DEFEATED;
    }

    /** The screen's clock says this Ougir was not defeated in time. */
    public void ougirEscaped(int lane) {
        if (!isLost() && lane >= 0 && lane < LANES && typeInLane[lane] != null) {
            pondHealth = Math.max(0, pondHealth - typeInLane[lane].getDamage());
            typeInLane[lane] = null;
        }
    }

    /** Ougirs still to come plus Ougirs in the pond right now. */
    public int getOugirsLeft() {
        int active = 0;
        for (OugirType type : typeInLane) {
            if (type != null) {
                active++;
            }
        }
        return toSpawn + active;
    }

    public boolean isWaveCleared() { return wave > 0 && getOugirsLeft() == 0 && !isLost(); }
    public boolean isWon() { return wave == TOTAL_WAVES && getOugirsLeft() == 0 && !isLost(); }
    public boolean isLost() { return pondHealth <= 0; }

    public boolean isOugirInLane(int lane) { return typeInLane[lane] != null; }
    public OugirType getType(int lane) { return typeInLane[lane]; }
    public int getHitsLeft(int lane) { return hitsLeft[lane]; }
    public int getGuardianLane() { return guardianLane; }
    public int getPondHealth() { return pondHealth; }
    public int getWave() { return wave; }
    public int getDefeatedTotal() { return defeatedTotal; }
}