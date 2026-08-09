package models;

public class User {
    private final String userId;
    private final String name;
    private final String email;
    private final String phone;
    private final String passwordHash;

    public User(String userId, String name, String email, String phone, String passwordHash) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.passwordHash = passwordHash;
    }

    public String getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
