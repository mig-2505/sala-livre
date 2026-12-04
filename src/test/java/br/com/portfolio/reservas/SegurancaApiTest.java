package br.com.portfolio.reservas;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import br.com.portfolio.reservas.dto.NovoUsuario;
import br.com.portfolio.reservas.model.Papel;
import br.com.portfolio.reservas.repository.UsuarioRepository;
import br.com.portfolio.reservas.security.UsuarioAutenticado;
import br.com.portfolio.reservas.service.SalaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"SALA_LIVRE_CONFIG_LOCAL=classpath:/calendar-test.properties", "calendar.enabled=false",
        "spring.datasource.url=${RESERVAS_TEST_DB_URL:jdbc:h2:mem:seguranca}"})
@AutoConfigureMockMvc
class SegurancaApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UsuarioRepository usuarios;
    @Autowired SalaService salas;
    @Autowired JdbcTemplate banco;

    private final OffsetDateTime inicio = OffsetDateTime.now().plusDays(1).truncatedTo(ChronoUnit.HOURS);
    private final OffsetDateTime fim = inicio.plusHours(1);

    @Test
    void consultaPublicaERotasProtegidas() throws Exception {
        mvc.perform(consultaPublica()).andExpect(status().isOk());
        mvc.perform(get("/api/salas")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/assistente/disponibilidade")).andExpect(status().isForbidden());
        mvc.perform(csrf(post("/api/assistente/disponibilidade"), buscarCsrf(null))).andExpect(status().isUnauthorized());
    }

    @Test
    void exigeCsrfNoLoginEConfereSenha() throws Exception {
        var ana = UsuarioTeste.criar(usuarios, "Ana", Papel.USUARIO);
        mvc.perform(post("/login")
                        .param("email", ana.getUsername()).param("password", UsuarioTeste.SENHA))
                .andExpect(status().isForbidden());
        var sessao = buscarCsrf(null);
        mvc.perform(csrf(post("/login"), sessao).param("email", ana.getUsername()).param("password", "senha-errada"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos."));
        mvc.perform(csrf(post("/login"), sessao).param("email", ana.getUsername()).param("password", "a".repeat(100)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void trocaSessaoETokenNoLoginEInvalidaSessaoNoLogout() throws Exception {
        var administrador = UsuarioTeste.criar(usuarios, "Admin", Papel.ADMIN);
        var anonima = buscarCsrf(null);
        String idAntes = anonima.sessao().getId();
        var autenticada = autenticar(administrador, anonima);
        assertThat(autenticada.getId()).isNotEqualTo(idAntes);
        mvc.perform(post("/api/salas").session(autenticada)).andExpect(status().isForbidden());
        mvc.perform(post("/api/salas").session(autenticada).header(anonima.header(), anonima.token()))
                .andExpect(status().isForbidden());

        var tokenNovo = buscarCsrf(autenticada);
        mvc.perform(csrf(post("/api/salas"), tokenNovo)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Sala do admin\",\"capacidade\":8}"))
                .andExpect(status().isCreated());

        mvc.perform(csrf(post("/logout"), tokenNovo)).andExpect(status().isNoContent());
        assertThat(autenticada.isInvalid()).isTrue();
        mvc.perform(get("/api/salas")).andExpect(status().isUnauthorized());
    }

    @Test
    void confirmaIdentidadeDaSessaoEntreLoginELogout() throws Exception {
        String rota = "/login/confirmacao";
        var anonima = buscarCsrf(null);
        mvc.perform(get(rota).session(anonima.sessao()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("Login não feito."))
                .andExpect(header().string("Cache-Control", "no-store"));

        var usuario = UsuarioTeste.criar(usuarios, "Ana", Papel.USUARIO);
        var sessaoAutenticada = autenticar(usuario, anonima);
        mvc.perform(get(rota).session(sessaoAutenticada))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.nome").value("Ana"))
                .andExpect(jsonPath("$.email").value(usuario.getUsername()))
                .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(csrf(post("/logout"), buscarCsrf(sessaoAutenticada))).andExpect(status().isNoContent());
        assertThat(sessaoAutenticada.isInvalid()).isTrue();
        mvc.perform(get(rota))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("Login não feito."));
    }

    @Test
    void protegeCadastroEGravaSomenteOHash() throws Exception {
        var usuario = entrar(UsuarioTeste.criar(usuarios, "Pessoa comum", Papel.USUARIO));
        var admin = entrar(UsuarioTeste.criar(usuarios, "Admin", Papel.ADMIN));
        String email = "Nova-" + UUID.randomUUID() + "@example.test";
        var dados = new NovoUsuario("Nova pessoa", email, UsuarioTeste.SENHA);
        byte[] corpo = json.writeValueAsBytes(dados);
        mvc.perform(csrf(post("/api/usuarios"), usuario).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Sua conta não tem permissão para executar esta operação."));
        mvc.perform(csrf(post("/api/salas"), usuario)).andExpect(status().isForbidden());
        mvc.perform(post("/api/usuarios").session(admin.sessao()).header(admin.header(), "token-invalido")
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Token CSRF ausente ou inválido. Obtenha um novo token para esta sessão."));

        mvc.perform(csrf(post("/api/usuarios"), admin).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.papel").value("USUARIO"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
        var criada = usuarios.findByEmail(email.toLowerCase(java.util.Locale.ROOT)).orElseThrow();
        assertThat(criada.getSenhaHash()).startsWith("{bcrypt}").doesNotContain(UsuarioTeste.SENHA);
        entrar(new UsuarioAutenticado(criada));

        mvc.perform(csrf(post("/api/usuarios"), admin).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isConflict());
        var senhaLonga = new NovoUsuario("Outra pessoa", email, "ç".repeat(37));
        mvc.perform(csrf(post("/api/usuarios"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(senhaLonga)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void separaReservasEEncerramentosDeUsuariosComOMesmoPapel() throws Exception {
        var ana = entrar(UsuarioTeste.criar(usuarios, "Ana", Papel.USUARIO));
        var bruno = entrar(UsuarioTeste.criar(usuarios, "Bruno", Papel.USUARIO));
        var admin = entrar(UsuarioTeste.criar(usuarios, "Admin", Papel.ADMIN));
        var salaId = salas.cadastrar("Laboratório de autorização", 12).id();
        String agenda = "/api/salas/" + salaId + "/reservas";
        var resultado = mvc.perform(csrf(post(agenda), ana).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"inicio":"%s","fim":"%s","responsavel":"Bruno"}
                                """.formatted(inicio, fim)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.responsavel").value("Ana"))
                .andReturn();
        String id = json.readTree(resultado.getResponse().getContentAsByteArray()).get("id").asText();
        String reserva = agenda + "/" + id;
        String encerramento = reserva + "/encerramento";

        mvc.perform(listar(agenda).session(ana.sessao())).andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(listar(agenda).session(admin.sessao())).andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(listar(agenda).session(bruno.sessao())).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(encerramento).session(bruno.sessao())).andExpect(status().isForbidden());
        mvc.perform(csrf(put(encerramento), bruno).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resultado\":\"OK\"}")).andExpect(status().isForbidden());
        mvc.perform(csrf(delete(reserva), bruno)).andExpect(status().isForbidden());

        mvc.perform(consultaPublica()).andExpect(jsonPath("$[*].id", not(hasItem(salaId.toString()))));
        mvc.perform(get(encerramento).session(ana.sessao())).andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("AGUARDANDO_FIM"));
        mvc.perform(csrf(delete(reserva), ana)).andExpect(status().isNoContent());
        mvc.perform(consultaPublica()).andExpect(jsonPath("$[*].id", hasItem(salaId.toString())));
    }

    @Test
    void preservaReservaSemDonoEPermiteAdministracao() throws Exception {
        var usuario = entrar(UsuarioTeste.criar(usuarios, "Nome igual", Papel.USUARIO));
        var admin = entrar(UsuarioTeste.criar(usuarios, "Admin", Papel.ADMIN));
        var sala = salas.cadastrar("Sala legada", 12).id();
        var id = UUID.randomUUID();
        banco.update("insert into reservas (id, sala_id, responsavel, inicio, fim) values (?, ?, ?, ?, ?)",
                id, sala, "Nome igual", inicio, fim);
        String agenda = "/api/salas/" + sala + "/reservas";
        mvc.perform(listar(agenda).session(usuario.sessao())).andExpect(jsonPath("$").isEmpty());
        mvc.perform(consultaPublica()).andExpect(jsonPath("$[*].id", not(hasItem(sala.toString()))));
        mvc.perform(get(agenda + "/" + id + "/encerramento").session(usuario.sessao())).andExpect(status().isForbidden());
        mvc.perform(get(agenda + "/" + id + "/encerramento").session(admin.sessao())).andExpect(status().isOk())
                .andExpect(jsonPath("$.responsavel").value("Nome igual"));
    }

    private MockHttpServletRequestBuilder listar(String agenda) {
        return get(agenda).param("inicio", inicio.toString()).param("fim", fim.toString());
    }

    private MockHttpServletRequestBuilder consultaPublica() {
        return listar("/api/salas/disponiveis").param("capacidadeMinima", "8");
    }

    private Sessao entrar(UsuarioAutenticado usuario) throws Exception {
        return buscarCsrf(autenticar(usuario, buscarCsrf(null)));
    }

    private MockHttpSession autenticar(UsuarioAutenticado usuario, Sessao sessao) throws Exception {
        var resultado = mvc.perform(csrf(post("/login"), sessao)
                        .param("email", usuario.getUsername()).param("password", UsuarioTeste.SENHA))
                .andExpect(status().isNoContent()).andReturn();
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }

    private Sessao buscarCsrf(MockHttpSession anterior) throws Exception {
        var pedido = get("/api/sessao/csrf");
        if (anterior != null) pedido.session(anterior);
        var resultado = mvc.perform(pedido).andExpect(status().isOk()).andReturn();
        var dados = json.readTree(resultado.getResponse().getContentAsByteArray());
        return new Sessao((MockHttpSession) resultado.getRequest().getSession(false),
                dados.get("headerName").asText(), dados.get("token").asText());
    }

    private static MockHttpServletRequestBuilder csrf(MockHttpServletRequestBuilder pedido, Sessao sessao) {
        return pedido.session(sessao.sessao()).header(sessao.header(), sessao.token());
    }

    private record Sessao(MockHttpSession sessao, String header, String token) {}
}
