package sample.login;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import sample.service.MedicineService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class AuthService {

    private static final int SALT_LENGTH = 16;
    private static final int HASH_LENGTH_BITS = 256;
    private static final int ITERATIONS = 120_000;
    public static final int DEFAULT_LOW_STOCK_THRESHOLD = 10;
    private static final String LEGACY_PHARMACY_NAME = "FCI PHARMA CARE";

    private final Path usersFile = Paths.get("Data", "users.txt");
    private final SecureRandom secureRandom = new SecureRandom();

//    public UserAccount register(
//            String pharmacyName,
//            String username,
//            String password
//    ) throws IOException, GeneralSecurityException {
//        String normalizedPharmacyName = pharmacyName.trim();
//        String normalizedUsername = username.trim();
//
//        if (normalizedPharmacyName.isEmpty()
//                || normalizedUsername.isEmpty()
//                || usernameExists(normalizedUsername)) {
//            return null;
//        }
//
//        byte[] salt = newSalt();
//        byte[] passwordHash = hashPassword(password, salt);
//        String record = serialize(
//                normalizedUsername,
//                normalizedPharmacyName,
//                DEFAULT_LOW_STOCK_THRESHOLD,
//                salt,
//                passwordHash
//        );
//
//        ensureParentDirectory();
//        Files.write(
//                usersFile,
//                record.getBytes(StandardCharsets.UTF_8),
//                StandardOpenOption.CREATE,
//                StandardOpenOption.APPEND
//        );
//        return new UserAccount(
//                normalizedUsername,
//                normalizedPharmacyName,
//                DEFAULT_LOW_STOCK_THRESHOLD
//        );
//    }
// Creates a user account and stores its password salt and hash in the database.
public UserAccount register(
        String pharmacyName,
        String username,
        String password
) throws IOException, GeneralSecurityException {

    String normalizedPharmacyName = pharmacyName.trim();
    String normalizedUsername = username.trim();

    if (normalizedPharmacyName.isEmpty()
            || normalizedUsername.isEmpty()
            || usernameExists(normalizedUsername)) {
        return null;
    }

    byte[] salt = newSalt();
    byte[] passwordHash = hashPassword(password, salt);

    String sql = "INSERT INTO users "
            + "(pharmacyName, username, low_stock_threshold, password_salt, password_hash) "
            + "VALUES (?, ?, ?, ?, ?)";

    try (Connection connection = MedicineService.openConnection();
         PreparedStatement statement = connection.prepareStatement(sql)) {

        statement.setString(1, normalizedPharmacyName);
        statement.setString(2, normalizedUsername);
        statement.setInt(3, DEFAULT_LOW_STOCK_THRESHOLD);
        statement.setString(4, encode(salt));
        statement.setString(5, encode(passwordHash));

        statement.executeUpdate();

    } catch (SQLException e) {
        throw new IOException("Could not register user in the database.", e);
    }

    return new UserAccount(
            normalizedUsername,
            normalizedPharmacyName,
            DEFAULT_LOW_STOCK_THRESHOLD
    );
}
//    public UserAccount authenticate(String username, String password)
//            throws IOException, GeneralSecurityException {
//        String normalizedUsername = username.trim();
//        if (normalizedUsername.isEmpty() || password.isEmpty() || !Files.exists(usersFile)) {
//            return null;
//        }
//
//        for (String line : Files.readAllLines(usersFile, StandardCharsets.UTF_8)) {
//            UserRecord record = parseRecord(line);
//            if (record == null || !record.username.equalsIgnoreCase(normalizedUsername)) {
//                continue;
//            }
//
//            byte[] passwordHash = hashPassword(password, record.salt);
//            if (MessageDigest.isEqual(record.passwordHash, passwordHash)) {
//                return new UserAccount(
//                        record.username,
//                        record.pharmacyName,
//                        record.lowStockThreshold
//                );
//            }
//            return null;
//        }
//        return null;
//    }
// Verifies the supplied credentials against the account stored in the database.
public UserAccount authenticate(String username, String password)
        throws IOException, GeneralSecurityException {

    String normalizedUsername = username.trim();

    if (normalizedUsername.isEmpty() || password.isEmpty()) {
        return null;
    }

    String sql = "SELECT username, pharmacyName, low_stock_threshold, "
            + "password_salt, password_hash "
            + "FROM users WHERE username = ? LIMIT 1";

    try (Connection connection = MedicineService.openConnection();
         PreparedStatement statement = connection.prepareStatement(sql)) {

        statement.setString(1, normalizedUsername);

        try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
                return null;
            }

            String saltText = result.getString("password_salt");
            String hashText = result.getString("password_hash");

            // يتجاهل الحسابات القديمة التي لا تحتوي على salt وhash.
            if (saltText == null || hashText == null) {
                return null;
            }

            try {
                byte[] salt = decode(saltText);
                byte[] storedHash = decode(hashText);
                byte[] enteredHash = hashPassword(password, salt);

                if (!MessageDigest.isEqual(storedHash, enteredHash)) {
                    return null;
                }

                return new UserAccount(
                        result.getString("username"),
                        result.getString("pharmacyName"),
                        result.getInt("low_stock_threshold")
                );

            } catch (IllegalArgumentException e) {
                return null;
            }
        }

    } catch (SQLException e) {
        throw new IOException("Could not authenticate from the database.", e);
    }
}

