/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Datos;
import com.microsoft.sqlserver.jdbc.SQLServerException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import javax.swing.JOptionPane;

/**
 *
 * @author jhan8
 */
public class Conexion {

    public Conexion() {
    }
    
    
    
    public static Connection getConexion() throws SQLException {
        String cadenaConexion = "jdbc:sqlserver://localhost:1433;" +
                "database=sistema_reservas_vuelos;" + 
                "user=sa;" +
                "password=200610;" +
                "encrypt=true;" +
                "trustServerCertificate=true;";

        try {
            Connection con = DriverManager.getConnection(cadenaConexion);
            return con;
        } catch (SQLServerException ex) {
            JOptionPane.showMessageDialog(null, ex.toString());
            return null;
        }
    }
    
    
}
