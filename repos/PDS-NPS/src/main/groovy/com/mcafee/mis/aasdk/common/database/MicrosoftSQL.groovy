package com.mcafee.mis.aasdk.common.database

import com.mcafee.mis.aasdk.common.Logger

import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import java.sql.Statement


class MicrosoftSQL extends Database {
    private int port = 1433
    private String connectionString = null
    private Connection theConnection = null

    MicrosoftSQL(Logger log, String fqdnOrIp, String db, String user, String pass, int port = 1433) {
        super(log, fqdnOrIp, db, user, pass)
        this.port = port
        this.connectionString = "jdbc:sqlserver://;serverName=${this.fqdnOrIp};port=${this.port};databaseName=${this.databaseName};user=${this.username};password=${this.password}"
    }

    boolean connect() {
        // Establish the connection.
        Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver")
        if(null == theConnection || !theConnection.isValid(3)) {
            try {
                theConnection = DriverManager.getConnection(this.connectionString)
            } catch(Exception ex) {
                if(ex.toString().toLowerCase().contains("verify the connection properties")) {
                    m_log.Error("Exception in MicrosoftSQL.connect(): Ensure you're connecting with a fully-qualified name or IP address.")
                } else {
                    m_log.Error("Exception in MicrosoftSQL.connect(): ${ex})")
                }
                return false
            }
        }
        return theConnection.isValid(3)
    }

    int executeUpdate(String sqlString) {
        Statement theStmt
        int toReturn = -1

        if(this.connect()) {
            try {
                theStmt = theConnection.createStatement()
                toReturn = theStmt.executeUpdate(sqlString)
                m_log.Debug("Statement changed ${toReturn} rows")
            } catch(Exception ex) {
                // Handle any errors that may have occurred.
                m_log.Error("Exception in MicrosoftSQL.executeUpdate(): ${ex}")
            } finally {
                if (theStmt != null) try { theStmt.close() } catch(Exception e) {}
                if (theConnection != null) try { theConnection.close() } catch(Exception e) {}
            }
        } else {
            m_log.Error("We are not connected... cannot executeUpdate")
        }

        return toReturn
    }

    HashMap executeQuery(String sqlString, String columnNameKey = null) {
        Statement theStmt
        HashMap toReturn = null
        ResultSet myResSet = null

        if(this.connect()) {
            try {
                theStmt = theConnection.createStatement()
                boolean hasResults = theStmt.execute(sqlString)
                if(hasResults) {
                    myResSet = theStmt.getResultSet()
                } else {
                    if(-1 == theStmt.getUpdateCount()) {
                        m_log.Debug("Statement returned no results")
                    } else {
                        m_log.Debug("UpdateCount: ${theStmt.getUpdateCount()}")
                    }
                }
                if(null != myResSet) {
                    toReturn = this.generateHashMap(myResSet, columnNameKey)
                }
            } catch(Exception ex) {
                // Handle any errors that may have occurred.
                m_log.Error("Exception in MicrosoftSQL.executeQuery(): ${ex}")
            } finally {
                if (theStmt != null) try { theStmt.close() } catch(Exception e) {}
                if (theConnection != null) try { theConnection.close() } catch(Exception e) {}
            }
        } else {
            m_log.Error("We are not connected... cannot executeQuery")
        }

        return toReturn
    }
}
