package main.java.org.talaria.services;

import main.java.org.talaria.database.crud.ProductCRUD;
import main.java.org.talaria.entities.Product;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;

import java.sql.Connection;
import java.util.ArrayList;

/**
 * Service class for managing products.
 *
 * @author Marco Stagi
 */
public class ProductService {
    private final ProductCRUD productCRUD;

    /**
     * Constructor for ProductService.
     *
     * @param connection the database connection to use
     */
    public ProductService(Connection connection) {
        this.productCRUD = new ProductCRUD(connection);
    }

    /**
     * Create a new product.
     *
     * @param restaurantId the restaurant id
     * @param name         the name of the product
     * @param price        the price of the product
     * @param timer        the timer of the product
     * @return true if the product was created successfully, false otherwise
     * @throws DatabaseException if database error occurs
     */
    public boolean createProduct(int restaurantId, String name, double price, int timer) throws DatabaseException, InvalidDataException {
        if (name == null || name.trim().isEmpty())
            throw new InvalidDataException("Product name cannot be empty");

        if (price <= 0)
            throw new InvalidDataException("Price must be greater than zero");

        if (timer <= 0)
            throw new InvalidDataException("Preparation time must be greater than zero");

        Product product = new Product(-1, restaurantId, name, price, timer);
        if (productCRUD.insertProduct(product)) {
            System.out.println("Product '" + name + "' created with ID: " + product.id);
            return true;
        }
        return false;
    }

    /**
     * Remove a product.
     *
     * @param id the id of the product
     * @return true if the product was removed successfully, false otherwise
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public boolean removeProduct(int id) throws DatabaseException, InvalidDataException {
        Product product = productCRUD.getProductById(id);
        if (product == null)
            throw new InvalidDataException("Invalid product ID");

        return productCRUD.deleteProduct(id);
    }

    /**
     * Update a product owned by a specific restaurant.
     *
     * @param restaurantId the owner restaurant id
     * @param productId    the product id
     * @param name         the new product name
     * @param price        the new product price
     * @param timer        the new preparation timer
     * @return true if the product was updated successfully, false otherwise
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if the product does not exist or does not belong to the restaurant
     */
    public boolean updateProduct(int restaurantId, int productId, String name, double price, int timer) throws DatabaseException, InvalidDataException {
        if (name == null || name.trim().isEmpty())
            throw new InvalidDataException("Product name cannot be empty");

        if (price <= 0)
            throw new InvalidDataException("Price must be greater than zero");

        if (timer <= 0)
            throw new InvalidDataException("Preparation time must be greater than zero");

        Product product = productCRUD.getProductById(productId);
        if (product == null)
            throw new InvalidDataException("Invalid product ID");

        if (product.restaurantId != restaurantId)
            throw new InvalidDataException("Product does not belong to this restaurant");

        product.name = name;
        product.price = price;
        product.timer = timer;
        return productCRUD.updateProduct(product);
    }

    /**
     * Remove a product only if it belongs to the provided restaurant.
     *
     * @param restaurantId the owner restaurant id
     * @param productId    the product id
     * @return true if the product was removed successfully, false otherwise
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if the product does not exist or does not belong to the restaurant
     */
    public boolean removeProductByRestaurant(int restaurantId, int productId) throws DatabaseException, InvalidDataException {
        Product product = productCRUD.getProductById(productId);
        if (product == null)
            throw new InvalidDataException("Invalid product ID");

        if (product.restaurantId != restaurantId)
            throw new InvalidDataException("Product does not belong to this restaurant");

        return productCRUD.deleteProduct(productId);
    }

    /**
     * Get product by id.
     *
     * @param id the id of the product
     * @return the product with the given id
     * @throws DatabaseException if database error occurs
     */
    public Product getProductById(int id) throws DatabaseException {
        return productCRUD.getProductById(id);
    }

    /**
     * Get all products by restaurant id.
     *
     * @param restaurantId the id of the restaurant
     * @return an array list of products from the restaurant
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Product> getProductsByRestaurant(int restaurantId) throws DatabaseException {
        return productCRUD.getProductsByRestaurant(restaurantId);
    }

    /**
     * Get all products.
     *
     * @return an array list of all products
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Product> getAllProducts() throws DatabaseException {
        return productCRUD.getAllProducts();
    }
}