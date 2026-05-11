import java.io.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;

public class InventoryGenerator {
    private static final String[] CATEGORY_FILES = {
        "Electronics.txt",
        "Clothing.txt",
        "Groceries.txt",
        "Books.txt"
    };


    private static final String[] COMMON_PRODUCTS = {
        "Wireless Mouse",
        "USB Cable",
        "Notebook",
        "Water Bottle",
        "Backpack"
    };
    
    //This products generate with ai and are not used in the inventory files, but they are used to generate uniq products for each category.
    // Each category has a unique pool of products to ensure diversity across files while maintaining some common items for realism.
    private static final String[][] CATEGORY_PRODUCTS = {
        {
            "Mechanical Keyboard",
            "Bluetooth Speaker",
            "HDMI Cable",
            "Webcam",
            "Portable SSD",
            "Smart Watch",
            "Noise Canceling Headphones",
            "Laptop Stand",
            "Power Bank",
            "Router",
            "Gaming Mouse",
            "Monitor",
            "Microphone",
            "USB Hub",
            "Graphic Tablet",
            "Charging Dock",
            "Smartphone Case",
            "VR Headset",
            "Smart Bulb",
            "Laser Pointer",
            "WiFi Extender",
            "Ethernet Cable",
            "Surge Protector",
            "Action Camera",
            "Drone",
            "Projector",
            "Keyboard Wrist Rest",
            "Cooling Pad",
            "SD Card",
            "Flash Drive",
            "Car Charger",
            "LED Strip",
            "Fitness Band",
            "Desk Fan",
            "Alarm Clock",
            "Portable Radio",
            "Digital Thermometer",
            "Mini PC",
            "Smart Plug",
            "Wireless Charger",
            "Audio Splitter"
        },
        {
            "T Shirt",
            "Jeans",
            "Hoodie",
            "Jacket",
            "Sneakers",
            "Socks",
            "Cap",
            "Sweater",
            "Shorts",
            "Scarf",
            "Belt",
            "Dress",
            "Skirt",
            "Blazer",
            "Raincoat",
            "Gloves",
            "Beanie",
            "Polo Shirt",
            "Chinos",
            "Sandals",
            "Boots",
            "Leggings",
            "Cardigan",
            "Tank Top",
            "Tracksuit",
            "Swimwear",
            "Tie",
            "Vest",
            "Watch Band",
            "Slippers",
            "Pajama Set",
            "Coat",
            "Denim Jacket",
            "Ankle Socks",
            "Sports Bra",
            "Running Shoes",
            "Windbreaker",
            "Thermal Shirt",
            "Leather Wallet",
            "Umbrella"
        },
        {
            "Olive Oil",
            "Rice",
            "Pasta",
            "Tomato Sauce",
            "Coffee Beans",
            "Tea Bags",
            "Milk",
            "Cheese",
            "Yogurt",
            "Butter",
            "Eggs",
            "Bread",
            "Apples",
            "Bananas",
            "Orange Juice",
            "Cereal",
            "Sugar",
            "Salt",
            "Black Pepper",
            "Flour",
            "Honey",
            "Peanut Butter",
            "Jam",
            "Lentils",
            "Chickpeas",
            "Tuna Can",
            "Frozen Pizza",
            "Chicken Breast",
            "Beef Steak",
            "Green Tea",
            "Sparkling Water",
            "Mineral Water",
            "Dark Chocolate",
            "Cookies",
            "Granola Bar",
            "Nuts Mix",
            "Spaghetti",
            "Oatmeal",
            "Ketchup",
            "Mustard"
        },
        {
            "Java Fundamentals",
            "Data Structures",
            "Algorithms Guide",
            "Operating Systems",
            "Database Design",
            "Computer Networks",
            "Software Engineering",
            "Discrete Math",
            "Linear Algebra",
            "Calculus I",
            "Physics Basics",
            "Artificial Intelligence",
            "Machine Learning",
            "Cyber Security",
            "Web Development",
            "Mobile App Design",
            "Design Patterns",
            "Clean Code",
            "Refactoring",
            "Project Management",
            "Cloud Computing",
            "Distributed Systems",
            "Game Development",
            "Programming in C",
            "Programming in Python",
            "Programming in Java",
            "Statistics 101",
            "Digital Logic",
            "Microprocessors",
            "Compiler Design",
            "Systems Analysis",
            "UX Design",
            "Agile Methods",
            "Business Analytics",
            "Economics Intro",
            "Psychology 101",
            "English Literature",
            "History of Science",
            "Physics II",
            "Networking Lab Manual",
            "Mathematics Workbook"
        }
    };

