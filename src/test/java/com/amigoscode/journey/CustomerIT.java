package com.amigoscode.journey;

import com.amigoscode.customer.*;
import com.github.javafaker.Faker;
import com.github.javafaker.Name;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;

@SpringBootTest(webEnvironment = RANDOM_PORT)
public class CustomerIT {

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private CustomerRepository customerRepository;

    private static final Random RANDOM = new Random();
    private static final String CUSTOMER_PATH = "/api/v1/customers";

    @Test
    void canRegisterCustomer() {
        // create registration request
        Faker faker = new Faker();
        Name fakerName = faker.name();
        String name = fakerName.fullName();
        String email = fakerName.lastName() + "-" + UUID.randomUUID() + "@amigoscode.com";
        int age = RANDOM.nextInt(1, 100);

        Gender gender = age % 2 == 0 ? Gender.MALE : Gender.FEMALE;

        CustomerRegistrationRequest request = new CustomerRegistrationRequest(
                name, email, "password", age, gender
        );
        // send a post request
        String jwtToken = webTestClient.post()
                .uri(CUSTOMER_PATH)
                .accept(MediaType.APPLICATION_JSON)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Mono.just(request), CustomerRegistrationRequest.class)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(Void.class)
                .getResponseHeaders()
                .get(AUTHORIZATION)
                .get(0);

        int id = getMyId(jwtToken);

        // a new customer is always a normal user
        CustomerDTO expectedCustomer = new CustomerDTO(
                id,
                name,
                email,
                gender,
                age,
                List.of("ROLE_USER"),
                email,
                null
        );

