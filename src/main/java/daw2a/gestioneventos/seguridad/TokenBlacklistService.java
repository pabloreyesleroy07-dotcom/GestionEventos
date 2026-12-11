package daw2a.gestioneventos.seguridad;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenBlacklistService {

    private final Map<String, Instant> revocados = new ConcurrentHashMap<>();

    public void revocar(String jti, Instant expiracion) {
        if (jti != null && expiracion != null) {
            revocados.put(jti, expiracion);
        }
    }

    public boolean estaRevocado(String jti) {
        limpiarExpirados();
        return jti != null && revocados.containsKey(jti);
    }

    private void limpiarExpirados() {
        Instant ahora = Instant.now();
        revocados.entrySet().removeIf(entry -> entry.getValue().isBefore(ahora));
    }
}
