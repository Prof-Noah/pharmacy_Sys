
package sample.service;

import sample.model.Medicine;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
//Functoin to open connection with the database

public class MedicineService {
    // Opens a connection to the local pharmacy database.
    public static Connection openConnection() throws SQLException {
        String url = "jdbc:mysql://localhost:3306/pharmacy_sys";
        String username = "root";
        String password = "@Noah123789000"; //ur password in mysql or postgress etc

        return DriverManager.getConnection(url, username, password);
    }

    private final String filePath =
            "Data/medicines.txt";

    // Shared lock to protect file operations between all threads.
    private static final Object fileLock = new Object();

    // =========================================================
    // LOAD MEDICINES
    // =========================================================

    //    public List<Medicine> loadMedicines() {
//
//        synchronized (fileLock) { // Lock the file while reading data.
//
//            List<Medicine> medicines =
//                    new ArrayList<>();
//
//            try (BufferedReader reader =
//                         new BufferedReader(
//                                 new FileReader(filePath)
//                         )) {
//
//                String line;
//
//                while ((line = reader.readLine()) != null) {
//
//                    String[] parts =
//                            line.split(",");
//
//                    String name =
//                            parts[0];
//
//                    double price =
//                            Double.parseDouble(parts[1]);
//
//                    int quantity =
//                            Integer.parseInt(parts[2]);
//
//                    Medicine medicine =
//                            new Medicine(
//                                    name,
//                                    price,
//                                    quantity
//                            );
//
//                    medicines.add(medicine);
//                }
//
//            } catch (IOException e) {
//
//                e.printStackTrace();
//            }
//
//            return medicines;
//        }
//    }
    // Reads all medicine records from the database.
    public List<Medicine> loadMedicines() {
        synchronized (fileLock) {
            List<Medicine> medicines = new ArrayList<>();
            String sql = "SELECT name, price, quantity FROM medicines";

            try (Connection connection = openConnection();
                 PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {
                    medicines.add(new Medicine(
                            result.getString("name"),
                            result.getDouble("price"),
                            result.getInt("quantity")
                    ));
                }

            } catch (SQLException e) {
                e.printStackTrace();
            }

            return medicines;
        }
    }
    // =========================================================
    // ADD MEDICINE
    // =========================================================

    //    public void addMedicine(
//            Medicine medicine) {
//
//        synchronized (fileLock) { // Lock the file while adding a medicine.
//
//            try (BufferedWriter writer =
//                         new BufferedWriter(
//                                 new FileWriter(
//                                         filePath,
//                                         true
//                                 )
//                         )) {
//
//                writer.write(
//                        medicine.getName()
//                                + ","
//                                + medicine.getPrice()
//                                + ","
//                                + medicine.getQuantity()
//                );
//
//                writer.newLine();
//
//            } catch (IOException e) {
//
//                e.printStackTrace();
//            }
//        }
//    }
    // Inserts a new medicine record into the database.
    public void addMedicine(Medicine medicine) {
        synchronized (fileLock) {
            String sql =
                    "INSERT INTO medicines (name, price, quantity) VALUES (?, ?, ?)";

            try (Connection connection = openConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setString(1, medicine.getName());
                statement.setDouble(2, medicine.getPrice());
                statement.setInt(3, medicine.getQuantity());

                statement.executeUpdate();

            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }
    // =========================================================
    // UPDATE MEDICINE
    // =========================================================

    //    public void updateMedicine(
//            Medicine oldMedicine,
//            Medicine updatedMedicine) {
//
//        synchronized (fileLock) { // Lock the complete read-update-save operation.
//
//            List<Medicine> medicines =
//                    loadMedicines();
//
//            for (int i = 0;
//                 i < medicines.size();
//                 i++) {
//
//                Medicine medicine =
//                        medicines.get(i);
//
//                if (medicine.getName()
//                        .equals(oldMedicine.getName())) {
//
//                    medicines.set(
//                            i,
//                            updatedMedicine
//                    );
//
//                    break;
//                }
//            }
//
//            saveMedicines(medicines);
//        }
//    }
    // Updates the database record that matches the medicine's previous name.
    public void updateMedicine(
            Medicine oldMedicine,
            Medicine updatedMedicine) {

        synchronized (fileLock) {
            String sql =
                    "UPDATE medicines " +
                            "SET name = ?, price = ?, quantity = ? " +
                            "WHERE name = ? LIMIT 1";

            try (Connection connection = openConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setString(1, updatedMedicine.getName());
                statement.setDouble(2, updatedMedicine.getPrice());
                statement.setInt(3, updatedMedicine.getQuantity());
                statement.setString(4, oldMedicine.getName());

                statement.executeUpdate();

            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

// =========================================================
    // SAVE ALL MEDICINES
    // =========================================================

    private void saveMedicines(
            List<Medicine> medicines) {

        try (BufferedWriter writer =
                     new BufferedWriter(
                             new FileWriter(filePath)
                     )) {

            for (Medicine medicine :
                    medicines) {

                writer.write(
                        medicine.getName()
                                + ","
                                + medicine.getPrice()
                                + ","
                                + medicine.getQuantity()
                );

                writer.newLine();
            }

        } catch (IOException e) {

            e.printStackTrace();
        }
    }

    //*********************************************************//
    //DELETE FUNCTION
//*********************************************************//
//    public void deleteMedicine(Medicine medicine) {
//
//        synchronized (fileLock) { // Lock the complete read-delete-save operation.
//
//            List<Medicine> medicines = loadMedicines();
//
//            medicines.removeIf(
//                    item -> item.getName().equals(medicine.getName())
//            );
//
//            saveMedicines(medicines);
//        }
//    }
//}
    // Deletes the database record with the selected medicine name.
    public void deleteMedicine(Medicine medicine) {
        synchronized (fileLock) {
            String sql = "DELETE FROM medicines WHERE name = ?";

            try (Connection connection = openConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setString(1, medicine.getName());
                statement.executeUpdate();

            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }
}
