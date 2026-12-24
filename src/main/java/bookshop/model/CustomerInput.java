package bookshop.model;

/** Checked values for adding or changing a customer. The phone is empty or in the stored form of {@link Phone}. */
public record CustomerInput(String name, String phone, String notes) {

    public CustomerInput {
        if (name.isBlank()) {
            throw new ValidationException("name", "Name is required.");
        }
        name = name.strip();
        phone = Phone.requireStored(phone.strip());
    }
}
