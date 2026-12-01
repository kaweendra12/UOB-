package spiritpond.api;

/** One released soul from the Random User service: a name and a homeland. */
public class Soul {
    private final String name;
    private final String country;

    public Soul(String name, String country) {
        this.name = name;
        this.country = country;
    }

    public String getName() { return name; }
    public String getCountry() { return country; }
}