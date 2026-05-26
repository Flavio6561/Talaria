package main.java.org.talaria.exceptions;

/**
 * Represents an exception that occurred while interacting with the database.
 *
 * @author Flavio
 */
public class DatabaseException extends Exception {
    public DatabaseException(String message) {
        super(message);
    }

    /**
     * Thrown when an error occurs during database insertion.
     */
    public static class DatabaseInsertException extends DatabaseException {
        public DatabaseInsertException(String message) {
            super("Failed to insert into database: " + message);
        }
    }

    /**
     * Thrown when an error occurs during a database update.
     */
    public static class DatabaseUpdateException extends DatabaseException {
        public DatabaseUpdateException(String message) {
            super("Failed to update database: " + message);
        }
    }

    /**
     * Thrown when an error occurs during database deletion.
     */
    public static class DatabaseDeleteException extends DatabaseException {
        public DatabaseDeleteException(String message) {
            super("Failed to delete from database: " + message);
        }
    }

    /**
     * Thrown when an error occurs during a database query.
     */
    public static class DatabaseQueryException extends DatabaseException {
        public DatabaseQueryException(String message) {
            super("Failed to query database: " + message);
        }
    }
}