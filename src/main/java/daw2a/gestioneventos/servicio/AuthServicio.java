package daw2a.gestioneventos.servicio;

import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dominio.Usuario;
import daw2a.gestioneventos.dto.AuthResponseDTO;
import daw2a.gestioneventos.dto.LoginRequestDTO;
import daw2a.gestioneventos.dto.RegisterRequestDTO;
import daw2a.gestioneventos.dto.UsuarioResponseDTO;
import daw2a.gestioneventos.exception.UsuarioDuplicadoException;
import daw2a.gestioneventos.repo.UsuarioRepo;
import daw2a.gestioneventos.seguridad.JwtService;
import daw2a.gestioneventos.seguridad.TokenBlacklistService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthServicio {

    private final UsuarioRepo usuarioRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;

    public AuthServicio(
            UsuarioRepo usuarioRepo,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            TokenBlacklistService tokenBlacklistService) {
        this.usuarioRepo = usuarioRepo;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    public AuthResponseDTO registrar(RegisterRequestDTO request) {
        if (usuarioRepo.existsByUsername(request.getUsername())) {
            throw new UsuarioDuplicadoException("El nombre de usuario ya esta en uso");
        }
        if (usuarioRepo.existsByEmail(request.getEmail())) {
            throw new UsuarioDuplicadoException("El email ya esta registrado");
        }

        Rol rol = request.getRol() != null ? request.getRol() : Rol.PARTICIPANTE;

        Usuario usuario = Usuario.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .rol(rol)
                .build();

        Usuario guardado = usuarioRepo.save(usuario);
        String token = jwtService.generarToken(guardado);

        return AuthResponseDTO.builder()
                .token(token)
                .tokenType("Bearer")
                .username(guardado.getUsername())
                .rol(guardado.getRol())
                .build();
    }

    public AuthResponseDTO login(LoginRequestDTO request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        Usuario usuario = usuarioRepo.findByUsername(request.getUsername())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

        String token = jwtService.generarToken(usuario);

        return AuthResponseDTO.builder()
                .token(token)
                .tokenType("Bearer")
                .username(usuario.getUsername())
                .rol(usuario.getRol())
                .build();
    }

    public UsuarioResponseDTO obtenerPerfil(String username) {
        Usuario usuario = usuarioRepo.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

        return UsuarioResponseDTO.builder()
                .id(usuario.getId())
                .username(usuario.getUsername())
                .email(usuario.getEmail())
                .rol(usuario.getRol())
                .build();
    }

    public void logout(String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            if (jwtService.esTokenValido(token)) {
                tokenBlacklistService.revocar(
                        jwtService.extraerJti(token),
                        jwtService.extraerExpiracion(token)
                );
            }
        }
    }
}
