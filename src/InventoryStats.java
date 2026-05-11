public class InventoryStats {
    public final double averagePrice;
    public final Product maxProduct;
    public final Product minProduct;

    // Constructor to initialize the inventory statistics with average price, max product, and min product.
    public InventoryStats(double averagePrice, Product maxProduct, Product minProduct) {
        this.averagePrice = averagePrice;
        this.maxProduct = maxProduct;
        this.minProduct = minProduct;
    }
}
