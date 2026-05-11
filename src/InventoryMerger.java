import java.io.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;

public class InventoryMerger {

    public static List<Path> listInventoryFiles(Path dataDir) throws IOException {
        List<Path> files = new ArrayList<>();
        if (!Files.exists(dataDir)) {
            return files;
        }
        // Simple directory scan without streams for readability.
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dataDir, "*.txt")) {
            for (Path path : stream) {
                String name = path.getFileName().toString();
                if (!name.equalsIgnoreCase(AppConfig.MERGED_FILE_NAME)) {
                    files.add(path);
                }
            }
        }
        return files;
    }

    public static InventoryStats computeStatsFromFile(Path file) throws IOException {
        List<Product> products = readProducts(file);
        return computeStatsFromProducts(products, "Inventory file is empty.");
    }

    private static InventoryStats computeStatsFromProducts(List<Product> products, String emptyMessage) throws IOException {
        if (products.isEmpty()) {
            throw new IOException(emptyMessage);
        }

        double sum = 0.0;
        Product maxProduct = products.get(0);
        Product minProduct = products.get(0);

        for (Product product : products) {
            sum += product.price;
            if (product.price > maxProduct.price) {
                maxProduct = product;
            }
            if (product.price < minProduct.price) {
                minProduct = product;
            }
        }

        double average = sum / products.size();
        return new InventoryStats(average, maxProduct, minProduct);
    }

    private static List<Product> readProducts(Path file) throws IOException {
        List<Product> products = new ArrayList<>();
        if (!Files.exists(file)) {
            return products;
        }

        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            products.add(Product.parse(trimmed));
        }
        return products;
    }
}
