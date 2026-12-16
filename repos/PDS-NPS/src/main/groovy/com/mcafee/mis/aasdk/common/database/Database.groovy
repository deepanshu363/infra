package com.mcafee.mis.aasdk.common.database

import com.mcafee.mis.aasdk.common.Logger

import java.sql.ResultSet
import java.sql.ResultSetMetaData

class Database {
    protected Logger m_log
    protected String fqdnOrIp
    protected String databaseName
    protected String username
    protected String password

    Database(Logger log, String fqdnOrIp, String databaseName, String username, String password) {
        this.m_log = log
        this.fqdnOrIp = fqdnOrIp
        this.databaseName = databaseName
        this.username = username
        this.password = password
    }

    HashMap generateHashMap(ResultSet rs, String useThisColumnAsKey = null) {
        String nextRowKey
        HashMap myMap = new HashMap()
        if(null != rs) {
            ResultSetMetaData rsmd = rs.getMetaData()
            while(rs.next()) {
                if(null == useThisColumnAsKey) {
                    nextRowKey = rs.row
                } else {
                    nextRowKey = null
                }
                HashMap oneRow = new HashMap()
                for(int i = 1; i <= rsmd.getColumnCount(); i++) {
                    String columnName = rsmd.getColumnName(i)
                    String columnValue = rs.getString(i)

                    if(null == nextRowKey && null != useThisColumnAsKey && columnName == useThisColumnAsKey) {
                        //m_log.Trace("Setting nextRowKey = ${columnValue}")
                        nextRowKey = columnValue
                    }
                    oneRow[columnName] = columnValue
                }
                //m_log.Trace("nextRowKey = ${nextRowKey}")
                myMap[nextRowKey] = oneRow
            }
        } else {
            m_log.Debug("ResultSet was null")
        }

        //myMap.keySet().each {
        //    m_log.Debug(it + " = " + myMap[it])
        //}

        return myMap
    }
}
