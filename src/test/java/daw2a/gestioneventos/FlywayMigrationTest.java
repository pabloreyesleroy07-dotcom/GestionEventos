package daw2a.gestioneventos;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.*;

class FlywayMigrationTest {

    @TempDir
    Path tempDir;

    @Test
    void migraDesdeV1aV2ConservandoDatos() throws Exception {
        String url = "jdbc:h2:file:" + tempDir.resolve("eventos_flyway").toAbsolutePath();

        Flyway flywayV1 = Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .target("1")
                .load();

        var resV1 = flywayV1.migrate();
        assertEquals(1, resV1.migrationsExecuted);

        try (var conn = DriverManager.getConnection(url, "sa", "");
             var st = conn.createStatement()) {
            st.executeUpdate("INSERT INTO organizador (id, nombre) VALUES (1, 'Org Demo')");
            st.executeUpdate("""
                    INSERT INTO evento (id, nombre, descripcion, organizador_id, tipo)
                    VALUES (1, 'Evento Demo', 'Descripcion de prueba', 1, 'CONGRESO')
                    """);
        }

        Flyway flywayLatest = Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .load();

        var resV2 = flywayLatest.migrate();
        assertEquals(1, resV2.migrationsExecuted);

        try (var conn = DriverManager.getConnection(url, "sa", "");
             var st = conn.createStatement()) {
            try (var rs = st.executeQuery("SELECT nombre, tipo FROM evento WHERE id = 1")) {
                assertTrue(rs.next());
                assertEquals("Evento Demo", rs.getString("nombre"));
                assertEquals("CONGRESO", rs.getString("tipo"));
            }

            st.executeUpdate("""
                    INSERT INTO usuario (username, email, password, rol)
                    VALUES ('admin', 'admin@demo.local', 'hash_bcrypt', 'ORGANIZADOR')
                    """);

            try (var rs = st.executeQuery("SELECT username, rol FROM usuario WHERE username = 'admin'")) {
                assertTrue(rs.next());
                assertEquals("ORGANIZADOR", rs.getString("rol"));
            }
        }
    }
}
