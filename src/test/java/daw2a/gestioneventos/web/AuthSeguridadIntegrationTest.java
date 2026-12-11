package daw2a.gestioneventos.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import daw2a.gestioneventos.dominio.Organizador;
import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dto.LoginRequestDTO;
import daw2a.gestioneventos.dto.RegisterRequestDTO;
import daw2a.gestioneventos.repo.EventoRepo;
import daw2a.gestioneventos.repo.OrganizadorRepo;
import daw2a.gestioneventos.repo.UsuarioRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthSeguridadIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepo usuarioRepo;

    @Autowired
    private EventoRepo eventoRepo;

    @Autowired
    private OrganizadorRepo organizadorRepo;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void limpiarDatos() {
        eventoRepo.deleteAll();
        organizadorRepo.deleteAll();
        usuarioRepo.deleteAll();
    }

    @Test
    void flujoCompletoRegistroLoginMeYLogout() throws Exception {
        RegisterRequestDTO registro = new RegisterRequestDTO(
                "laura", "laura@demo.local", "secreto123", null);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registro)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.username").value("laura"))
                .andExpect(jsonPath("$.rol").value("PARTICIPANTE"));

        LoginRequestDTO login = new LoginRequestDTO("laura", "secreto123");
        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        String token = extraerToken(loginResult);

        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("laura"))
                .andExpect(jsonPath("$.email").value("laura@demo.local"))
                .andExpect(jsonPath("$.rol").value("PARTICIPANTE"))
                .andExpect(jsonPath("$.password").doesNotExist());

        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/auth/me"));
    }

    @Test
    void registroDuplicadoYValidacionDevuelvenApiError() throws Exception {
        RegisterRequestDTO invalido = new RegisterRequestDTO("ab", "no-es-email", "123", null);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/auth/register"));

        RegisterRequestDTO valido = new RegisterRequestDTO("carlos", "carlos@demo.local", "clave123", null);
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valido)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valido)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.path").value("/auth/register"));
    }

    @Test
    void loginConCredencialesIncorrectasDevuelve401() throws Exception {
        LoginRequestDTO login = new LoginRequestDTO("noexiste", "malaclave");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/auth/login"));
    }

    @Test
    void autorizacionPorRolesEnEventos() throws Exception {
        mockMvc.perform(get("/api/v1/eventos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String tokenParticipante = registrarYObtenerToken("part1", "part1@demo.local", Rol.PARTICIPANTE);
        String tokenOrganizador = registrarYObtenerToken("org1", "org1@demo.local", Rol.ORGANIZADOR);

        Organizador org = organizadorRepo.save(Organizador.builder().nombre("Tech Org").build());

        String nuevoEventoJson = """
                {
                  "nombre": "Jornada Spring",
                  "descripcion": "Charla sobre seguridad JWT",
                  "fechaInicio": "2027-05-10T10:00:00",
                  "fechaFin": "2027-05-11T18:00:00",
                  "organizadorId": %d
                }
                """.formatted(org.getId());

        mockMvc.perform(get("/api/v1/eventos")
                        .header("Authorization", "Bearer " + tokenParticipante))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/eventos")
                        .header("Authorization", "Bearer " + tokenParticipante)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoEventoJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.path").value("/api/v1/eventos"));

        mockMvc.perform(post("/api/v1/eventos")
                        .header("Authorization", "Bearer " + tokenOrganizador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nuevoEventoJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Jornada Spring"))
                .andExpect(jsonPath("$.organizadorId").value(org.getId()));
    }

    @Test
    void preflightCorsPermiteOrigenAngular() throws Exception {
        mockMvc.perform(options("/api/v1/eventos")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    private String registrarYObtenerToken(String username, String email, Rol rol) throws Exception {
        RegisterRequestDTO req = new RegisterRequestDTO(username, email, "clave123", rol);
        MvcResult result = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return extraerToken(result);
    }

    private String extraerToken(MvcResult result) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }
}
