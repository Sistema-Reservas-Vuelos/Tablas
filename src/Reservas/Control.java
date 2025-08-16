/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Reservas;
import Datos.Conexion;
import java.sql.*;                 // <-- IMPORTA ResultSet, PreparedStatement, Timestamp, etc.
import java.time.LocalDate;
import java.util.Scanner;
/**
 *
 * @author jhan8
 */
public class Control {
    private final Connection conn;
    private final Scanner in = new Scanner(System.in);

    public Control() throws SQLException {
        conn = Conexion.getConexion();
        if (conn == null) {
            throw new IllegalStateException("No se pudo obtener conexión a la base de datos.");
        }
    }

    public static void main(String[] args) throws SQLException {
        Control app = new Control();
        int op;
        do {
            app.menu();
            String line = app.in.nextLine().trim();
            op = line.isEmpty() ? 0 : Integer.parseInt(line);
            switch (op) {
                case 1 -> app.mostrarVuelos();     // Lista TODOS los vuelos
                case 2 -> app.registrarReserva();  // Crea reserva usando tu SP
                case 3 -> app.registrarPasajero(); // Inserta pasajero con columnas reales
                case 4 -> System.out.println("Saliendo...");
                default -> System.out.println("Opción inválida.");
            }
        } while (op != 4);

        try { app.conn.close(); } catch (Exception ignore) {}
    }

    void menu() {
        System.out.println("\n===== SISTEMA DE RESERVAS DE VUELOS =====");
        System.out.println("1. Listar vuelos (todos)");
        System.out.println("2. Crear reserva");
        System.out.println("3. Registrar pasajero");
        System.out.println("4. Salir");
        System.out.print("Seleccione una opción: ");
    }

    // 1) Mostrar TODOS los vuelos + asientos disponibles (solo libres de reservas Confirmadas)
    void mostrarVuelos() {
        String sql =
            "SELECT v.id_vuelo, v.numero_vuelo, v.origen, v.destino, v.fecha_salida, v.hora_salida,\n" +
            "       (SELECT COUNT(*)\n" +
            "          FROM Asiento a\n" +
            "          LEFT JOIN Reserva r\n" +
            "                 ON r.id_asiento = a.id_asiento\n" +
            "                AND r.id_vuelo   = a.id_vuelo\n" +
            "                AND r.estado     = 'Confirmada'\n" +
            "         WHERE a.id_vuelo = v.id_vuelo\n" +
            "           AND r.id_reserva IS NULL) AS asientos_disponibles\n" +
            "  FROM Vuelo v\n" +
            " ORDER BY v.fecha_salida, v.numero_vuelo;";

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            boolean hay = false;
            System.out.println("\nID | Nro | Origen -> Destino | Salida (fecha hora) | Asientos libres");
            while (rs.next()) {
                hay = true;
                System.out.printf("%d | %s | %s -> %s | %s %s | %d%n",
                        rs.getInt("id_vuelo"),
                        rs.getString("numero_vuelo"),
                        rs.getString("origen"),
                        rs.getString("destino"),
                        rs.getDate("fecha_salida"),
                        rs.getTime("hora_salida"),
                        rs.getInt("asientos_disponibles"));
            }
            if (!hay) System.out.println("No hay vuelos en la base de datos.");
        } catch (SQLException e) {
            System.err.println("Error al listar vuelos: " + e.getMessage());
        }
    }

    // 2) Registrar PASAJERO con columnas reales de tu tabla (no existen email/telefono)
    void registrarPasajero() {
        try {
            System.out.print("Nombre: ");
            String nombre = in.nextLine().trim();
            System.out.print("Primer apellido: ");
            String apellido1 = in.nextLine().trim();
            System.out.print("Segundo apellido (opcional): ");
            String apellido2 = in.nextLine().trim();
            System.out.print("Fecha nacimiento (YYYY-MM-DD) [opcional]: ");
            String fn = in.nextLine().trim();
            System.out.print("Dirección (opcional): ");
            String dir = in.nextLine().trim();

            int nuevoId = 0;
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT ISNULL(MAX(id_pasajero),0)+1 AS nextId FROM Pasajero")) {
                if (rs.next()) nuevoId = rs.getInt("nextId");
            }

            String sql = "INSERT INTO Pasajero(id_pasajero, nombre, apellido1, apellido2, fecha_nacimiento, direccion) " +
                         "VALUES (?,?,?,?,?,?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, nuevoId);
                ps.setString(2, nombre);
                ps.setString(3, apellido1);
                if (apellido2.isEmpty()) ps.setNull(4, Types.VARCHAR); else ps.setString(4, apellido2);
                if (fn.isEmpty()) ps.setNull(5, Types.DATE); else ps.setDate(5, Date.valueOf(LocalDate.parse(fn)));
                if (dir.isEmpty()) ps.setNull(6, Types.VARCHAR); else ps.setString(6, dir);
                ps.executeUpdate();
            }

            System.out.println("✅ Pasajero registrado con ID: " + nuevoId);
        } catch (SQLException e) {
            System.err.println("Error al registrar pasajero: " + e.getMessage());
        }
    }

    // 3) Registrar RESERVA: busca un asiento libre y llama a tu SP sp_CrearReserva
    void registrarReserva() {
        try {
            System.out.print("ID pasajero: ");
            int idPasajero = Integer.parseInt(in.nextLine().trim());
            System.out.print("ID vuelo: ");
            int idVuelo = Integer.parseInt(in.nextLine().trim());
            System.out.print("Método de pago (Tarjeta Crédito/Tarjeta Débito/PayPal/Transferencia): ");
            String metodo = in.nextLine().trim();

            // Buscar un asiento libre (que no esté Confirmado en Reserva)
            int idAsiento = -1;
            String qAsiento =
                "SELECT TOP 1 a.id_asiento\n" +
                "  FROM Asiento a\n" +
                "  LEFT JOIN Reserva r\n" +
                "    ON r.id_asiento = a.id_asiento\n" +
                "   AND r.id_vuelo   = a.id_vuelo\n" +
                "   AND r.estado     = 'Confirmada'\n" +
                " WHERE a.id_vuelo = ? AND r.id_reserva IS NULL\n" +
                " ORDER BY a.id_asiento;";
            try (PreparedStatement ps = conn.prepareStatement(qAsiento)) {
                ps.setInt(1, idVuelo);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) idAsiento = rs.getInt(1);
                }
            }

            if (idAsiento == -1) {
                System.out.println("⚠️ No hay asientos disponibles para ese vuelo.");
                return;
            }

            // Usar tu procedimiento almacenado (maneja transacción, precio y pago)
            try (CallableStatement cs = conn.prepareCall("{CALL sp_CrearReserva(?,?,?,?)}")) {
                cs.setInt(1, idPasajero);
                cs.setInt(2, idVuelo);
                cs.setInt(3, idAsiento);
                cs.setString(4, metodo);
                try (ResultSet rs = cs.executeQuery()) {
                    if (rs.next()) {
                        int idReserva = rs.getInt("id_reserva");
                        String msg = rs.getString("mensaje");
                        System.out.println("✅ " + msg + " | Reserva: " + idReserva + " | Asiento: " + idAsiento);
                    } else {
                        System.out.println("⚠️ No se retornó información del procedimiento.");
                    }
                }
            }
        } 
    }
    
}
