__copyright__ = "Copyright 2020, McAfee"
__author__ = "shravan_bommu@mcafee.com"

import pypyodbc
from utils.logger import Log


class DataBase:
    """
         A class that will provide all functionality related to Database. We use Python pypyodbc library for MSSQL.
        """
    def __init__(self, db_type, server, dbname, username, password):
        """
        Args:
            db_type(str): Example mssql,Mysql
            server(str): DB Server to connect
            dbname(str): Database name
            username(str): username to use make connection
            password(str): password to use make connection
        """
        Log.info("-- DataBase --")
        self.db_type = db_type
        self.server = server
        self.dbname = dbname
        self.username = username
        self.password = password
        self.connection = self.get_db_connection()
        self.get_db_connection()

    def get_db_connection(self):
        """
        Make DB connection with inputs
        Returns:
            Connection(obj)
        """
        Log.info("-- get_db_connection() --")
        if self.db_type.lower() == "mssql":
            return pypyodbc.connect("DRIVER={SQL Server};""SERVER=" + self.server + ";""DATABASE=" +
                                    self.dbname + ";""UID=" + self.username + ";""PWD=" + self.password + ";")

    def execute_query(self, query):
        """
        Send Query to the DB and return response obj.
        Args:
            query(str): Query to db

        Returns:
            Results(obj)

        """
        Log.info("-- execute_query --")
        if self.db_type.lower() == "mssql":
            if self.connection.connected:
                cursor = self.connection.cursor()
            cursor.execute(query)
            return cursor

    def commit(self):
        self.connection.commit()

    def close(self):
        """
        Close
        Returns:
            None
        """
        Log.info("-- close --")
        if self.connection.connected:
            self.connection.close()
