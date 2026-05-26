package main.java.org.talaria.services;

import main.java.org.talaria.database.crud.CustomerCRUD;
import main.java.org.talaria.database.crud.RestaurantCRUD;
import main.java.org.talaria.database.crud.RiderCRUD;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.RegisterFailedException;

class MiscService {
    /**
     * Check the validity of the fields and update the phone number.
     *
     * @param username  3-30 characters, only letters and numbers
     * @param password  8-200 characters, one letter, and one number
     * @param firstName 3-30 characters, only letters
     * @param lastName  3-30 characters, only letters
     * @param phone     3-10 digits, with or without spaces
     * @return the phone number with the country code
     * @throws RegisterFailedException if the fields are invalid
     */
    static String checkFieldsAndUpdatePhoneNumber(String username, String password, String firstName, String lastName, String phone) throws RegisterFailedException {
        if (username == null || !username.matches("^[a-zA-Z0-9_]{3,30}$"))
            throw new RegisterFailedException.BadCharacters("a-Z / 0-9", "Username", 3, 30);

        if (firstName == null || !firstName.matches("^[a-zA-Z]{3,30}$"))
            throw new RegisterFailedException.BadCharacters("a-Z", "First name", 3, 30);

        if (lastName == null || !lastName.matches("^[a-zA-Z]{3,30}$"))
            throw new RegisterFailedException.BadCharacters("a-Z", "Last name", 3, 30);

        if (password == null || !password.matches("^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d).{8,200}$"))
            throw new RegisterFailedException.BadPassword();

        if (phone == null || !phone.replace(" ", "").matches("^3\\d{2}\\s?\\d{6,7}$"))
            throw new RegisterFailedException("Invalid phone number");
        phone = "+39" + phone.replace(" ", "");
        return phone;
    }

    /**
     * Check if the phone number is already registered.
     *
     * @param phone          the phone number to check
     * @param customerCRUD   the customer crud
     * @param restaurantCRUD the restaurant crud
     * @param riderCRUD      the rider crud
     * @throws DatabaseException.DatabaseQueryException            if database error occurs
     * @throws RegisterFailedException.PhoneAlreadyExistsException if the phone number is already registered
     */
    static void checkExistingPhoneNumber(String phone, CustomerCRUD customerCRUD, RestaurantCRUD restaurantCRUD, RiderCRUD riderCRUD) throws DatabaseException.DatabaseQueryException, RegisterFailedException.PhoneAlreadyExistsException {
        if (customerCRUD.getCustomerByPhone(phone) != null || restaurantCRUD.getRestaurantByPhone(phone) != null || riderCRUD.getRiderByPhone(phone) != null)
            throw new RegisterFailedException.PhoneAlreadyExistsException(phone);
    }

    /**
     * Check if the username is already registered.
     *
     * @param username     the username to check
     * @param customerCRUD the customer crud
     * @param riderCRUD    the rider crud
     * @throws DatabaseException.DatabaseQueryException               if database error occurs
     * @throws RegisterFailedException.UsernameAlreadyExistsException if the username is already registered
     */
    static void checkExistingUsername(String username, CustomerCRUD customerCRUD, RiderCRUD riderCRUD) throws DatabaseException.DatabaseQueryException, RegisterFailedException.UsernameAlreadyExistsException {
        if (customerCRUD.getCustomer(username) != null || riderCRUD.getRiderByUsername(username) != null)
            throw new RegisterFailedException.UsernameAlreadyExistsException(username);
    }
}