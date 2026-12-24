package bookshop.model;

/** A book category. Prints as its name so it can sit in a combo box. */
public record Category(int id, String name) {

    @Override
    public String toString() {
        return name;
    }
}
