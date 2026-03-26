package pl.ing.graph.mock.model;

public class UserProfile {
    public String id;
    public String email;
    public String displayName;

    public UserProfile() {
    }

    public UserProfile(String id, String email, String displayName) {
        this.id = id;
        this.email = email;
        this.displayName = displayName;
    }
}
