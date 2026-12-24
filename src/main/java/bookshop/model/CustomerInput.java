package bookshop.model;

/** Checked values for adding or changing a customer. */
public record CustomerInput(String name, String phone, String notes) {

    public CustomerInput {
        if (name.isBlank()) {
            throw new ValidationException("name", "Name is required.");
        }
        name = name.strip();
        phone = phone.strip();
    }
}