//    public UpdateStatus updateAccount(
//            UserAccount account,
//            String currentPassword,
//            String pharmacyName,
//            String username,
//            int lowStockThreshold,
//            String newPassword
//    ) throws IOException, GeneralSecurityException {
//        if (!Files.exists(usersFile)) {
//            return UpdateStatus.ACCOUNT_NOT_FOUND;
//        }
//
//        String normalizedPharmacyName = pharmacyName.trim();
//        String normalizedUsername = username.trim();
//        if (normalizedPharmacyName.isEmpty() || normalizedUsername.isEmpty()
//                || lowStockThreshold < 0 || lowStockThreshold > 1_000_000) {
//            return UpdateStatus.INVALID_DETAILS;
//        }
//
//        List<String> lines = Files.readAllLines(usersFile, StandardCharsets.UTF_8);
//        int accountLine = -1;
//        UserRecord currentRecord = null;
//        for (int i = 0; i < lines.size(); i++) {
//            UserRecord record = parseRecord(lines.get(i));
//            if (record != null && record.username.equalsIgnoreCase(account.getUsername())) {
//                accountLine = i;
//                currentRecord = record;
//                break;
//            }
//        }
//
//        if (currentRecord == null) {
//            return UpdateStatus.ACCOUNT_NOT_FOUND;
//        }
//
//        byte[] currentHash = hashPassword(currentPassword, currentRecord.salt);
//        if (!MessageDigest.isEqual(currentRecord.passwordHash, currentHash)) {
//            return UpdateStatus.INVALID_CREDENTIALS;
//        }
//
//        for (int i = 0; i < lines.size(); i++) {
//            if (i == accountLine) {
//                continue;
//            }
//            UserRecord other = parseRecord(lines.get(i));
//            if (other != null && other.username.equalsIgnoreCase(normalizedUsername)) {
//                return UpdateStatus.USERNAME_TAKEN;
//            }
//        }
//
//        byte[] salt = currentRecord.salt;
//        byte[] passwordHash = currentRecord.passwordHash;
//        if (!newPassword.isEmpty()) {
//            salt = newSalt();
//            passwordHash = hashPassword(newPassword, salt);
//        }
//
//        lines.set(
//                accountLine,
//                serialize(
//                        normalizedUsername,
//                        normalizedPharmacyName,
//                        lowStockThreshold,
//                        salt,
//                        passwordHash
//                )
//        );
//        replaceUsersFile(lines);
//        return UpdateStatus.UPDATED;
//    }
// Validates the current password, then updates the account details in the database.
public UpdateStatus updateAccount(
        UserAccount account,
        String currentPassword,
        String pharmacyName,
        String username,
        int lowStockThreshold,
        String newPassword
) throws IOException, GeneralSecurityException {

    String normalizedPharmacyName = pharmacyName.trim();
    String normalizedUsername = username.trim();

    if (normalizedPharmacyName.isEmpty()
            || normalizedUsername.isEmpty()
            || lowStockThreshold < 0
            || lowStockThreshold > 1_000_000) {
        return UpdateStatus.INVALID_DETAILS;
    }

    String dbUsername;
    String saltText;
    String hashText;

    String selectSql = "SELECT username, password_salt, password_hash "
            + "FROM users WHERE username = ? LIMIT 1";

    try (Connection connection = MedicineService.openConnection();
         PreparedStatement statement = connection.prepareStatement(selectSql)) {

        statement.setString(1, account.getUsername());

        try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
                return UpdateStatus.ACCOUNT_NOT_FOUND;
            }

            dbUsername = result.getString("username");
            saltText = result.getString("password_salt");
            hashText = result.getString("password_hash");
        }

    } catch (SQLException e) {
        throw new IOException("Could not read the account from the database.", e);
    }

    if (saltText == null || hashText == null) {
        return UpdateStatus.INVALID_CREDENTIALS;
    }

    byte[] salt;
    byte[] storedHash;

    try {
        salt = decode(saltText);
        storedHash = decode(hashText);
    } catch (IllegalArgumentException e) {
        return UpdateStatus.INVALID_CREDENTIALS;
    }

    byte[] enteredHash = hashPassword(currentPassword, salt);

    if (!MessageDigest.isEqual(storedHash, enteredHash)) {
        return UpdateStatus.INVALID_CREDENTIALS;
    }

    if (!dbUsername.equalsIgnoreCase(normalizedUsername)
            && usernameExists(normalizedUsername)) {
        return UpdateStatus.USERNAME_TAKEN;
    }

    if (!newPassword.isEmpty()) {
        salt = newSalt();
        storedHash = hashPassword(newPassword, salt);
    }

    String updateSql = "UPDATE users "
            + "SET pharmacyName = ?, username = ?, low_stock_threshold = ?, "
            + "password_salt = ?, password_hash = ? "
            + "WHERE username = ?";

    try (Connection connection = MedicineService.openConnection();
         PreparedStatement statement = connection.prepareStatement(updateSql)) {

        statement.setString(1, normalizedPharmacyName);
        statement.setString(2, normalizedUsername);
        statement.setInt(3, lowStockThreshold);
        statement.setString(4, encode(salt));
        statement.setString(5, encode(storedHash));
        statement.setString(6, dbUsername);

        statement.executeUpdate();

    } catch (SQLException e) {
        throw new IOException("Could not update the account in the database.", e);
    }

    return UpdateStatus.UPDATED;
}


