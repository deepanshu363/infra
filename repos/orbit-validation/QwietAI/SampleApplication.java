// Filename: SampleApplication.java

/**
 * This is a sample Java class designed to be used for static analysis scans,
 * such as with QwietAI. It includes various common programming constructs
 * to provide a diverse set of code for analysis.
 */
public class SampleApplication {

    private String userName;
    private int userAge;
    private static final String APP_VERSION = "1.0.0";

    /**
     * Constructor for the SampleApplication class.
     * @param name The name of the user.
     * @param age The age of the user.
     */
    public SampleApplication(String name, int age) {
        this.userName = name;
        this.userAge = age;
        System.out.println("SampleApplication initialized for: " + name);
    }

    /**
     * Prints a greeting message to the console.
     * @param message A custom message to include in the greeting.
     */
    public void greetUser(String message) {
        System.out.println("Hello, " + userName + "! " + message);
    }

    /**
     * Calculates the square of a given number.
     * This method includes a simple loop and conditional logic.
     * @param number The input number.
     * @return The square of the number.
     */
    public int calculateSquare(int number) {
        int result = 0;
        for (int i = 0; i < number; i++) {
            result += number; // Simple multiplication by repeated addition
        }
        if (number < 0) {
            System.out.println("Warning: Calculating square of a negative number.");
        }
        return result;
    }

    /**
     * Demonstrates a potential (but harmless in this context) sensitive data handling.
     * In a real application, this might be a security vulnerability if not handled properly.
     * @param password A placeholder for a password string.
     */
    public void processSensitiveData(String password) {
        // In a real application, this would involve hashing, encryption, etc.
        // For demonstration, we just print it (which is bad practice in production!).
        System.out.println("Processing sensitive data (password): " + password.hashCode()); // Hashing for demo
    }

    /**
     * Main method to demonstrate the usage of the SampleApplication class.
     * @param args Command line arguments (not used in this example).
     */
    public static void main(String[] args) {
        SampleApplication app = new SampleApplication("Alice", 30);
        app.greetUser("Welcome to the sample app!");

        int num = 5;
        int squaredNum = app.calculateSquare(num);
        System.out.println("The square of " + num + " is: " + squaredNum);

        app.processSensitiveData("MySecretPassword123!");

        System.out.println("Application Version: " + APP_VERSION);
    }
}
