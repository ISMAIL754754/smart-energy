package ma.smartenergy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Nécessite PostgreSQL. Chaque test est annulé (rollback). Le service ML n'est pas requis. */
@SpringBootTest(properties = {
        "app.jwt-secret=secret-de-test-de-plus-de-32-caracteres",
        "app.admin-email=admin@test.ma",
        "app.admin-password=MotDePasseAdmin1",
        "ml.url=http://localhost:1"
})
@Transactional
class ApiTest {

    @Autowired
    WebApplicationContext context;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String register(String email) throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Test\",\"email\":\"" + email + "\",\"motDePasse\":\"motdepasse1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("UTILISATEUR"));
        return login(email, "motdepasse1");
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"motDePasse\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(body, "$.token");
    }

    private String admin() throws Exception {
        return login("admin@test.ma", "MotDePasseAdmin1");
    }

    private int createBuilding(String name) throws Exception {
        String body = mvc.perform(post("/buildings").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void authentificationEtRoles() throws Exception {
        String user = register("u1@test.ma");
        mvc.perform(get("/users/me").header("Authorization", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("u1@test.ma"));
        mvc.perform(get("/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/users").header("Authorization", user)).andExpect(status().isForbidden());
        mvc.perform(get("/datasets").header("Authorization", user)).andExpect(status().isForbidden());
        mvc.perform(get("/users").header("Authorization", admin())).andExpect(status().isOk());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"u1@test.ma\",\"motDePasse\":\"faux\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void importSignaleLesLignesInvalides() throws Exception {
        createBuilding("BatimentImport");
        String csv = """
                building,date,kwh
                BatimentImport,2026-01-01,100.5
                BatimentImport,2026-01-01,100.5
                BatimentImport,2026-01-02,
                BatimentImport,2026-01-03,-4
                Inconnu,2026-01-04,10
                BatimentImport,pas-une-date,10
                """;
        var file = new MockMultipartFile("file", "test.csv", "text/csv", csv.getBytes());
        String body = mvc.perform(multipart("/datasets/import").file(file).param("titre", "Essai")
                        .header("Authorization", admin()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        assertEquals(1, JsonPath.<Integer>read(body, "$.importees"));
        assertEquals(5, JsonPath.<Integer>read(body, "$.rejetees.length()"));
    }

    @Test
    void saisieDUnReleve() throws Exception {
        int building = createBuilding("BatimentSaisie");
        String reading = "{\"buildingId\":" + building + ",\"date\":\"2026-01-05\",\"kwh\":42}";
        mvc.perform(post("/readings").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(reading))
                .andExpect(status().isCreated());
        mvc.perform(post("/readings").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(reading))
                .andExpect(status().isConflict());
        mvc.perform(post("/readings").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(reading.replace(":42", ":-1")))
                .andExpect(status().is(422));
        // Un utilisateur non responsable du bâtiment ne peut pas y saisir.
        mvc.perform(post("/readings").header("Authorization", register("u2@test.ma"))
                        .contentType(MediaType.APPLICATION_JSON).content(reading))
                .andExpect(status().isForbidden());
    }
}
