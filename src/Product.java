public class Product {
    public final String id;
    public final String name;
    public final double price;

    public Product(String id, String name, double price) {
        this.id = id;
        this.name = name;
        this.price = price;
    }

    public static Product parse(String line) 
    {
        String[] p = line.split(",", 3);

        if (p.length != 3) 
        {
        throw new IllegalArgumentException("Invalid record: " + line);
        }

        String id = p[0].trim();
        String name = p[1].trim();
        double price = Double.parseDouble(p[2].trim());

        return new Product(id, name, price);
    }

    public String toLine() 
    {
    return id + "," + name + "," + price;
    }
}