//    public boolean deleteAccount(UserAccount account, String currentPassword)
//            throws IOException, GeneralSecurityException {
//        if (!Files.exists(usersFile)) {
//            return false;
//        }
//
//        List<String> lines = Files.readAllLines(usersFile, StandardCharsets.UTF_8);
//        List<String> remainingLines = new ArrayList<>();
//        boolean deleted = false;
//
//        for (String line : lines) {
//            UserRecord record = parseRecord(line);
//            if (!deleted && record != null
//                    && record.username.equalsIgnoreCase(account.getUsername())) {
//                byte[] currentHash = hashPassword(currentPassword, record.salt);
//                if (!MessageDigest.isEqual(record.passwordHash, currentHash)) {
//                    return false;
//                }
//                deleted = true;
//            } else {
//                remainingLines.add(line);
//            }
//        }
//
//        if (deleted) {
//            replaceUsersFile(remainingLines);
//        }
//        return deleted;
//    }

    // Deletes the account only after verifying its current password.
    public boolean deleteAccount(
            UserAccount account,
            String currentPassword
    ) throws IOException, GeneralSecurityException {

        String saltText;
        String hashText;

        String selectSql = "SELECT password_salt, password_hash "
                + "FROM users WHERE username = ? LIMIT 1";

        try (Connection connection = MedicineService.openConnection();
             PreparedStatement statement = connection.prepareStatement(selectSql)) {

            statement.setString(1, account.getUsername());

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return false;
                }

                saltText = result.getString("password_salt");
                hashText = result.getString("password_hash");
            }

        } catch (SQLException e) {
            throw new IOException("Could not read the account from the database.", e);
        }

        if (saltText == null || hashText == null) {
            return false;
        }

        byte[] salt;
        byte[] storedHash;

        try {
            salt = decode(saltText);
            storedHash = decode(hashText);
        } catch (IllegalArgumentException e) {
            return false;
        }

        byte[] enteredHash = hashPassword(currentPassword, salt);

        if (!MessageDigest.isEqual(storedHash, enteredHash)) {
            return false;
        }

        String deleteSql = "DELETE FROM users WHERE username = ?";

        try (Connection connection = MedicineService.openConnection();
             PreparedStatement statement = connection.prepareStatement(deleteSql)) {

            statement.setString(1, account.getUsername());
            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new IOException("Could not delete the account from the database.", e);
        }
    }

