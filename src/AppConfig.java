import java.nio.file.*; // For Path and Files.

public class AppConfig {
    // Used to personalize port, file seed, and verify hash.
    public static final String STUDENT_ID = "22112363";
    public static final String STUDENT_NAME = "Elmar Ramazanov";

    // Inventory folder name (resolved at runtime).
    public static final String DATA_DIR = "data";
    public static final String MERGED_FILE_NAME = "MergedInventory.txt";

    public static Path resolveDataDir() {
        // Prefer project-root /data when running from /src.
        Path cwd = Paths.get("").toAbsolutePath();
        Path direct = cwd.resolve(DATA_DIR);
        if (Files.exists(direct)) {
            return direct;
        }
        Path parent = cwd.getParent();
        if (parent != null) {
            Path parentData = parent.resolve(DATA_DIR);
            if (Files.exists(parentData)) {
                return parentData;
            }
        }
        return direct;
    }

    public static int getDefaultPort() {
        return computeDefaultPort(STUDENT_ID);
    }

    // Default port rule: 5000 + (last 4 digits of ID % 1000).
    public static int computeDefaultPort(String studentId) {
    int last4 = Integer.parseInt(studentId.substring(studentId.length() - 4));
    return 5000 + (last4 % 1000);
}

    // Verify hash rule: (sum of digits) * port % 1000.
    public static int computeVerifyHash(String studentId, int port) {
        int sum = sumDigits(studentId);
        return (sum * port) % 1000;
    }

    // Helper to sum digits in the student ID.
    public static int sumDigits(String studentId) {
    int sum = 0;
    for (char c : studentId.toCharArray()) {
        sum += c - '0';
    }
    return sum;
}
}
