package main.java.org.talaria.exceptions;

/**
 * Exception thrown when a registration fails.
 */
public class RegisterFailedException extends InvalidDataException {
    public RegisterFailedException(String message) {
        super(message);
    }

    /**
     * Thrown when the registration contains bad characters.
     */
    public static class BadCharacters extends RegisterFailedException {
        public BadCharacters(String allowedCharacters, String field, int minimumLength, int maximumLength) {
            super("Register failed: you can only use " + allowedCharacters + " characters for field '" + field + "'. Length must be between " + minimumLength + " and " + maximumLength);
        }
    }

    /**
     * Thrown when the password contains bad characters.
     */
    public static class BadPassword extends RegisterFailedException {
        public BadPassword() {
            super("Register failed: your password must contain at least one uppercase letter, one lowercase letter and one number. Length must be between 8 and 200 characters");
        }
    }

    /**
     * Thrown when the VAT number is not valid.
     */
    public static class BadVatNumber extends RegisterFailedException {
        public BadVatNumber() {
            super("Register failed: your VAT number must be formed by 'IT' followed by 11 digits");
        }
    }

    /**
     * Thrown when the username already exists.
     */
    public static class UsernameAlreadyExistsException extends RegisterFailedException {
        public UsernameAlreadyExistsException(String username) {
            super("Register failed: username already exists: " + username);
        }
    }

    /**
     * Thrown when the phone number already exists.
     */
    public static class PhoneAlreadyExistsException extends RegisterFailedException {
        public PhoneAlreadyExistsException(String username) {
            super("Register failed: phone already exists: " + username);
        }
    }
}