        // get customer by id
        webTestClient.get()
                .uri(CUSTOMER_PATH + "/{id}", id)
                .accept(MediaType.APPLICATION_JSON)
                .header(AUTHORIZATION, String.format("Bearer %s", jwtToken))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(new ParameterizedTypeReference<CustomerDTO>() {
                })
                .isEqualTo(expectedCustomer);
    }

    @Test
    void canDeleteCustomer() {
        // create registration request
        Faker faker = new Faker();
        Name fakerName = faker.name();

        String name = fakerName.fullName();
        String email = fakerName.lastName() + "-" + UUID.randomUUID() + "@amigoscode.com";
        int age = RANDOM.nextInt(1, 100);

        Gender gender = age % 2 == 0 ? Gender.MALE : Gender.FEMALE;

        CustomerRegistrationRequest request = new CustomerRegistrationRequest(
                name, email, "password", age, gender
        );

        CustomerRegistrationRequest request2 = new CustomerRegistrationRequest(
                name, email + ".uk", "password", age, gender
        );

        // send a post request to create customer 1
        webTestClient.post()
                .uri(CUSTOMER_PATH)
                .accept(MediaType.APPLICATION_JSON)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Mono.just(request), CustomerRegistrationRequest.class)
                .exchange()
                .expectStatus()
                .isOk();

        // send a post request to create customer 2
        String jwtToken = webTestClient.post()
                .uri(CUSTOMER_PATH)
                .accept(MediaType.APPLICATION_JSON)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Mono.just(request2), CustomerRegistrationRequest.class)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(Void.class)
                .getResponseHeaders()
                .get(AUTHORIZATION)
                .get(0);

        // customer 2 is an admin, so they are allowed to see and delete customer 1
        makeAdmin(email + ".uk");

        // get all customers
        List<CustomerDTO> allCustomers = webTestClient.get()
                .uri(CUSTOMER_PATH)
                .accept(MediaType.APPLICATION_JSON)
                .header(AUTHORIZATION, String.format("Bearer %s", jwtToken))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBodyList(new ParameterizedTypeReference<CustomerDTO>() {
                })
                .returnResult()
                .getResponseBody();


        int id = allCustomers.stream()
                .filter(customer -> customer.email().equals(email))
                .map(CustomerDTO::id)
                .findFirst()
                .orElseThrow();

        // customer 2 deletes customer 1
        webTestClient.delete()
                .uri(CUSTOMER_PATH + "/{id}", id)
                .header(AUTHORIZATION, String.format("Bearer %s", jwtToken))
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus()
                .isOk();

        // customer 2 gets customer 1 by id
        webTestClient.get()
                .uri(CUSTOMER_PATH + "/{id}", id)
                .accept(MediaType.APPLICATION_JSON)
                .header(AUTHORIZATION, String.format("Bearer %s", jwtToken))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void canUpdateCustomer() {
        // create registration request
        Faker faker = new Faker();
        Name fakerName = faker.name();

        String name = fakerName.fullName();
        String email = fakerName.lastName() + "-" + UUID.randomUUID() + "@amigoscode.com";
        int age = RANDOM.nextInt(1, 100);

        Gender gender = age % 2 == 0 ? Gender.MALE : Gender.FEMALE;

        CustomerRegistrationRequest request = new CustomerRegistrationRequest(
                name, email, "password", age, gender
        );

        // send a post request
        String jwtToken = webTestClient.post()
                .uri(CUSTOMER_PATH)
                .accept(MediaType.APPLICATION_JSON)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Mono.just(request), CustomerRegistrationRequest.class)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(Void.class)
                .getResponseHeaders()
                .get(AUTHORIZATION)
                .get(0);

        int id = getMyId(jwtToken);

        // update customer

        String newName = "Ali";

        CustomerUpdateRequest updateRequest = new CustomerUpdateRequest(
                newName, null, null
        );

        webTestClient.put()
                .uri(CUSTOMER_PATH + "/{id}", id)
                .accept(MediaType.APPLICATION_JSON)
                .header(AUTHORIZATION, String.format("Bearer %s", jwtToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Mono.just(updateRequest), CustomerUpdateRequest.class)
                .exchange()
                .expectStatus()
                .isOk();

        // get customer by id
        CustomerDTO updatedCustomer = webTestClient.get()
                .uri(CUSTOMER_PATH + "/{id}", id)
                .accept(MediaType.APPLICATION_JSON)
                .header(AUTHORIZATION, String.format("Bearer %s", jwtToken))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CustomerDTO.class)
                .returnResult()
                .getResponseBody();

        CustomerDTO expected = new CustomerDTO(
                id, newName, email,
                gender, age, List.of("ROLE_USER"), email, null
        );

        assertThat(updatedCustomer).isEqualTo(expected);
    }

    @Test
    void profileImageLinkNeedsLogin() {
        // create a customer and keep their token
        String email = "photo-" + UUID.randomUUID() + "@example.com";
        CustomerRegistrationRequest request = new CustomerRegistrationRequest(
                "Photo Test", email, "password", 30, Gender.FEMALE
        );
        String jwtToken = webTestClient.post()
                .uri(CUSTOMER_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Mono.just(request), CustomerRegistrationRequest.class)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(Void.class)
                .getResponseHeaders()
                .getFirst(AUTHORIZATION);

        int id = getMyId(jwtToken);

        // no token: the door is closed
        webTestClient.get()
                .uri(CUSTOMER_PATH + "/{id}/profile-image", id)
                .exchange()
                .expectStatus()
                .isForbidden();

        // with a token we get in. This customer has no photo yet, so 404 is correct.
        webTestClient.get()
                .uri(CUSTOMER_PATH + "/{id}/profile-image", id)
                .header(AUTHORIZATION, String.format("Bearer %s", jwtToken))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void normalUserCannotTouchOtherCustomers() {
        String victimToken = register("victim-" + UUID.randomUUID() + "@example.com");
        int victimId = getMyId(victimToken);
        String bearer = "Bearer " + register("nosy-" + UUID.randomUUID() + "@example.com");

        // see everyone
        webTestClient.get().uri(CUSTOMER_PATH)
                .header(AUTHORIZATION, bearer)
                .exchange().expectStatus().isForbidden();

        // read
        webTestClient.get().uri(CUSTOMER_PATH + "/{id}", victimId)
                .header(AUTHORIZATION, bearer)
                .exchange().expectStatus().isForbidden();

        // change
        webTestClient.put().uri(CUSTOMER_PATH + "/{id}", victimId)
                .header(AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CustomerUpdateRequest("Hacked", null, null))
                .exchange().expectStatus().isForbidden();

        // delete
        webTestClient.delete().uri(CUSTOMER_PATH + "/{id}", victimId)
                .header(AUTHORIZATION, bearer)
                .exchange().expectStatus().isForbidden();

        // see the photo
        webTestClient.get().uri(CUSTOMER_PATH + "/{id}/profile-image", victimId)
                .header(AUTHORIZATION, bearer)
                .exchange().expectStatus().isForbidden();

        // replace the photo
        MultipartBodyBuilder form = new MultipartBodyBuilder();
        form.part("file", "fake photo".getBytes()).filename("photo.png");
        webTestClient.post().uri(CUSTOMER_PATH + "/{id}/profile-image", victimId)
                .header(AUTHORIZATION, bearer)
                .bodyValue(form.build())
                .exchange().expectStatus().isForbidden();

        // the victim is still there and nothing changed
        webTestClient.get().uri(CUSTOMER_PATH + "/me")
                .header(AUTHORIZATION, "Bearer " + victimToken)
                .exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.name").isEqualTo("Test User");
    }

    @Test
    void userCanDeleteTheirOwnAccount() {
        String bearer = "Bearer " + register("bye-" + UUID.randomUUID() + "@example.com");
        int id = getMyId(bearer.substring(7));

        webTestClient.delete().uri(CUSTOMER_PATH + "/{id}", id)
                .header(AUTHORIZATION, bearer)
                .exchange().expectStatus().isOk();

        assertThat(customerRepository.existsCustomerById(id)).isFalse();
    }

    @Test
    void signupCannotChooseTheAdminRole() {
        String email = "sneaky-" + UUID.randomUUID() + "@example.com";

        // someone adds "role": "ADMIN" to the request by hand
        webTestClient.post().uri(CUSTOMER_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"name": "Sneaky", "email": "%s", "password": "password",
                         "age": 30, "gender": "MALE", "role": "ADMIN"}
                        """.formatted(email))
                .exchange().expectStatus().isOk();

        assertThat(customerRepository.findCustomerByEmail(email).orElseThrow().getRole())
                .isEqualTo(Role.USER);
    }

    // Signs up a new customer and gives back their token
    private String register(String email) {
        return webTestClient.post()
                .uri(CUSTOMER_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CustomerRegistrationRequest(
                        "Test User", email, "password", 30, Gender.FEMALE))
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(Void.class)
                .getResponseHeaders()
                .getFirst(AUTHORIZATION);
    }

    private int getMyId(String jwtToken) {
        return webTestClient.get()
                .uri(CUSTOMER_PATH + "/me")
                .header(AUTHORIZATION, "Bearer " + jwtToken)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CustomerDTO.class)
                .returnResult()
                .getResponseBody()
                .id();
    }

    // The API has no "make me admin" button, so the test changes the database directly
    private void makeAdmin(String email) {
        Customer customer = customerRepository.findCustomerByEmail(email).orElseThrow();
        customer.setRole(Role.ADMIN);
        customerRepository.save(customer);
    }
}
