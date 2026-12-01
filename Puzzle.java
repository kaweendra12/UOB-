package spiritpond.api;

/** One round from the Fish API: a like to the picture and the correct fish count. **/
public class Puzzle {
	private final String imageUrl;
	private final int fish;
	private final int chest;
	
	
	public Puzzle(String imageUrl, int fish, int chest) {
		this.imageUrl = imageUrl;
		this.fish = fish;
		this.chest = chest;
	}
	
	public String getImageUrl() {return imageUrl; }
	public int getFish() {return fish;}
	public int getChest() {return chest;}
}
