package mpp.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Plain JDBC connection factory.
 * Reads connection settings from jdbc.properties on the classpath.
 *
 * Call JdbcUtils.configure() once at application startup before any repo is used.
 * Then call JdbcUtils.getConnection() inside each repo method.
 *
 * Each call to getConnection() returns a NEW connection.
 * Always close it in a try-with-resources block:
 *
 *   try (Connection conn = JdbcUtils.getConnection()) {
 *       // use conn
 *   }
 */
public class JdbcUtils {

    private static final Logger log = LoggerFactory.getLogger(JdbcUtils.class);

    private static String url;
    private static String username;
    private static String password;
    private static boolean configured = false;

    private JdbcUtils() {}

    /**
     * Load jdbc.properties from the classpath and register the JDBC driver.
     * Must be called once before getConnection().
     */
    public static synchronized void configure() {
        if (configured) {
            log.warn("JdbcUtils already configured — ignoring duplicate call");
            return;
        }
        Properties props = new Properties();
        try (InputStream is = JdbcUtils.class.getClassLoader()
                .getResourceAsStream("jdbc.properties")) {
            if (is == null) {
                throw new RuntimeException("jdbc.properties not found on classpath");
            }
            props.load(is);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load jdbc.properties", e);
        }

        String driver = props.getProperty("jdbc.driver");
        url      = props.getProperty("jdbc.url");
        username = props.getProperty("jdbc.username", "");
        password = props.getProperty("jdbc.password", "");

        try {
            Class.forName(driver);
            log.info("JDBC driver loaded: {}", driver);
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("JDBC driver not found: " + driver, e);
        }

        configured = true;
        log.info("JdbcUtils configured — url={}", url);
    }

    /**
     * Returns a new JDBC connection.
     * Always use in try-with-resources so it is closed automatically.
     *
     * Throws if configure() was not called first.
     */
    public static Connection getConnection() throws SQLException {
        if (!configured) {
            throw new IllegalStateException(
                    "JdbcUtils not configured. Call JdbcUtils.configure() at startup.");
        }
        return DriverManager.getConnection(url, username, password);
    }

    /**
     * Optional — call on application shutdown to deregister the driver cleanly.
     * Not strictly required for exam use.
     */
    public static synchronized void shutdown() {
        configured = false;
        log.info("JdbcUtils shut down");
    }
}
