package main.java.org.talaria.database.crud;

import main.java.org.talaria.entities.Product;
import main.java.org.talaria.exceptions.DatabaseException;

import java.sql.*;
import java.util.ArrayList;

/**
 * CRUD operations for products.
 *
 * @author Marco Stagi
 */
public class ProductCRUD {
    private final Connection connection;

    /**
     * Constructor for ProductCRUD.
     *
     * @param connection the database connection to use
     */
    public ProductCRUD(Connection connection) {
        this.connection = connection;
    }

    /**
     * Inserts a new product into the database catalog.
     *
     * @param product the product to insert
     * @return true if the product was inserted successfully, false otherwise
     * @throws DatabaseException.DatabaseInsertException if an error occurs during the insertion
     */
    public boolean insertProduct(Product product) throws DatabaseException.DatabaseInsertException {
        String sql = "INSERT INTO product (product.restaurant_id, name, price, timer) VALUES (?, ?, ?, ?)";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            preparedStatement.setInt(1, product.restaurantId);
            preparedStatement.setString(2, product.name);
            preparedStatement.setDouble(3, product.price);
            preparedStatement.setInt(4, product.timer);

            if (preparedStatement.executeUpdate() > 0) {
                try (ResultSet resultSet = preparedStatement.getGeneratedKeys()) {
                    if (resultSet.next())
                        product.id = resultSet.getInt(1);
                }
                return true;
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseInsertException("Error inserting product: " + sqlException.getMessage());
        }
        return false;
    }

    /**
     * Gets a product by its ID.
     *
     * @param id the id of the product to get
     * @return the product with the given id, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Product getProductById(int id) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM product WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, id);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return getProduct(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting product by ID: " + sqlException.getMessage());
        }
        return null;
    }

    /**
     * Gets all products from the global catalog.
     *
     * @return an ArrayList of all active products
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Product> getAllProducts() throws DatabaseException.DatabaseQueryException {
        ArrayList<Product> products = new ArrayList<>();
        String sql = "SELECT * FROM product";

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {

            while (resultSet.next())
                products.add(getProduct(resultSet));
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching products: " + sqlException.getMessage());
        }
        return products;
    }

    /**
     * Gets all products from a specific restaurant.
     *
     * @param restaurantId the id of the restaurant to get products from
     * @return an ArrayList of products from the restaurant
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Product> getProductsByRestaurant(int restaurantId) throws DatabaseException.DatabaseQueryException {
        ArrayList<Product> products = new ArrayList<>();
        String sql = "SELECT * FROM product WHERE restaurant_id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, restaurantId);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                while (resultSet.next())
                    products.add(getProduct(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching products by restaurant id: " + sqlException.getMessage());
        }
        return products;
    }

    /**
     * Updates an existing product in the database.
     *
     * @param product the product to update
     * @return true if the product was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateProduct(Product product) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE product SET name = ?, price = ?, timer = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, product.name);
            preparedStatement.setDouble(2, product.price);
            preparedStatement.setInt(3, product.timer);
            preparedStatement.setInt(4, product.id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error updating product: " + sqlException.getMessage());
        }
    }

    /**
     * Deletes a product from the database logically.
     *
     * @param id the id of the product to delete
     * @return true if the product was deleted successfully, false otherwise
     * @throws DatabaseException.DatabaseDeleteException if an error occurs during the deletion
     */
    public boolean deleteProduct(int id) throws DatabaseException.DatabaseDeleteException {
        String sql = "DELETE FROM product WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseDeleteException("Error deleting on product: " + sqlException.getMessage());
        }
    }

    /**
     * Extracts a product from a ResultSet.
     *
     * @param resultSet the ResultSet to extract from
     * @return the extracted product, or null if no product was found
     * @throws SQLException if an error occurs while extracting the product
     */
    private Product getProduct(ResultSet resultSet) throws SQLException {
        return new Product(
                resultSet.getInt("id"),
                resultSet.getInt("restaurant_id"),
                resultSet.getString("name"),
                resultSet.getDouble("price"),
                resultSet.getInt("timer")
        );
    }
}