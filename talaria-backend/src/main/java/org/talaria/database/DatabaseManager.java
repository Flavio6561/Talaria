package main.java.org.talaria.database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Scanner;

/**
 * Initializes the database schema.
 *
 * @author Marco Stagi
 * @author Flavio
 */
public class DatabaseManager {
    private static final String DATABASE_NAME = "talaria";
    private static final String URL = "jdbc:mariadb://localhost:60069/";
    private static final String USER = "talaria";
    private static final String PASSWORD = "";
    private static Connection activeConnection;

    static void main() {
        Scanner scanner = new Scanner(System.in);

        String input;
        do {
            System.out.println("Remember that this will clear / overwrite any existing data in the database");
            System.out.println();
            System.out.println("Database initialization options:");
            System.out.println("1. Create the database and initialize it with no default values");
            System.out.println("2. Create the database and initialize it with default values");
            System.out.println("3. Exit");
            input = scanner.nextLine();
            System.out.println();
        } while (!input.equals("1") && !input.equals("2") && !input.equals("3"));

        if (input.equals("3"))
            System.exit(0);

        fullyInitialize(input.equals("2"));
    }

    /**
     * Connects to the existing database.
     *
     * @return the database connection
     */
    public synchronized static Connection connectToExistingDatabase() throws SQLException {
        if (activeConnection == null || activeConnection.isClosed() || !activeConnection.isValid(2)) {
            System.out.println("Connecting to the database... Current time: " + System.currentTimeMillis());
            activeConnection = DriverManager.getConnection(URL + DATABASE_NAME, USER, PASSWORD);
        }

        return activeConnection;
    }

    /**
     * Creates the database if it doesn't exist and initializes it with the schema from the SQL file.
     */
    private static void fullyInitialize(boolean withDefaultValues) {
        try (Connection connection = DriverManager.getConnection(URL, USER, PASSWORD)) {
            createDatabase(connection);
        } catch (SQLException sqlException) {
            System.err.println("Error creating the database: " + sqlException.getMessage());
            System.exit(1);
        }
        System.out.println();

        try {
            Connection connection = connectToExistingDatabase();
            initializeDatabase(connection, DATABASE_NAME);
            if (withDefaultValues)
                initializeDatabase(connection, DATABASE_NAME + "-extra");
        } catch (SQLException sqlException) {
            System.err.println("Error initializing the database: " + sqlException.getMessage());
            System.exit(1);
        }
    }

    /**
     * Creates the database if it doesn't exist.
     *
     * @param connection the database connection
     */
    private static void createDatabase(Connection connection) {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE IF NOT EXISTS " + DATABASE_NAME);
            System.out.println("Database exists / created successfully");
        } catch (SQLException sqlException) {
            System.err.println("Error creating database: " + sqlException.getMessage());
        }
    }

    /**
     * Initializes the database schema.
     *
     * @param connection the database connection
     */
    private static void initializeDatabase(Connection connection, String databaseName) {
        String filePath = "src/main/resources/database/" + databaseName + ".sql";
        try {
            String sqlScript = Files.readString(Paths.get(filePath));
            String[] queries = sqlScript.split(";");

            System.out.println("Initializing database schema from file: " + filePath);

            try (Statement statement = connection.createStatement()) {
                for (String query : queries)
                    if (!query.trim().isEmpty())
                        statement.execute(query.trim());

                System.out.println("Database schema initialized successfully from file: " + filePath);
            } catch (SQLException sqlException) {
                System.err.println("SQL error during database initialization: " + sqlException.getMessage());
            }
        } catch (IOException ioException) {
            System.err.println("Error reading the SQL file at path '" + filePath + "': " + ioException.getMessage());
        }
    }
}