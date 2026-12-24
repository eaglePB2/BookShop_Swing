package bookshop.model;

/** A logged-in staff member. The password hash never leaves the db package. */
public record Staff(int id, String username) {
}