    //check if inventory file exist if not generate inventory file with personalized and random product data 
   public static void ensureInventoryFiles(Path dataDir) throws IOException {
    Files.createDirectories(dataDir);

    boolean missing = false;
    for (String fileName : CATEGORY_FILES) {
        if (!Files.exists(dataDir.resolve(fileName))) {
            missing = true;
            break;
        }
    }
    if (missing) {
        generateInventoryFiles(dataDir);
    }
}

    // Generate inventory files with personalized and random product data.
    public static void generateInventoryFiles(Path dataDir) throws IOException {
    Files.createDirectories(dataDir);

    long seed = parseStudentSeed(AppConfig.STUDENT_ID); //for long range and reproductibility here long data type used 

    for (int i = 0; i < CATEGORY_FILES.length; i++) {
        String fileName = CATEGORY_FILES[i];
        String category = fileName.substring(0, fileName.indexOf('.'));

        Random random = new Random(seed + i * 10007L);

        List<Product> products = buildProducts(category, i, random);
        writeFile(dataDir.resolve(fileName), products);
    }
}

    // Extract numeric seed from student ID for reproducibility. Non-digit characters are ignored.
    private static long parseStudentSeed(String studentId) {
    StringBuilder digits = new StringBuilder();

    for (int i = 0; i < studentId.length(); i++) {
        char c = studentId.charAt(i);
        if (c >= '0' && c <= '9') {
            digits.append(c);
        }
    }

    if (digits.length() == 0) {
        return 1L;
    }

    try {
        return Long.parseLong(digits.toString());
    } catch (NumberFormatException ex) {
        return digits.toString().hashCode();
    }
}

    // Build a list of products for a given category, ensuring some common products and unique items per category.
    private static List<Product> buildProducts(String category, int categoryIndex, Random random) {
    int targetCount = 30;

    List<Product> products = new ArrayList<>();
    Set<String> usedNames = new HashSet<>();
    int idCounter = 1000 + categoryIndex * 1000;

    String specialName = "StudentID_" + AppConfig.STUDENT_ID + "_" + category;

    products.add(new Product("P" + idCounter++, specialName, 0.01 + categoryIndex));
    usedNames.add(specialName);

    for (String common : COMMON_PRODUCTS) {
        if (products.size() >= targetCount) break;

        double price = 5 + random.nextDouble() * 95;
        products.add(new Product("P" + idCounter++, common, round2(price)));
        usedNames.add(common);
    }

    while (products.size() < targetCount) {
        String name = CATEGORY_PRODUCTS[categoryIndex]
                [random.nextInt(CATEGORY_PRODUCTS[categoryIndex].length)];

        if (!usedNames.add(name)) continue;

        double price = 3 + random.nextDouble() * 120;
        products.add(new Product("P" + idCounter++, name, round2(price)));
    }

    return products;
}

    // Helper to round prices to 2 decimal places for better realism in the inventory files.
    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    // Write the list of products to a file in the specified format.
    private static void writeFile(Path path, List<Product> products) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (Product product : products) {
                writer.write(product.toLine());
                writer.newLine();
            }
        }
    }

    // Main method to generate inventory files when run directly.
    public static void main(String[] args) throws Exception {
        Path dataDir = AppConfig.resolveDataDir();
        generateInventoryFiles(dataDir);
        System.out.println("Generated inventory files in: " + dataDir.toAbsolutePath());
    }
}
