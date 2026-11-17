package org.qs.qsutils.database;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class SQLiteManager {

    private Connection connection;

    // =====================================================
    // CONNECT
    // =====================================================
    public void connect() {

        try {

            File folder =
                    new File("plugins/qsutils");

            if (!folder.exists()) {
                folder.mkdirs();
            }

            connection = DriverManager.getConnection(
                    "jdbc:sqlite:plugins/qsutils/data.db"
            );

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // GET CONNECTION (AUTO-RECONNECT)
    // =====================================================
    public Connection getConnection() {

        try {

            if (connection == null || connection.isClosed()) {
                connect();
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return connection;
    }

    // =====================================================
    // DISCONNECT
    // =====================================================
    public void disconnect() {

        try {

            if (connection != null
                    && !connection.isClosed()) {

                connection.close();
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}