//    private boolean usernameExists(String username) throws IOException {
//        if (!Files.exists(usersFile)) {
//            return false;
//        }
//        for (String line : Files.readAllLines(usersFile, StandardCharsets.UTF_8)) {
//            UserRecord record = parseRecord(line);
//            if (record != null && record.username.equalsIgnoreCase(username)) {
//                return true;
//            }
//        }
//        return false;
//    }
    // Checks whether the database already contains the supplied username.
    private boolean usernameExists(String username) throws IOException {
    String sql = "SELECT 1 FROM users WHERE username = ? LIMIT 1";

    try (Connection connection = MedicineService.openConnection();
         PreparedStatement statement = connection.prepareStatement(sql)) {

        statement.setString(1, username);

        try (ResultSet result = statement.executeQuery()) {
            return result.next();
        }

    } catch (SQLException e) {
        throw new IOException("Could not check the username.", e);
    }
}
    private UserRecord parseRecord(String line) {
        String[] parts = line.split(":", -1);
        try {
            if (parts.length == 3) {
                return new UserRecord(
                        decodeString(parts[0]),
                        LEGACY_PHARMACY_NAME,
                        DEFAULT_LOW_STOCK_THRESHOLD,
                        decode(parts[1]),
                        decode(parts[2])
                );
            }
            if (parts.length == 4) {
                return new UserRecord(
                        decodeString(parts[0]),
                        decodeString(parts[1]),
                        DEFAULT_LOW_STOCK_THRESHOLD,
                        decode(parts[2]),
                        decode(parts[3])
                );
            }
            if (parts.length == 5) {
                return new UserRecord(
                        decodeString(parts[0]),
                        decodeString(parts[1]),
                        Integer.parseInt(parts[2]),
                        decode(parts[3]),
                        decode(parts[4])
                );
            }
        } catch (IllegalArgumentException ignored) {
            // Ignore malformed records while keeping other accounts usable.
        }
        return null;
    }

    private String serialize(
            String username,
            String pharmacyName,
            int lowStockThreshold,
            byte[] salt,
            byte[] passwordHash
    ) {
        return encode(username) + ":"
                + encode(pharmacyName) + ":"
                + lowStockThreshold + ":"
                + encode(salt) + ":"
                + encode(passwordHash)
                + System.lineSeparator();
    }

    private void ensureParentDirectory() throws IOException {
        Path parent = usersFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
    }

    private void replaceUsersFile(List<String> lines) throws IOException {
        ensureParentDirectory();
        Path temporaryFile = Files.createTempFile(
                usersFile.getParent(),
                "users-",
                ".tmp"
        );
        try {
            Files.write(
                    temporaryFile,
                    lines,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING
            );
            try {
                Files.move(
                        temporaryFile,
                        usersFile,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                );
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(
                        temporaryFile,
                        usersFile,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }

    private byte[] newSalt() {
        byte[] salt = new byte[SALT_LENGTH];
        secureRandom.nextBytes(salt);
        return salt;
    }

    private byte[] hashPassword(String password, byte[] salt)
            throws GeneralSecurityException {
        PBEKeySpec keySpec = new PBEKeySpec(
                password.toCharArray(),
                salt,
                ITERATIONS,
                HASH_LENGTH_BITS
        );
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(keySpec)
                    .getEncoded();
        } finally {
            keySpec.clearPassword();
        }
    }

    private String encode(String value) {
        return encode(value.getBytes(StandardCharsets.UTF_8));
    }

    private String encode(byte[] value) {
        return Base64.getEncoder().encodeToString(value);
    }

    private String decodeString(String value) {
        return new String(decode(value), StandardCharsets.UTF_8);
    }

    private byte[] decode(String value) {
        return Base64.getDecoder().decode(value);
    }

    public enum UpdateStatus {
        UPDATED,
        USERNAME_TAKEN,
        INVALID_CREDENTIALS,
        INVALID_DETAILS,
        ACCOUNT_NOT_FOUND
    }

    private static class UserRecord {
        private final String username;
        private final String pharmacyName;
        private final int lowStockThreshold;
        private final byte[] salt;
        private final byte[] passwordHash;

        private UserRecord(
                String username,
                String pharmacyName,
                int lowStockThreshold,
                byte[] salt,
                byte[] passwordHash
        ) {
            this.username = username;
            this.pharmacyName = pharmacyName;
            this.lowStockThreshold = lowStockThreshold;
            this.salt = salt;
            this.passwordHash = passwordHash;
        }
    }
}
