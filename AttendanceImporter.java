/*When you create a JAR file, Java doesn't automatically know which class to start.
So we create a manifest file.*/

import java.io.BufferedReader;
import java.io.FileReader;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;


import java.util.HashSet;
import java.util.Set;

public class AttendanceImporter {
    // Database Configuration
    private static final String DB_URL = "jdbc:mysql://localhost:3307/attendance_db";

    private static final String DB_USERNAME = "root";

    private static final String DB_PASSWORD = "root";
    // Main Method
    public static void main(String[] args) {

        System.out.println("======================================");
        System.out.println(" Attendance Import Started");
        System.out.println("======================================");

        try {
            // Connect to MySQL
            Connection connection = DriverManager.getConnection(DB_URL, DB_USERNAME, DB_PASSWORD);

            System.out.println("Database Connected Successfully.");

            // Read Attendance CSV
            readAttendanceFile(connection, "attendance.csv");

            // Close Connection
            connection.close();

            System.out.println();
            System.out.println("Import Completed Successfully.");

        } catch (Exception esd) {
            esd.printStackTrace();
        }
    }
    // Read Attendance CSV File
    public static void readAttendanceFile(Connection connection, String filePath) {
        try {
                // Open attendance.csv file
                BufferedReader reader = new BufferedReader(new FileReader(filePath));
                String line;
                // Date format used in CSV
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("d/M/yyyy");
                // Skip header
                reader.readLine();

                System.out.println();
                System.out.println("Reading Attendance File...");
                System.out.println();

                LocalDate importDate = null;
                // Read every line until end of file
                while ((line = reader.readLine()) != null) {

                    // Ignore empty lines
                    if (line.trim().isEmpty()) {
                        continue;
                    }

                    // Split using ';'
                    String[] data = line.split(";");
                    // Skip invalid rows
                    if (data.length < 4) {
                        System.out.println("Invalid CSV Row : " + line);
                        continue;
                    }
                    // Read values
                    String traineeId = data[0].trim();

                    LocalTime timeIn = LocalTime.parse(data[1].trim());

                    LocalTime timeOut = LocalTime.parse(data[2].trim());

                    LocalDate attendanceDate = LocalDate.parse(data[3].trim(), formatter);

                    // Store the import date
                    importDate = attendanceDate;

                    // Print values
                    System.out.println("---------------------------");
                    System.out.println("Trainee ID      : " + traineeId);
                    System.out.println("Time In         : " + timeIn);
                    System.out.println("Time Out        : " + timeOut);
                    System.out.println("Attendance Date : " + attendanceDate);

                    // Check duplicate attendance
                    if (!attendanceExists(connection, traineeId, attendanceDate)) {
                        saveAttendance(connection, traineeId, timeIn, timeOut, attendanceDate);
                    } else {
                        System.out.println("Duplicate Attendance Found.");
                    }
                    processLeaveLogic(connection, traineeId, attendanceDate, timeIn, timeOut);

                }
                reader.close();
                // After reading all rows
                if (importDate != null) {
                    processFullLeave(connection, importDate);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    // Save Attendance
    public static void saveAttendance(Connection connection, String traineeId, LocalTime timeIn, LocalTime timeOut, LocalDate attendanceDate) {

        try {
            String sql = "INSERT INTO attendance(trainee_id,time_in,time_out,attendance_date) VALUES(?,?,?,?)";
            PreparedStatement ps = connection.prepareStatement(sql);

            ps.setString(1, traineeId);

            ps.setTime(2, java.sql.Time.valueOf(timeIn));

            ps.setTime(3, java.sql.Time.valueOf(timeOut));

            ps.setDate(4, java.sql.Date.valueOf(attendanceDate));

            ps.executeUpdate();
            System.out.println("Attendance Saved.");
        }
        catch (Exception e) {
            e.printStackTrace();
        }

    }
// Process Leave Logic
    public static void processLeaveLogic(Connection connection, String traineeId, LocalDate attendanceDate, LocalTime timeIn, LocalTime timeOut) {

        try {
            // Calculate Worked Minutes
            long workedMinutes = Duration.between(timeIn, timeOut).toMinutes();  // 525

            System.out.println("Worked Minutes : " + workedMinutes);

            String leaveType = "";
            // Decide Leave Type
            if (workedMinutes < 120)
                leaveType = "SHORT_LEAVE";
            else if (workedMinutes >= 120 && workedMinutes < 240)
                leaveType = "HALF_LEAVE";
            else {
                System.out.println("No Leave.");
                return;
            }

            // Check Duplicate Leave
            String checkLeaveSql = "SELECT COUNT(*) FROM trainee_leave WHERE trainee_id=? AND leave_date=?";

            PreparedStatement checkPs = connection.prepareStatement(checkLeaveSql);

            checkPs.setString(1, traineeId);

            checkPs.setDate(2, java.sql.Date.valueOf(attendanceDate));

            ResultSet rs = checkPs.executeQuery();

            if (rs.next()) {

                if (rs.getInt(1) > 0) {

                    System.out.println("Leave Already Exists.");

                    return;

                }

            }
            // Save Leave
            String insertLeaveSql = "INSERT INTO trainee_leave(trainee_id,leave_date,leave_type) VALUES(?,?,?)";

            PreparedStatement insertPs = connection.prepareStatement(insertLeaveSql);

            insertPs.setString(1, traineeId);

            insertPs.setDate(2, java.sql.Date.valueOf(attendanceDate));

            insertPs.setString(3, leaveType);

            insertPs.executeUpdate();

            System.out.println(leaveType + " Saved.");

        }

        catch (Exception e) {

            e.printStackTrace();

        }

    }
// Process Full Leave
    public static void processFullLeave(Connection connection, LocalDate attendanceDate) {

        try {
            String traineeSql = "SELECT trainee_id FROM trainee";

            PreparedStatement traineePs = connection.prepareStatement(traineeSql);

            ResultSet traineeRs = traineePs.executeQuery(); //////////////////////

            while (traineeRs.next()) {

                String traineeId = traineeRs.getString("trainee_id");

                // Check Attendance
                String attendanceSql = "SELECT COUNT(*) FROM attendance WHERE trainee_id=? AND attendance_date=?";

                PreparedStatement attendancePs = connection.prepareStatement(attendanceSql);

                attendancePs.setString(1, traineeId);

                attendancePs.setDate(2, java.sql.Date.valueOf(attendanceDate));

                ResultSet attendanceRs = attendancePs.executeQuery();

                attendanceRs.next();

                int attendanceCount =
                        attendanceRs.getInt(1);

                if (attendanceCount == 0) {

                    // Check Duplicate Leave
                    String leaveSql =
                            "SELECT COUNT(*) FROM trainee_leave WHERE trainee_id=? AND leave_date=?";

                    PreparedStatement leavePs = connection.prepareStatement(leaveSql);

                    leavePs.setString(1, traineeId);

                    leavePs.setDate(2, java.sql.Date.valueOf(attendanceDate));

                    ResultSet leaveRs = leavePs.executeQuery();

                    leaveRs.next();

                    int leaveCount = leaveRs.getInt(1);

                    if (leaveCount == 0) {

                        String insertSql = "INSERT INTO trainee_leave(trainee_id,leave_date,leave_type) VALUES(?,?,?)";

                        PreparedStatement insertPs =
                                connection.prepareStatement(insertSql);

                        insertPs.setString(1, traineeId);

                        insertPs.setDate(2, java.sql.Date.valueOf(attendanceDate));

                        insertPs.setString(3, "FULL_LEAVE");

                        insertPs.executeUpdate();

                        System.out.println(traineeId + " -> FULL_LEAVE");
                    }
                }
            }
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }
    // Check Duplicate Attendance
    public static boolean attendanceExists(Connection connection, String traineeId, LocalDate attendanceDate) {
        try {

            String sql = "SELECT COUNT(*) FROM attendance WHERE trainee_id=? AND attendance_date=?";

            PreparedStatement ps = connection.prepareStatement(sql);
            ps.setString(1, traineeId);
            ps.setDate(2, java.sql.Date.valueOf(attendanceDate));
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {

                return rs.getInt(1) > 0;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }
}
